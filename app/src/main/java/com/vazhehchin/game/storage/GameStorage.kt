package com.vazhehchin.game.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vazhehchin.game.domain.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.vazhehDataStore: DataStore<Preferences> by preferencesDataStore(name = "vazhehchin_save")

interface GameStorageGateway {
    suspend fun loadState(): GameSaveState
    suspend fun saveState(state: GameSaveState)
    suspend fun clearState()
}

/**
 * Versioned JSON serializer with automatic forward migration (v1 -> v2) and strict validation.
 * Guarantees updating the app NEVER resets coins, unlocked levels, stars, achievements, rewards,
 * profile, or settings.
 */
object GameStateSerializer {

    fun encode(state: GameSaveState): String {
        val root = JSONObject()
        root.put("schemaVersion", GameSaveState.CURRENT_SCHEMA_VERSION)
        root.put("savedAtEpochMs", System.currentTimeMillis())
        root.put("playerName", state.playerName)
        root.put("coins", state.coins)
        root.put("highestUnlockedLevel", state.highestUnlockedLevel)
        root.put("lastPlayedLevel", state.lastPlayedLevel)

        val progObj = JSONObject()
        state.levelProgress.forEach { (id, prog) ->
            val po = JSONObject()
            po.put("completed", prog.completed)
            po.put("stars", prog.stars)
            po.put("foundTargetKeys", JSONArray(prog.foundTargetKeys.toList()))
            po.put("foundBonusKeys", JSONArray(prog.foundBonusKeys.toList()))
            po.put("hintsUsedInRun", prog.hintsUsedInRun)
            val revObj = JSONObject()
            prog.revealedLetters.forEach { (wordKey, indices) ->
                revObj.put(wordKey, JSONArray(indices.toList()))
            }
            po.put("revealedLetters", revObj)
            progObj.put(id.toString(), po)
        }
        root.put("levelProgress", progObj)

        root.put("globalBonusWordsFound", JSONArray(state.globalBonusWordsFound.toList()))
        root.put("ownedItemIds", JSONArray(state.ownedItemIds.toList()))
        root.put("claimedMissionIds", JSONArray(state.claimedMissionIds.toList()))
        root.put("claimedAchievementIds", JSONArray(state.claimedAchievementIds.toList()))
        root.put("claimedChestLevels", JSONArray(state.claimedChestLevels.toList()))
        root.put("claimedEventYearKeys", JSONArray(state.claimedEventYearKeys.toList()))
        root.put("rewardedCompletedLevels", JSONArray(state.rewardedCompletedLevels.toList()))
        root.put("rewardedPerfectLevels", JSONArray(state.rewardedPerfectLevels.toList()))
        root.put("tutorialCompleted", state.tutorialCompleted)
        root.put("lastDailyChallengeEpochDay", state.lastDailyChallengeEpochDay)
        root.put("lastWheelSpinEpochMs", state.lastWheelSpinEpochMs)
        if (state.previewEventId != null) root.put("previewEventId", state.previewEventId)

        val eq = JSONObject()
        eq.put("wheelThemeId", state.equipped.wheelThemeId)
        eq.put("backgroundId", state.equipped.backgroundId)
        eq.put("profileFrameId", state.equipped.profileFrameId)
        eq.put("avatarId", state.equipped.avatarId)
        eq.put("badgeId", state.equipped.badgeId)
        eq.put("wordEffectId", state.equipped.wordEffectId)
        root.put("equipped", eq)

        val daily = JSONObject()
        daily.put("lastClaimEpochDay", state.daily.lastClaimEpochDay)
        daily.put("streakDay", state.daily.streakDay)
        daily.put("totalClaims", state.daily.totalClaims)
        root.put("daily", daily)

        val stats = JSONObject()
        stats.put("totalWordsFound", state.stats.totalWordsFound)
        stats.put("totalBonusWordsFound", state.stats.totalBonusWordsFound)
        stats.put("totalHintsUsed", state.stats.totalHintsUsed)
        stats.put("levelsCompletedNoHint", state.stats.levelsCompletedNoHint)
        stats.put("totalCoinsEarned", state.stats.totalCoinsEarned)
        stats.put("dailyClaimsCount", state.stats.dailyClaimsCount)
        stats.put("hardLevelsCompleted", state.stats.hardLevelsCompleted)
        root.put("stats", stats)

        val settings = JSONObject()
        settings.put("musicEnabled", state.settings.musicEnabled)
        settings.put("soundEnabled", state.settings.soundEnabled)
        settings.put("vibrationEnabled", state.settings.vibrationEnabled)
        settings.put("textScale", state.settings.textScale.toDouble())
        settings.put("reducedAnimations", state.settings.reducedAnimations)
        root.put("settings", settings)

        return root.toString()
    }

    /**
     * Decodes strictly returning null on malformed JSON so backups/imports never overwrite valid saves.
     */
    fun decodeStrict(json: String?): GameSaveState? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val rawRoot = JSONObject(json)
            val fromVersion = rawRoot.optInt("schemaVersion", 1)
            val migratedRoot = migrateJson(rawRoot, fromVersion)
            parseRoot(migratedRoot)
        }.getOrNull()
    }

    fun decode(json: String?): GameSaveState = decodeStrict(json) ?: GameSaveState()

    /**
     * Idempotent schema migration pipeline.
     * Ensures v1 saves (without schemaVersion) preserve every unlocked level, coin, star, reward,
     * achievement, equipped cosmetic, profile name, and setting.
     */
    internal fun migrateJson(root: JSONObject, fromVersion: Int): JSONObject {
        val working = JSONObject(root.toString())
        if (fromVersion < 2) {
            // Ensure highestUnlockedLevel covers all completed levels + 1 (capped at 150)
            val progObj = working.optJSONObject("levelProgress")
            var maxCompleted = 0
            if (progObj != null) {
                val keys = progObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toIntOrNull() ?: continue
                    val po = progObj.optJSONObject(key) ?: continue
                    if (po.optBoolean("completed", false) && id > maxCompleted) {
                        maxCompleted = id
                    }
                }
            }
            val currentUnlocked = working.optInt("highestUnlockedLevel", 1)
            val safeUnlocked = maxOf(currentUnlocked, (maxCompleted + 1).coerceAtMost(150))
            working.put("highestUnlockedLevel", safeUnlocked)

            // Recompute hardLevelsCompleted cleanly if legacy v1 player already beat level 41+
            if (progObj != null) {
                val st = working.optJSONObject("stats") ?: JSONObject()
                val existingHard = st.optInt("hardLevelsCompleted", 0)
                var hardCount = 0
                val keys = progObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val id = key.toIntOrNull() ?: continue
                    val po = progObj.optJSONObject(key) ?: continue
                    if (id >= 41 && po.optBoolean("completed", false)) hardCount++
                }
                if (hardCount > existingHard) {
                    st.put("hardLevelsCompleted", hardCount)
                    working.put("stats", st)
                }
            }
            working.put("schemaVersion", 2)
        }
        return working
    }

    private fun parseRoot(root: JSONObject): GameSaveState {
        val defaults = GameSaveState()
        val progMap = mutableMapOf<Int, LevelProgress>()
        val progObj = root.optJSONObject("levelProgress")
        if (progObj != null) {
            val keys = progObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toIntOrNull() ?: continue
                val po = progObj.optJSONObject(key) ?: continue
                val revMap = mutableMapOf<String, Set<Int>>()
                val revObj = po.optJSONObject("revealedLetters")
                if (revObj != null) {
                    val rKeys = revObj.keys()
                    while (rKeys.hasNext()) {
                        val wk = rKeys.next()
                        val arr = revObj.optJSONArray(wk) ?: continue
                        val idxs = mutableSetOf<Int>()
                        for (i in 0 until arr.length()) idxs.add(arr.optInt(i))
                        revMap[wk] = idxs
                    }
                }
                progMap[id] = LevelProgress(
                    levelId = id,
                    completed = po.optBoolean("completed", false),
                    stars = po.optInt("stars", 0).coerceIn(0, 3),
                    foundTargetKeys = readStringSet(po.optJSONArray("foundTargetKeys")),
                    revealedLetters = revMap,
                    foundBonusKeys = readStringSet(po.optJSONArray("foundBonusKeys")),
                    hintsUsedInRun = po.optInt("hintsUsedInRun", 0).coerceAtLeast(0),
                )
            }
        }

        val eq = root.optJSONObject("equipped")
        val equipped = EquippedItems(
            wheelThemeId = eq?.optString("wheelThemeId", defaults.equipped.wheelThemeId) ?: defaults.equipped.wheelThemeId,
            backgroundId = eq?.optString("backgroundId", defaults.equipped.backgroundId) ?: defaults.equipped.backgroundId,
            profileFrameId = eq?.optString("profileFrameId", defaults.equipped.profileFrameId) ?: defaults.equipped.profileFrameId,
            avatarId = eq?.optString("avatarId", defaults.equipped.avatarId) ?: defaults.equipped.avatarId,
            badgeId = eq?.optString("badgeId", defaults.equipped.badgeId) ?: defaults.equipped.badgeId,
            wordEffectId = eq?.optString("wordEffectId", defaults.equipped.wordEffectId) ?: defaults.equipped.wordEffectId,
        )

        val d = root.optJSONObject("daily")
        val daily = DailyRewardState(
            lastClaimEpochDay = d?.optLong("lastClaimEpochDay", -1L) ?: -1L,
            streakDay = d?.optInt("streakDay", 0) ?: 0,
            totalClaims = d?.optInt("totalClaims", 0) ?: 0,
        )

        val st = root.optJSONObject("stats")
        val stats = GameStats(
            totalWordsFound = st?.optInt("totalWordsFound", 0) ?: 0,
            totalBonusWordsFound = st?.optInt("totalBonusWordsFound", 0) ?: 0,
            totalHintsUsed = st?.optInt("totalHintsUsed", 0) ?: 0,
            levelsCompletedNoHint = st?.optInt("levelsCompletedNoHint", 0) ?: 0,
            totalCoinsEarned = st?.optInt("totalCoinsEarned", 0) ?: 0,
            dailyClaimsCount = st?.optInt("dailyClaimsCount", 0) ?: 0,
            hardLevelsCompleted = st?.optInt("hardLevelsCompleted", 0) ?: 0,
        )

        val set = root.optJSONObject("settings")
        val settings = UserSettings(
            musicEnabled = set?.optBoolean("musicEnabled", true) ?: true,
            soundEnabled = set?.optBoolean("soundEnabled", true) ?: true,
            vibrationEnabled = set?.optBoolean("vibrationEnabled", true) ?: true,
            textScale = (set?.optDouble("textScale", 1.0) ?: 1.0).toFloat().coerceIn(0.85f, 1.3f),
            reducedAnimations = set?.optBoolean("reducedAnimations", false) ?: false,
        )

        val owned = readStringSet(root.optJSONArray("ownedItemIds")).ifEmpty { defaults.ownedItemIds } + defaults.ownedItemIds

        return GameSaveState(
            schemaVersion = root.optInt("schemaVersion", GameSaveState.CURRENT_SCHEMA_VERSION),
            playerName = root.optString("playerName", defaults.playerName).ifBlank { defaults.playerName },
            coins = root.optInt("coins", defaults.coins).coerceAtLeast(0),
            highestUnlockedLevel = root.optInt("highestUnlockedLevel", 1).coerceIn(1, 150),
            lastPlayedLevel = root.optInt("lastPlayedLevel", 1).coerceIn(1, 150),
            levelProgress = progMap,
            globalBonusWordsFound = readStringSet(root.optJSONArray("globalBonusWordsFound")),
            ownedItemIds = owned,
            equipped = equipped,
            claimedMissionIds = readStringSet(root.optJSONArray("claimedMissionIds")),
            claimedAchievementIds = readStringSet(root.optJSONArray("claimedAchievementIds")),
            claimedChestLevels = readIntSet(root.optJSONArray("claimedChestLevels")),
            claimedEventYearKeys = readStringSet(root.optJSONArray("claimedEventYearKeys")),
            rewardedCompletedLevels = readIntSet(root.optJSONArray("rewardedCompletedLevels")),
            rewardedPerfectLevels = readIntSet(root.optJSONArray("rewardedPerfectLevels")),
            tutorialCompleted = root.optBoolean("tutorialCompleted", false),
            lastDailyChallengeEpochDay = root.optLong("lastDailyChallengeEpochDay", -1L),
            lastWheelSpinEpochMs = root.optLong("lastWheelSpinEpochMs", 0L).coerceAtLeast(0L),
            previewEventId = root.optString("previewEventId", "").ifBlank { null },
            daily = daily,
            stats = stats,
            settings = settings,
        )
    }

    private fun readStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val s = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i)
            if (v.isNotEmpty()) s.add(v)
        }
        return s
    }

    private fun readIntSet(arr: JSONArray?): Set<Int> {
        if (arr == null) return emptySet()
        val s = mutableSetOf<Int>()
        for (i in 0 until arr.length()) {
            s.add(arr.optInt(i))
        }
        return s
    }
}

/**
 * Atomic, corruption-resistant Preferences DataStore persistence.
 * Recovery order on load:
 * 1) Primary v2 state (`game_state_json_v2`)
 * 2) Legacy v1 state (`game_state_json_v1`) -> auto-migrated & persisted to v2 + backup!
 * 3) Internal safety backup (`game_state_backup_v2`)
 * 4) Fresh default state only if no valid record exists anywhere.
 */
class DataStoreGameStorage(private val context: Context) : GameStorageGateway {
    private val keyLegacyV1 = stringPreferencesKey("game_state_json_v1")
    private val keyPrimaryV2 = stringPreferencesKey("game_state_json_v2")
    private val keyBackupV2 = stringPreferencesKey("game_state_backup_v2")

    override suspend fun loadState(): GameSaveState {
        val prefs = context.vazhehDataStore.data.first()

        // 1. Primary v2
        GameStateSerializer.decodeStrict(prefs[keyPrimaryV2])?.let { return it }

        // 2. Migrate legacy v1 transparently without deleting legacy key until v2+backup are safely written
        val legacyState = GameStateSerializer.decodeStrict(prefs[keyLegacyV1])
        if (legacyState != null) {
            val migratedJson = GameStateSerializer.encode(legacyState)
            context.vazhehDataStore.edit { editPrefs ->
                editPrefs[keyBackupV2] = prefs[keyLegacyV1] ?: migratedJson
                editPrefs[keyPrimaryV2] = migratedJson
            }
            return legacyState
        }

        // 3. Fallback recovery from internal safety backup slot
        val backupState = GameStateSerializer.decodeStrict(prefs[keyBackupV2])
        if (backupState != null) {
            val recoveredJson = GameStateSerializer.encode(backupState)
            context.vazhehDataStore.edit { editPrefs ->
                editPrefs[keyPrimaryV2] = recoveredJson
            }
            return backupState
        }

        return GameSaveState()
    }

    override suspend fun saveState(state: GameSaveState) {
        val encoded = GameStateSerializer.encode(state)
        context.vazhehDataStore.edit { prefs ->
            // Preserve the previous valid primary record before overwriting
            val prev = prefs[keyPrimaryV2]
            if (!prev.isNullOrBlank() && GameStateSerializer.decodeStrict(prev) != null) {
                prefs[keyBackupV2] = prev
            }
            prefs[keyPrimaryV2] = encoded
        }
    }

    override suspend fun clearState() {
        context.vazhehDataStore.edit { prefs ->
            prefs.remove(keyPrimaryV2)
            prefs.remove(keyBackupV2)
            prefs.remove(keyLegacyV1)
        }
    }
}
