package com.vazhehchin.game.domain

/**
 * Configurable economy constants for rewards and hint prices.
 */
data class EconomyConfig(
    val initialCoins: Int = 100,
    val levelCompleteCoins: Int = 20,
    val perfectThreeStarBonusCoins: Int = 10,
    val bonusWordCoins: Int = 5,
    val hintRevealLetterCost: Int = 30,
    val hintRevealWordCost: Int = 60,
    val hintShowPathCost: Int = 40,
)

data class WordEntry(
    val key: String,
    val display: String,
)

data class GameLevel(
    val id: Int,
    val zoneIndex: Int,
    val difficulty: String,
    val letters: List<String>,
    val targetWords: List<WordEntry>,
    val bonusWords: List<WordEntry>,
)

data class ZoneInfo(
    val index: Int,
    val title: String,
    val subtitle: String,
    val startLevel: Int,
    val endLevel: Int,
    val difficultyRange: String,
)

enum class MissionMetric {
    LEVELS_COMPLETED,
    WORDS_FOUND,
    BONUS_WORDS_FOUND,
    HINTS_USED,
    LEVELS_NO_HINT,
    COINS_EARNED_TOTAL,
    DAILY_CLAIMS,
    ZONES_COMPLETED,
    HARD_LEVELS_COMPLETED,
    THREE_STAR_LEVELS,
}

data class MissionDef(
    val id: String,
    val title: String,
    val description: String,
    val metric: MissionMetric,
    val target: Int,
    val rewardCoins: Int,
)

enum class AchievementMetric {
    WORDS_FOUND,
    LEVELS_COMPLETED,
    BONUS_WORDS_FOUND,
    LEVELS_NO_HINT,
    COINS_EARNED_TOTAL,
    ZONES_COMPLETED,
    TOTAL_STARS,
    ALL_LEVELS_COMPLETED,
    SHOP_ITEMS_OWNED,
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val metric: AchievementMetric,
    val target: Int,
    val rewardCoins: Int,
    val iconKey: String,
)

data class TreasureChestDef(
    val levelMilestone: Int,
    val title: String,
    val rewardCoins: Int,
    val unlockShopItemId: String? = null,
    val rewardDescription: String,
)

data class DailyRewardDef(
    val day: Int,
    val title: String,
    val rewardCoins: Int,
    val isSpecial: Boolean = false,
    val bonusItemId: String? = null,
)

enum class ShopCategory(val titleFa: String) {
    WHEEL_THEME("تم چرخ حروف"),
    BACKGROUND("پس‌زمینه بازی"),
    PROFILE_FRAME("قاب پروفایل"),
    AVATAR("آواتار"),
    BADGE("نشان افتخار"),
    WORD_EFFECT("افکت تکمیل کلمه"),
}

data class ShopItem(
    val id: String,
    val name: String,
    val description: String,
    val category: ShopCategory,
    val priceCoins: Int,
    val isDefault: Boolean = false,
    val styleKey: String = id,
)

data class UserSettings(
    val musicEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val textScale: Float = 1.0f,
    val reducedAnimations: Boolean = false,
)

data class EquippedItems(
    val wheelThemeId: String = "wheel_gold",
    val backgroundId: String = "bg_mountains",
    val profileFrameId: String = "frame_bronze",
    val avatarId: String = "avatar_falcon",
    val badgeId: String = "badge_traveler",
    val wordEffectId: String = "fx_spark",
)

data class LevelProgress(
    val levelId: Int,
    val completed: Boolean = false,
    val stars: Int = 0,
    val foundTargetKeys: Set<String> = emptySet(),
    val revealedLetters: Map<String, Set<Int>> = emptyMap(), // wordKey -> revealed char indices
    val foundBonusKeys: Set<String> = emptySet(),
    val hintsUsedInRun: Int = 0,
)

data class GameStats(
    val totalWordsFound: Int = 0,
    val totalBonusWordsFound: Int = 0,
    val totalHintsUsed: Int = 0,
    val levelsCompletedNoHint: Int = 0,
    val totalCoinsEarned: Int = 0,
    val dailyClaimsCount: Int = 0,
    val hardLevelsCompleted: Int = 0,
)

data class DailyRewardState(
    val lastClaimEpochDay: Long = -1L,
    val streakDay: Int = 0, // 0..7
    val totalClaims: Int = 0,
)

data class GameSaveState(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val playerName: String = "مسافر واژه‌ها",
    val coins: Int = 100,
    val highestUnlockedLevel: Int = 1,
    val lastPlayedLevel: Int = 1,
    val levelProgress: Map<Int, LevelProgress> = emptyMap(),
    val globalBonusWordsFound: Set<String> = emptySet(), // levelId:wordKey
    val ownedItemIds: Set<String> = setOf(
        "wheel_gold",
        "bg_mountains",
        "frame_bronze",
        "avatar_falcon",
        "badge_traveler",
        "fx_spark",
    ),
    val equipped: EquippedItems = EquippedItems(),
    val claimedMissionIds: Set<String> = emptySet(),
    val claimedAchievementIds: Set<String> = emptySet(),
    val claimedChestLevels: Set<Int> = emptySet(),
    val claimedEventYearKeys: Set<String> = emptySet(),
    val rewardedCompletedLevels: Set<Int> = emptySet(),
    val rewardedPerfectLevels: Set<Int> = emptySet(),
    val tutorialCompleted: Boolean = false,
    val lastDailyChallengeEpochDay: Long = -1L,
    val lastWheelSpinEpochMs: Long = 0L,
    val lastWheelSpinEpochDay: Long = -1L,
    val wheelSpinCountToday: Int = 0,
    val maxSeenEpochMs: Long = 0L,
    val processedTransactionIds: Set<String> = emptySet(),
    val previewEventId: String? = null,
    val daily: DailyRewardState = DailyRewardState(),
    val stats: GameStats = GameStats(),
    val settings: UserSettings = UserSettings(),
) {
    val completedLevelsCount: Int
        get() = levelProgress.values.count { it.completed }

    val totalStars: Int
        get() = levelProgress.values.sumOf { it.stars }

    val threeStarLevelsCount: Int
        get() = levelProgress.values.count { it.stars >= 3 }

    val completedZonesCount: Int
        get() = LevelValidator.pathSpecs.count { spec ->
            (spec.startLevel..spec.endLevel).all { levelProgress[it]?.completed == true }
        }

    val playerRankTitle: String
        get() = when {
            completedLevelsCount >= 150 -> "استاد افسانه‌ای واژه‌چین"
            completedLevelsCount >= 120 -> "چیره‌دست قلعه نهایی"
            completedLevelsCount >= 100 -> "استاد ارتفاعات مه‌آلود"
            completedLevelsCount >= 80 -> "دلیر صخره‌های بلند"
            completedLevelsCount >= 60 -> "راهنمای پل باستانی"
            completedLevelsCount >= 40 -> "جنگجوی دره آبشار"
            completedLevelsCount >= 20 -> "جوینده کوهستان"
            else -> "رهگذر واژه‌ها"
        }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}
