package com.vazhehchin.game.domain

import com.vazhehchin.game.data.GameCatalogs

sealed class WordSubmitOutcome {
    data class TargetFound(
        val word: WordEntry,
        val levelJustCompleted: Boolean,
        val starsEarned: Int,
        val coinsAwarded: Int,
        val unlockedLevelId: Int?,
    ) : WordSubmitOutcome()

    data class BonusFound(
        val word: WordEntry,
        val coinsAwarded: Int,
    ) : WordSubmitOutcome()

    data class AlreadyFound(val displayWord: String) : WordSubmitOutcome()
    data class InvalidWord(val rawWord: String) : WordSubmitOutcome()
    data class TooShort(val rawWord: String) : WordSubmitOutcome()
}

sealed class EconomyResult {
    data class Success(val newState: GameSaveState, val message: String, val coinsDelta: Int = 0) : EconomyResult()
    data class Failure(val reason: String) : EconomyResult()
}

/**
 * Pure, deterministic game logic and economy engine.
 * Guarantees:
 * - Coins can never become negative.
 * - Rewards (level completion, bonus words, missions, achievements, chests, daily) cannot be claimed twice.
 * - Levels unlock sequentially after completing the prior level.
 * - Stars depend cleanly on hints used in the level run.
 */
object GameRules {

    fun calculateStars(hintsUsedInRun: Int): Int = when {
        hintsUsedInRun <= 0 -> 3
        hintsUsedInRun == 1 -> 2
        else -> 1
    }

    fun isLevelUnlocked(state: GameSaveState, levelId: Int): Boolean {
        if (levelId <= 1) return true
        return levelId <= state.highestUnlockedLevel ||
            state.levelProgress[levelId - 1]?.completed == true
    }

    fun evaluateWord(
        state: GameSaveState,
        level: GameLevel,
        rawInput: String,
        dictionary: Set<String>,
        economy: EconomyConfig = GameCatalogs.economy,
    ): Pair<GameSaveState, WordSubmitOutcome> {
        val norm = PersianNormalizer.normalize(rawInput)
        if (norm.length < 2) {
            return state to WordSubmitOutcome.TooShort(rawInput)
        }
        if (!PersianNormalizer.canBuildFromLetters(norm, level.letters)) {
            return state to WordSubmitOutcome.InvalidWord(rawInput)
        }

        val currentProg = state.levelProgress[level.id] ?: LevelProgress(levelId = level.id)

        // Check main target words first
        val targetMatch = level.targetWords.firstOrNull { it.key == norm }
        if (targetMatch != null) {
            if (targetMatch.key in currentProg.foundTargetKeys) {
                return state to WordSubmitOutcome.AlreadyFound(targetMatch.display)
            }

            val updatedFound = currentProg.foundTargetKeys + targetMatch.key
            val allDone = level.targetWords.all { it.key in updatedFound }
            val wasAlreadyCompleted = currentProg.completed
            val runStars = if (allDone) calculateStars(currentProg.hintsUsedInRun) else currentProg.stars
            val bestStars = maxOf(currentProg.stars, runStars)

            val updatedProg = currentProg.copy(
                foundTargetKeys = updatedFound,
                completed = wasAlreadyCompleted || allDone,
                stars = if (allDone) bestStars else currentProg.stars,
            )

            var coins = state.coins
            var coinsAwarded = 0
            var totalEarned = state.stats.totalCoinsEarned
            val rewardedLevels = state.rewardedCompletedLevels.toMutableSet()
            val rewardedPerfect = state.rewardedPerfectLevels.toMutableSet()
            var nextUnlocked = state.highestUnlockedLevel
            var unlockedNow: Int? = null
            var levelsNoHint = state.stats.levelsCompletedNoHint
            var hardDone = state.stats.hardLevelsCompleted

            if (allDone) {
                if (level.id !in rewardedLevels) {
                    coinsAwarded += economy.levelCompleteCoins
                    rewardedLevels.add(level.id)
                }
                if (bestStars == 3 && level.id !in rewardedPerfect) {
                    coinsAwarded += economy.perfectThreeStarBonusCoins
                    rewardedPerfect.add(level.id)
                }
                if (!wasAlreadyCompleted) {
                    if (currentProg.hintsUsedInRun == 0) {
                        levelsNoHint += 1
                    }
                    if (level.id >= 41) {
                        hardDone += 1
                    }
                }
                if (level.id < 150 && nextUnlocked <= level.id) {
                    nextUnlocked = level.id + 1
                    unlockedNow = nextUnlocked
                }
            }

            coins += coinsAwarded
            totalEarned += coinsAwarded

            val nextState = state.copy(
                coins = coins,
                highestUnlockedLevel = nextUnlocked,
                lastPlayedLevel = if (allDone && unlockedNow != null) unlockedNow else level.id,
                levelProgress = state.levelProgress + (level.id to updatedProg),
                rewardedCompletedLevels = rewardedLevels,
                rewardedPerfectLevels = rewardedPerfect,
                stats = state.stats.copy(
                    totalWordsFound = state.stats.totalWordsFound + 1,
                    totalCoinsEarned = totalEarned,
                    levelsCompletedNoHint = levelsNoHint,
                    hardLevelsCompleted = hardDone,
                ),
            )
            return nextState to WordSubmitOutcome.TargetFound(
                word = targetMatch,
                levelJustCompleted = allDone && !wasAlreadyCompleted,
                starsEarned = if (allDone) runStars else 0,
                coinsAwarded = coinsAwarded,
                unlockedLevelId = unlockedNow,
            )
        }

        // Check bonus / dictionary words
        val bonusMatch = level.bonusWords.firstOrNull { it.key == norm }
            ?: if (norm in dictionary) WordEntry(norm, rawInput.trim()) else null

        if (bonusMatch != null) {
            val globalBonusId = "${level.id}:${bonusMatch.key}"
            if (bonusMatch.key in currentProg.foundBonusKeys || globalBonusId in state.globalBonusWordsFound) {
                return state to WordSubmitOutcome.AlreadyFound(bonusMatch.display)
            }
            val updatedProg = currentProg.copy(
                foundBonusKeys = currentProg.foundBonusKeys + bonusMatch.key,
            )
            val award = economy.bonusWordCoins
            val nextState = state.copy(
                coins = state.coins + award,
                levelProgress = state.levelProgress + (level.id to updatedProg),
                globalBonusWordsFound = state.globalBonusWordsFound + globalBonusId,
                stats = state.stats.copy(
                    totalWordsFound = state.stats.totalWordsFound + 1,
                    totalBonusWordsFound = state.stats.totalBonusWordsFound + 1,
                    totalCoinsEarned = state.stats.totalCoinsEarned + award,
                ),
            )
            return nextState to WordSubmitOutcome.BonusFound(bonusMatch, award)
        }

        return state to WordSubmitOutcome.InvalidWord(rawInput)
    }

    fun spendCoins(state: GameSaveState, amount: Int): EconomyResult {
        if (amount <= 0) return EconomyResult.Success(state, "", 0)
        if (state.coins < amount) {
            return EconomyResult.Failure("سکه کافی نیست! به ${PersianNormalizer.toPersianDigits(amount)} سکه نیاز دارید.")
        }
        return EconomyResult.Success(state.copy(coins = state.coins - amount), "", -amount)
    }

    fun buyShopItem(state: GameSaveState, item: ShopItem): EconomyResult {
        if (item.id in state.ownedItemIds) {
            return EconomyResult.Failure("این آیتم قبلاً خریداری شده است.")
        }
        val spend = spendCoins(state, item.priceCoins)
        if (spend is EconomyResult.Failure) return spend
        val afterSpend = (spend as EconomyResult.Success).newState
        val equipped = equipItemInternal(afterSpend.equipped, item)
        return EconomyResult.Success(
            newState = afterSpend.copy(
                ownedItemIds = afterSpend.ownedItemIds + item.id,
                equipped = equipped,
            ),
            message = "«${item.name}» خریداری و فعال شد!",
            coinsDelta = -item.priceCoins,
        )
    }

    fun equipShopItem(state: GameSaveState, item: ShopItem): EconomyResult {
        if (item.id !in state.ownedItemIds) {
            return EconomyResult.Failure("ابتدا باید این آیتم را تهیه کنید.")
        }
        return EconomyResult.Success(
            newState = state.copy(equipped = equipItemInternal(state.equipped, item)),
            message = "«${item.name}» فعال شد.",
        )
    }

    private fun equipItemInternal(current: EquippedItems, item: ShopItem): EquippedItems = when (item.category) {
        ShopCategory.WHEEL_THEME -> current.copy(wheelThemeId = item.id)
        ShopCategory.BACKGROUND -> current.copy(backgroundId = item.id)
        ShopCategory.PROFILE_FRAME -> current.copy(profileFrameId = item.id)
        ShopCategory.AVATAR -> current.copy(avatarId = item.id)
        ShopCategory.BADGE -> current.copy(badgeId = item.id)
        ShopCategory.WORD_EFFECT -> current.copy(wordEffectId = item.id)
    }

    fun claimMission(state: GameSaveState, def: MissionDef): EconomyResult {
        if (def.id in state.claimedMissionIds) {
            return EconomyResult.Failure("جایزه این مأموریت قبلاً دریافت شده است.")
        }
        val progress = GameCatalogs.getMissionCurrentValue(def, state)
        if (progress < def.target) {
            return EconomyResult.Failure("این مأموریت هنوز تکمیل نشده است.")
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + def.rewardCoins,
                claimedMissionIds = state.claimedMissionIds + def.id,
                stats = state.stats.copy(totalCoinsEarned = state.stats.totalCoinsEarned + def.rewardCoins),
            ),
            message = "جایزه «${def.title}» دریافت شد: +${PersianNormalizer.toPersianDigits(def.rewardCoins)} سکه",
            coinsDelta = def.rewardCoins,
        )
    }

    fun claimAchievement(state: GameSaveState, def: AchievementDef): EconomyResult {
        if (def.id in state.claimedAchievementIds) {
            return EconomyResult.Failure("پاداش این دستاورد قبلاً دریافت شده است.")
        }
        val progress = GameCatalogs.getAchievementCurrentValue(def, state)
        if (progress < def.target) {
            return EconomyResult.Failure("این دستاورد هنوز آزاد نشده است.")
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + def.rewardCoins,
                claimedAchievementIds = state.claimedAchievementIds + def.id,
                stats = state.stats.copy(totalCoinsEarned = state.stats.totalCoinsEarned + def.rewardCoins),
            ),
            message = "دستاورد «${def.title}» دریافت شد: +${PersianNormalizer.toPersianDigits(def.rewardCoins)} سکه",
            coinsDelta = def.rewardCoins,
        )
    }

    fun claimChest(state: GameSaveState, chest: TreasureChestDef): EconomyResult {
        if (chest.levelMilestone in state.claimedChestLevels) {
            return EconomyResult.Failure("این صندوق قبلاً باز شده است.")
        }
        if (state.completedLevelsCount < chest.levelMilestone) {
            return EconomyResult.Failure("برای باز کردن این صندوق باید ${PersianNormalizer.toPersianDigits(chest.levelMilestone)} مرحله را کامل کنید.")
        }
        val owned = if (chest.unlockShopItemId != null) {
            state.ownedItemIds + chest.unlockShopItemId
        } else {
            state.ownedItemIds
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + chest.rewardCoins,
                ownedItemIds = owned,
                claimedChestLevels = state.claimedChestLevels + chest.levelMilestone,
                stats = state.stats.copy(totalCoinsEarned = state.stats.totalCoinsEarned + chest.rewardCoins),
            ),
            message = "${chest.title} باز شد! ${chest.rewardDescription}",
            coinsDelta = chest.rewardCoins,
        )
    }

    fun canClaimDaily(state: GameSaveState, todayEpochDay: Long): Boolean {
        return state.daily.lastClaimEpochDay < todayEpochDay
    }

    fun nextDailyDayNumber(state: GameSaveState, todayEpochDay: Long): Int {
        val last = state.daily.lastClaimEpochDay
        val currentStreak = state.daily.streakDay
        if (last < 0L) return 1
        return if (last == todayEpochDay) {
            currentStreak.coerceIn(1, 7)
        } else if (todayEpochDay - last == 1L) {
            (currentStreak % 7) + 1
        } else {
            // Reset only the 7-day reward cycle, NEVER level progress!
            1
        }
    }

    fun claimDailyReward(state: GameSaveState, todayEpochDay: Long): EconomyResult {
        if (!canClaimDaily(state, todayEpochDay)) {
            return EconomyResult.Failure("جایزه امروز قبلاً دریافت شده است. فردا دوباره سر بزنید!")
        }
        val dayNum = nextDailyDayNumber(state, todayEpochDay)
        val rewardDef = GameCatalogs.dailyRewards.first { it.day == dayNum }
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + rewardDef.rewardCoins,
                daily = DailyRewardState(
                    lastClaimEpochDay = todayEpochDay,
                    streakDay = dayNum,
                    totalClaims = state.daily.totalClaims + 1,
                ),
                stats = state.stats.copy(
                    dailyClaimsCount = state.daily.totalClaims + 1,
                    totalCoinsEarned = state.stats.totalCoinsEarned + rewardDef.rewardCoins,
                ),
            ),
            message = "جایزه ${rewardDef.title} دریافت شد: +${PersianNormalizer.toPersianDigits(rewardDef.rewardCoins)} سکه",
            coinsDelta = rewardDef.rewardCoins,
        )
    }

    fun canClaimEventGift(state: GameSaveState, status: ActiveEventStatus?): Boolean {
        if (status == null || status.isPreview) return false
        return status.eventYearKey !in state.claimedEventYearKeys
    }

    fun claimEventGift(state: GameSaveState, status: ActiveEventStatus?): EconomyResult {
        if (status == null) return EconomyResult.Failure("در حال حاضر رویداد فعالی وجود ندارد.")
        if (status.isPreview) return EconomyResult.Failure("در حالت پیش‌نمایش امکان دریافت عیدی نیست. در تاریخ واقعی رویداد بازگردد!")
        if (status.eventYearKey in state.claimedEventYearKeys) {
            return EconomyResult.Failure("عیدی ${status.event.title} قبلاً دریافت شده است.")
        }
        val award = status.event.rewardCoins
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + award,
                claimedEventYearKeys = state.claimedEventYearKeys + status.eventYearKey,
                stats = state.stats.copy(totalCoinsEarned = state.stats.totalCoinsEarned + award),
            ),
            message = "عیدی ${status.event.title} دریافت شد: +${PersianNormalizer.toPersianDigits(award)} سکه!",
            coinsDelta = award,
        )
    }

    fun dailyChallengeLevelId(todayEpochDay: Long, totalLevels: Int = 150): Int {
        val safeTotal = totalLevels.coerceAtLeast(1)
        val idx = ((todayEpochDay * 37L + 13L) % safeTotal).let { if (it < 0) it + safeTotal else it }
        return idx.toInt() + 1
    }

    fun canClaimDailyChallenge(state: GameSaveState, todayEpochDay: Long): Boolean {
        return state.lastDailyChallengeEpochDay < todayEpochDay
    }

    const val WHEEL_COOLDOWN_MS = 4L * 60L * 60L * 1000L

    fun canSpinWheel(state: GameSaveState, nowEpochMs: Long): Boolean {
        if (state.lastWheelSpinEpochMs <= 0L) return true
        return (nowEpochMs - state.lastWheelSpinEpochMs) >= WHEEL_COOLDOWN_MS
    }

    fun wheelRemainingMinutes(state: GameSaveState, nowEpochMs: Long): Int {
        if (canSpinWheel(state, nowEpochMs)) return 0
        val remMs = (WHEEL_COOLDOWN_MS - (nowEpochMs - state.lastWheelSpinEpochMs)).coerceAtLeast(0L)
        return ((remMs + 59_999L) / 60_000L).toInt()
    }

    fun claimWheelReward(state: GameSaveState, prizeCoins: Int, nowEpochMs: Long): EconomyResult {
        if (!canSpinWheel(state, nowEpochMs)) {
            return EconomyResult.Failure("گردونه هنوز در حال شارژ است. کمی بعد دوباره سر بزنید!")
        }
        val safePrize = prizeCoins.coerceIn(5, 100)
        return EconomyResult.Success(
            newState = state.copy(
                coins = state.coins + safePrize,
                lastWheelSpinEpochMs = nowEpochMs,
                stats = state.stats.copy(totalCoinsEarned = state.stats.totalCoinsEarned + safePrize),
            ),
            message = "هدیه گردونه خوش‌یمن: +${PersianNormalizer.toPersianDigits(safePrize)} سکه!",
            coinsDelta = safePrize,
        )
    }
}

