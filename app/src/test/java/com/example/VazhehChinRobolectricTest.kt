package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vazhehchin.game.data.GameAssetsRepository
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.storage.GameStateSerializer
import com.vazhehchin.game.update.AppUpdateManager
import com.vazhehchin.game.update.UpdateCheckResult
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VazhehChinRobolectricTest {

    @Test
    fun `all 150 bundled levels pass full LevelValidator across 7 progressive paths`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GameAssetsRepository(context)
        val dict = repo.loadDictionary()
        val levels = repo.loadLevels()

        val report = LevelValidator.validate(levels, dict, expectedCount = 150)
        assertTrue(
            "LevelValidator errors: ${report.errors.joinToString("; ")}",
            report.isValid,
        )
        assertTrue("Expected rich dictionary (>2000 words), got ${report.dictionarySize}", report.dictionarySize >= 2000)
        assertEquals(150, report.levelCount)
        assertTrue("Expected high word diversity (>750 unique main words), got ${report.uniqueMainWords}", report.uniqueMainWords >= 750)
        assertTrue("Expected low repeat cap (<=6), got ${report.maxWordRepeat}", report.maxWordRepeat <= 6)
    }

    @Test
    fun `game state serialization roundtrip preserves all progress`() {
        val original = GameSaveState(
            schemaVersion = GameSaveState.CURRENT_SCHEMA_VERSION,
            playerName = "سهیل",
            coins = 485,
            highestUnlockedLevel = 45,
            lastPlayedLevel = 42,
            levelProgress = mapOf(
                1 to LevelProgress(
                    levelId = 1,
                    completed = true,
                    stars = 3,
                    foundTargetKeys = setOf("ابر", "بار", "اب"),
                    foundBonusKeys = setOf("بر"),
                    revealedLetters = mapOf("ابر" to setOf(0)),
                    hintsUsedInRun = 0,
                ),
                42 to LevelProgress(
                    levelId = 42,
                    completed = true,
                    stars = 2,
                    foundTargetKeys = setOf("کلمه"),
                    hintsUsedInRun = 1,
                ),
            ),
            globalBonusWordsFound = setOf("1:بر"),
            ownedItemIds = setOf("wheel_gold", "bg_mountains", "frame_bronze", "avatar_falcon", "badge_traveler", "fx_spark", "wheel_emerald", "bg_bridge"),
            equipped = EquippedItems(wheelThemeId = "wheel_emerald", backgroundId = "bg_bridge"),
            claimedMissionIds = setOf("m_levels_5"),
            claimedAchievementIds = setOf("a_first_word"),
            claimedChestLevels = setOf(10, 20, 30, 40),
            rewardedCompletedLevels = setOf(1, 42),
            rewardedPerfectLevels = setOf(1),
            daily = DailyRewardState(lastClaimEpochDay = 2000L, streakDay = 3, totalClaims = 3),
            stats = GameStats(totalWordsFound = 42, totalBonusWordsFound = 7, totalCoinsEarned = 520, dailyClaimsCount = 3, hardLevelsCompleted = 1),
            settings = UserSettings(musicEnabled = false, soundEnabled = true, vibrationEnabled = false, textScale = 1.15f, reducedAnimations = true),
        )

        val encoded = GameStateSerializer.encode(original)
        val decoded = GameStateSerializer.decodeStrict(encoded)

        assertNotNull(decoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `legacy v1 save migrates cleanly to v2 without losing any progress coins or achievements`() {
        // Simulated real v1 JSON without schemaVersion field
        val legacyV1Json = """
            {
              "playerName": "بازیکن قدیمی",
              "coins": 930,
              "highestUnlockedLevel": 42,
              "lastPlayedLevel": 42,
              "levelProgress": {
                "1": { "completed": true, "stars": 3, "foundTargetKeys": ["اب", "ابر", "بار"], "foundBonusKeys": [], "hintsUsedInRun": 0 },
                "41": { "completed": true, "stars": 3, "foundTargetKeys": ["حال"], "foundBonusKeys": [], "hintsUsedInRun": 0 },
                "50": { "completed": true, "stars": 2, "foundTargetKeys": ["سفر"], "foundBonusKeys": [], "hintsUsedInRun": 1 }
              },
              "ownedItemIds": ["wheel_gold", "bg_mountains", "frame_bronze", "avatar_falcon", "badge_traveler", "fx_spark", "bg_bridge"],
              "equipped": { "wheelThemeId": "wheel_gold", "backgroundId": "bg_bridge", "profileFrameId": "frame_bronze", "avatarId": "avatar_falcon", "badgeId": "badge_traveler", "wordEffectId": "fx_spark" },
              "claimedMissionIds": ["m_levels_5", "m_zone_1"],
              "claimedAchievementIds": ["a_first_word", "a_levels_10"],
              "claimedChestLevels": [10, 20, 30, 40],
              "settings": { "musicEnabled": false, "soundEnabled": true, "vibrationEnabled": true, "textScale": 1.1, "reducedAnimations": false }
            }
        """.trimIndent()

        val migrated = GameStateSerializer.decodeStrict(legacyV1Json)
        assertNotNull(migrated)
        migrated!!
        assertEquals(3, migrated.schemaVersion)
        assertEquals("بازیکن قدیمی", migrated.playerName)
        assertEquals(930, migrated.coins)
        assertEquals(51, migrated.highestUnlockedLevel) // safely bumped above completed level 50!
        assertEquals(42, migrated.lastPlayedLevel)
        assertEquals(3, migrated.completedLevelsCount)
        assertEquals(8, migrated.totalStars)
        assertEquals(2, migrated.stats.hardLevelsCompleted) // levels 41 & 50 counted!
        assertTrue("bg_bridge" in migrated.ownedItemIds)
        assertEquals("bg_bridge", migrated.equipped.backgroundId)
        assertTrue("m_levels_5" in migrated.claimedMissionIds)
        assertTrue("a_levels_10" in migrated.claimedAchievementIds)
        assertTrue(40 in migrated.claimedChestLevels)
        assertFalse(migrated.settings.musicEnabled)
        assertEquals(1.1f, migrated.settings.textScale, 0.001f)
    }

    @Test
    fun `corrupt json is rejected by decodeStrict so valid save is never wiped`() {
        assertNull(GameStateSerializer.decodeStrict("{broken json"))
        assertNull(GameStateSerializer.decodeStrict(""))
        assertNull(GameStateSerializer.decodeStrict(null))
    }

    @Test
    fun `app update manifest parser validates https optional and mandatory updates`() {
        val validJson = """
            {
              "versionName": "1.2.0",
              "versionCode": 3,
              "minSupportedVersionCode": 2,
              "mandatory": false,
              "releaseDate": "1405-10-15",
              "downloadUrl": "https://github.com/abaszadhesohil/vazhehchin/releases/download/v1.2.0/app-release.apk",
              "sha256": "abc123",
              "changelog": ["بهبود سرعت"]
            }
        """.trimIndent()
        val manifest = AppUpdateManager.parseManifest(validJson)
        assertNotNull(manifest)

        val optional = AppUpdateManager.evaluateManifest(manifest!!, installedVersionCode = 2, installedVersionName = "1.1.0")
        assertTrue(optional is UpdateCheckResult.UpdateAvailable && !optional.isMandatory)

        val forcedByMin = AppUpdateManager.evaluateManifest(manifest, installedVersionCode = 1, installedVersionName = "1.0.0")
        assertTrue(forcedByMin is UpdateCheckResult.UpdateAvailable && forcedByMin.isMandatory)

        val upToDate = AppUpdateManager.evaluateManifest(manifest, installedVersionCode = 3, installedVersionName = "1.2.0")
        assertTrue(upToDate is UpdateCheckResult.UpToDate)

        // Reject insecure HTTP download links
        val insecure = validJson.replace("https://", "http://")
        assertNull(AppUpdateManager.parseManifest(insecure))
    }
}
