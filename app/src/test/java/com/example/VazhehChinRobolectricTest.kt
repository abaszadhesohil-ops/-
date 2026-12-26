package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vazhehchin.game.data.GameAssetsRepository
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.storage.GameStateSerializer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VazhehChinRobolectricTest {

    @Test
    fun `all 150 bundled levels are unique valid and buildable from Persian dictionary`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GameAssetsRepository(context)
        val dict = repo.loadDictionary()
        val levels = repo.loadLevels()

        assertTrue("Dictionary should be rich (>1000 words), got ${dict.size}", dict.size > 1000)
        assertEquals("Must have exactly 150 playable levels", 150, levels.size)

        val seenSignatures = mutableSetOf<String>()
        for (level in levels) {
            val sig = level.letters.map { PersianNormalizer.normalize(it) }.sorted().joinToString("")
            assertTrue("Duplicate letter pool at level ${level.id}: $sig", seenSignatures.add(sig))
            assertTrue("Level ${level.id} must have at least 2 target words", level.targetWords.size >= 2)
            assertEquals("Zone index mismatch at level ${level.id}", (level.id - 1) / 30, level.zoneIndex)

            for (tw in level.targetWords) {
                assertTrue("Target ${tw.key} missing in dict at level ${level.id}", tw.key in dict)
                assertTrue(
                    "Target ${tw.key} not buildable at level ${level.id}",
                    PersianNormalizer.canBuildFromLetters(tw.key, level.letters),
                )
            }
            for (bw in level.bonusWords) {
                assertTrue("Bonus ${bw.key} missing in dict at level ${level.id}", bw.key in dict)
                assertTrue(
                    "Bonus ${bw.key} not buildable at level ${level.id}",
                    PersianNormalizer.canBuildFromLetters(bw.key, level.letters),
                )
            }
        }
    }

    @Test
    fun `game state serialization roundtrip preserves all progress`() {
        val original = GameSaveState(
            playerName = "سهیل",
            coins = 485,
            highestUnlockedLevel = 14,
            lastPlayedLevel = 13,
            levelProgress = mapOf(
                1 to LevelProgress(
                    levelId = 1,
                    completed = true,
                    stars = 3,
                    foundTargetKeys = setOf("ابر", "بار", "اب"),
                    foundBonusKeys = setOf("بر"),
                    revealedLetters = mapOf("ابر" to setOf(0)),
                    hintsUsedInRun = 0,
                )
            ),
            globalBonusWordsFound = setOf("1:بر"),
            ownedItemIds = setOf("wheel_gold", "bg_mountains", "frame_bronze", "avatar_falcon", "badge_traveler", "fx_spark", "wheel_emerald"),
            equipped = EquippedItems(wheelThemeId = "wheel_emerald", backgroundId = "bg_bridge"),
            claimedMissionIds = setOf("m_levels_5"),
            claimedAchievementIds = setOf("a_first_word"),
            claimedChestLevels = setOf(10),
            rewardedCompletedLevels = setOf(1),
            rewardedPerfectLevels = setOf(1),
            daily = DailyRewardState(lastClaimEpochDay = 2000L, streakDay = 3, totalClaims = 3),
            stats = GameStats(totalWordsFound = 42, totalBonusWordsFound = 7, totalCoinsEarned = 520, dailyClaimsCount = 3),
            settings = UserSettings(musicEnabled = false, soundEnabled = true, vibrationEnabled = false, textScale = 1.15f, reducedAnimations = true),
        )

        val encoded = GameStateSerializer.encode(original)
        val decoded = GameStateSerializer.decode(encoded)

        assertEquals(original, decoded)
    }
}
