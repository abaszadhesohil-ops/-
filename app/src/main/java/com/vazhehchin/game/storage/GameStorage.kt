package com.vazhehchin.game.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vazhehchin.game.data.GameCatalogs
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
 * Versioned JSON serializer with automatic forward migration (v1 -> v2 -> v3),
 * strict economic invariant validation, and compatibility with AndroidKeyStore HMAC signing.
 */
object GameStateSerializer {

    private const val MAX_LEGACY_COINS_MIGRATION = 50_000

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
        root.put("lastWheelSpinEpochDay", state.lastWheelSpinEpochDay)
        root.put("wheelSpinCountToday", state.wheelSpinCountToday)
        root.put("maxSeenEpochMs", state.maxSeenEpochMs)
        root.put("processedTransactionIds", JSONArray(state.processedTransactionIds.toList()))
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
            parseRoot(migratedRoot, migratedFromLegacy = fromVersion < 3)
        }.getOrNull()
    }

    fun decode(json: String?): GameSaveState = decodeStrict(json) ?: GameSaveState()

    /**
     * Idempotent schema migration pipeline (v1 -> v2 -> v3).
     */
    internal fun migrateJson(root: JSONObject, fromVersion: Int): JSONObject {
        val working = JSONObject(root.toString())
        if (fromVersion < 2) {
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
        if (fromVersion < 3) {
            // Preserve valid legacy coin balance inside totalCoinsEarned ceiling for v3 invariant checks
            val rawCoins = working.optInt("coins", GameCatalogs.economy.initialCoins)
                .coerceIn(0, MAX_LEGACY_COINS_MIGRATION)
            val st = working.optJSONObject("stats") ?: JSONObject()
            val existingEarned = st.optInt("totalCoinsEarned", 0).coerceAtLeast(0)
            val neededEarned = (rawCoins - GameCatalogs.economy.initialCoins).coerceAtLeast(0)
            if (neededEarned > existingEarned) {
                st.put("totalCoinsEarned", neededEarned)
                working.put("stats", st)
            }
            working.put("coins", rawCoins)
            working.put("maxSeenEpochMs", working.optLong("savedAtEpochMs", 0L).coerceAtLeast(0L))
            working.put("schemaVersion", 3)
        }
        return working
    }

    private fun parseRoot(root: JSONObject, migratedFromLegacy: Boolean): GameSaveState {
        val defaults = GameSaveState()
        val validItemIds = GameCatalogs.shopItems.map { it.id }.toSet()

        val progMap = mutableMapOf<Int, LevelProgress>()
        val progObj = root.optJSONObject("levelProgress")
        if (progObj != null) {
            val keys = progObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val id = key.toIntOrNull() ?: continue
                if (id !in 1..150) continue
                val po = progObj.optJSONObject(key) ?: continue
                val revMap = mutableMapOf<String, Set<Int>>()
                val revObj = po.optJSONObject("revealedLetters")
                if (revObj != null) {
                    val rKeys = revObj.keys()
                    while (rKeys.hasNext()) {
                        val wk = rKeys.next()
                        val arr = revObj.optJSONArray(wk) ?: continue
                        val idxs = mutableSetOf<Int>()
                        for (i in 0 until arr.length()) {
                            val idx = arr.optInt(i, -1)
                            if (idx >= 0) idxs.add(idx)
                        }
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

        val ownedRaw = readStringSet(root.optJSONArray("ownedItemIds")).filter { it in validItemIds }.toSet()
        val owned = (ownedRaw + defaults.ownedItemIds)

        val eq = root.optJSONObject("equipped")
        fun pickEquipped(raw: String?, fallback: String): String =
            if (!raw.isNullOrBlank() && raw in owned) raw else fallback

        val equipped = EquippedItems(
            wheelThemeId = pickEquipped(eq?.optString("wheelThemeId"), defaults.equipped.wheelThemeId),
            backgroundId = pickEquipped(eq?.optString("backgroundId"), defaults.equipped.backgroundId),
            profileFrameId = pickEquipped(eq?.optString("profileFrameId"), defaults.equipped.profileFrameId),
            avatarId = pickEquipped(eq?.optString("avatarId"), defaults.equipped.avatarId),
            badgeId = pickEquipped(eq?.optString("badgeId"), defaults.equipped.badgeId),
            wordEffectId = pickEquipped(eq?.optString("wordEffectId"), defaults.equipped.wordEffectId),
        )

        val d = root.optJSONObject("daily")
        val daily = DailyRewardState(
            lastClaimEpochDay = d?.optLong("lastClaimEpochDay", -1L) ?: -1L,
            streakDay = (d?.optInt("streakDay", 0) ?: 0).coerceIn(0, 7),
            totalClaims = (d?.optInt("totalClaims", 0) ?: 0).coerceAtLeast(0),
        )

        val st = root.optJSONObject("stats")
        val totalCoinsEarned = (st?.optInt("totalCoinsEarned", 0) ?: 0).coerceIn(0, GameRules.MAX_COIN_BALANCE)
        val stats = GameStats(
            totalWordsFound = (st?.optInt("totalWordsFound", 0) ?: 0).coerceAtLeast(0),
            totalBonusWordsFound = (st?.optInt("totalBonusWordsFound", 0) ?: 0).coerceAtLeast(0),
            totalHintsUsed = (st?.optInt("totalHintsUsed", 0) ?: 0).coerceAtLeast(0),
            levelsCompletedNoHint = (st?.optInt("levelsCompletedNoHint", 0) ?: 0).coerceAtLeast(0),
            totalCoinsEarned = totalCoinsEarned,
            dailyClaimsCount = (st?.optInt("dailyClaimsCount", 0) ?: 0).coerceAtLeast(0),
            hardLevelsCompleted = (st?.optInt("hardLevelsCompleted", 0) ?: 0).coerceAtLeast(0),
        )

        // Economic invariant: player's balance cannot exceed starting coins + legitimately recorded earnings!
        val coinCeiling = GameRules.safeAddCoins(GameCatalogs.economy.initialCoins, totalCoinsEarned)
        val rawCoins = root.optInt("coins", defaults.coins)
        val safeCoins = if (migratedFromLegacy) {
            rawCoins.coerceIn(0, minOf(MAX_LEGACY_COINS_MIGRATION, coinCeiling))
        } else {
            rawCoins.coerceIn(0, coinCeiling)
        }

        val set = root.optJSONObject("settings")
        val settings = UserSettings(
            musicEnabled = set?.optBoolean("musicEnabled", true) ?: true,
            soundEnabled = set?.optBoolean("soundEnabled", true) ?: true,
            vibrationEnabled = set?.optBoolean("vibrationEnabled", true) ?: true,
            textScale = (set?.optDouble("textScale", 1.0) ?: 1.0).toFloat().coerceIn(0.85f, 1.3f),
            reducedAnimations = set?.optBoolean("reducedAnimations", false) ?: false,
        )

        return GameSaveState(
            schemaVersion = root.optInt("schemaVersion", GameSaveState.CURRENT_SCHEMA_VERSION),
            playerName = root.optString("playerName", defaults.playerName).trim().take(20).ifBlank { defaults.playerName },
            coins = safeCoins,
            highestUnlockedLevel = root.optInt("highestUnlockedLevel", 1).coerceIn(1, 150),
            lastPlayedLevel = root.optInt("lastPlayedLevel", 1).coerceIn(1, 150),
            levelProgress = progMap,
            globalBonusWordsFound = readStringSet(root.optJSONArray("globalBonusWordsFound")),
            ownedItemIds = owned,
            equipped = equipped,
            claimedMissionIds = readStringSet(root.optJSONArray("claimedMissionIds")),
            claimedAchievementIds = readStringSet(root.optJSONArray("claimedAchievementIds")),
            claimedChestLevels = readIntSet(root.optJSONArray("claimedChestLevels")).filter { it in 1..150 }.toSet(),
            claimedEventYearKeys = readStringSet(root.optJSONArray("claimedEventYearKeys")),
            rewardedCompletedLevels = readIntSet(root.optJSONArray("rewardedCompletedLevels")).filter { it in 1..150 }.toSet(),
            rewardedPerfectLevels = readIntSet(root.optJSONArray("rewardedPerfectLevels")).filter { it in 1..150 }.toSet(),
            tutorialCompleted = root.optBoolean("tutorialCompleted", false),
            lastDailyChallengeEpochDay = root.optLong("lastDailyChallengeEpochDay", -1L),
            lastWheelSpinEpochMs = root.optLong("lastWheelSpinEpochMs", 0L).coerceAtLeast(0L),
            lastWheelSpinEpochDay = root.optLong("lastWheelSpinEpochDay", -1L),
            wheelSpinCountToday = root.optInt("wheelSpinCountToday", 0).coerceIn(0, GameRules.MAX_WHEEL_SPINS_PER_DAY),
            maxSeenEpochMs = root.optLong("maxSeenEpochMs", 0L).coerceAtLeast(0L),
            processedTransactionIds = readStringSet(root.optJSONArray("processedTransactionIds")),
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
 * Hardware-signed, tamper-resistant Preferences DataStore persistence (v3).
 * Recovery & anti-tamper order:
 * 1) Verify primary v3 HMAC signature (AndroidKeyStore) -> accept only if intact.
 * 2) If primary v3 signature fails (edited externally!), reject it & recover signed backup v3.
 * 3) Only if NO v3 record exists, migrate valid legacy v2 / v1 once, sign with Keystore, and drop plaintext keys.
 */
class DataStoreGameStorage(
    private val context: Context,
    private val signer: IntegritySigner = AndroidKeystoreSigner,
) : GameStorageGateway {
    private val keyLegacyV1 = stringPreferencesKey("game_state_json_v1")
    private val keyLegacyV2 = stringPreferencesKey("game_state_json_v2")
    private val keyLegacyBackupV2 = stringPreferencesKey("game_state_backup_v2")

    private val keyPrimaryV3 = stringPreferencesKey("game_state_json_v3")
    private val keyPrimarySigV3 = stringPreferencesKey("game_state_sig_v3")
    private val keyBackupV3 = stringPreferencesKey("game_state_backup_v3")
    private val keyBackupSigV3 = stringPreferencesKey("game_state_backup_sig_v3")

    private fun verifyAndDecode(json: String?, sig: String?): GameSaveState? {
        if (json.isNullOrBlank() || sig.isNullOrBlank()) return null
        if (!signer.verify(json, sig)) return null
        return GameStateSerializer.decodeStrict(json)
    }

    override suspend fun loadState(): GameSaveState {
        val prefs = context.vazhehDataStore.data.first()
        val primaryJson = prefs[keyPrimaryV3]
        val primarySig = prefs[keyPrimarySigV3]
        val backupJson = prefs[keyBackupV3]
        val backupSig = prefs[keyBackupSigV3]
        val hasV3Record = !primaryJson.isNullOrBlank() || !backupJson.isNullOrBlank()

        // 1. Verify signed primary v3
        verifyAndDecode(primaryJson, primarySig)?.let { return it }

        // 2. Tamper recovery: fall back to signed backup v3
        verifyAndDecode(backupJson, backupSig)?.let { recovered ->
            val encoded = GameStateSerializer.encode(recovered)
            val newSig = signer.sign(encoded)
            context.vazhehDataStore.edit { editPrefs ->
                editPrefs[keyPrimaryV3] = encoded
                if (newSig.isNotBlank()) editPrefs[keyPrimarySigV3] = newSig
            }
            return recovered
        }

        // If v3 existed but BOTH signatures were tampered, refuse downgrade to legacy & start cleanly!
        if (hasV3Record) {
            return GameSaveState()
        }

        // 3. One-time upgrade migration from legacy v2 / v1 saves
        val legacyState = GameStateSerializer.decodeStrict(prefs[keyLegacyV2])
            ?: GameStateSerializer.decodeStrict(prefs[keyLegacyBackupV2])
            ?: GameStateSerializer.decodeStrict(prefs[keyLegacyV1])
        if (legacyState != null) {
            val encoded = GameStateSerializer.encode(legacyState)
            val newSig = signer.sign(encoded)
            context.vazhehDataStore.edit { editPrefs ->
                editPrefs[keyPrimaryV3] = encoded
                editPrefs[keyBackupV3] = encoded
                if (newSig.isNotBlank()) {
                    editPrefs[keyPrimarySigV3] = newSig
                    editPrefs[keyBackupSigV3] = newSig
                }
                // Clear legacy unsigned slots after migration so old plaintext can't be modified & replayed
                editPrefs.remove(keyLegacyV1)
                editPrefs.remove(keyLegacyV2)
                editPrefs.remove(keyLegacyBackupV2)
            }
            return legacyState
        }

        return GameSaveState()
    }

    override suspend fun saveState(state: GameSaveState) {
        val encoded = GameStateSerializer.encode(state)
        val newSig = signer.sign(encoded)
        context.vazhehDataStore.edit { prefs ->
            val prevJson = prefs[keyPrimaryV3]
            val prevSig = prefs[keyPrimarySigV3]
            // Only rotate previous slot into backup if its signature is valid
            if (verifyAndDecode(prevJson, prevSig) != null) {
                prefs[keyBackupV3] = prevJson!!
                prefs[keyBackupSigV3] = prevSig!!
            }
            prefs[keyPrimaryV3] = encoded
            if (newSig.isNotBlank()) {
                prefs[keyPrimarySigV3] = newSig
            }
        }
    }

    override suspend fun clearState() {
        context.vazhehDataStore.edit { prefs ->
            prefs.remove(keyPrimaryV3)
            prefs.remove(keyPrimarySigV3)
            prefs.remove(keyBackupV3)
            prefs.remove(keyBackupSigV3)
            prefs.remove(keyLegacyV1)
            prefs.remove(keyLegacyV2)
            prefs.remove(keyLegacyBackupV2)
        }
    }
}
