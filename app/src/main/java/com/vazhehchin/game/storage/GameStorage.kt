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

object GameStateSerializer {

    fun encode(state: GameSaveState): String {
        val root = JSONObject()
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

    fun decode(json: String?): GameSaveState {
        if (json.isNullOrBlank()) return GameSaveState()
        return runCatching {
            val root = JSONObject(json)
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

            GameSaveState(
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
                previewEventId = root.optString("previewEventId", "").ifBlank { null },
                daily = daily,
                stats = stats,
                settings = settings,
            )
        }.getOrDefault(GameSaveState())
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

class DataStoreGameStorage(private val context: Context) : GameStorageGateway {
    private val keyState = stringPreferencesKey("game_state_json_v1")

    override suspend fun loadState(): GameSaveState {
        val prefs = context.vazhehDataStore.data.first()
        return GameStateSerializer.decode(prefs[keyState])
    }

    override suspend fun saveState(state: GameSaveState) {
        val encoded = GameStateSerializer.encode(state)
        context.vazhehDataStore.edit { prefs ->
            prefs[keyState] = encoded
        }
    }

    override suspend fun clearState() {
        context.vazhehDataStore.edit { prefs ->
            prefs.remove(keyState)
        }
    }
}
