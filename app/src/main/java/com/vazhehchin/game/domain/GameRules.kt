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

    const val MAX_COIN_BALANCE = 2_000_000
    const val CLOCK_ROLLBACK_GRACE_MS = 5L * 60L * 1000L
    const val WHEEL_COOLDOWN_MS = 4L * 60L * 60L * 1000L
    const val MAX_WHEEL_SPINS_PER_DAY = 4
    const val MAX_COMBO_LEVEL = 5
    const val COMBO_WINDOW_MS = 12_000L
    val WHEEL_PRIZES: List<Int> = listOf(15, 25, 10, 40, 20, 60)

    fun safeAddCoins(current: Int, delta: Int): Int {
        if (delta <= 0) return current.coerceIn(0, MAX_COIN_BALANCE)
        val sum = current.toLong() + delta.toLong()
        return sum.coerceIn(0L, MAX_COIN_BALANCE.toLong()).toInt()
    }

    fun isClockRolledBack(state: GameSaveState, nowEpochMs: Long): Boolean {
        if (state.maxSeenEpochMs <= 0L) return false
        return nowEpochMs + CLOCK_ROLLBACK_GRACE_MS < state.maxSeenEpochMs
    }

    fun observeClock(state: GameSaveState, nowEpochMs: Long): GameSaveState {
        if (nowEpochMs <= state.maxSeenEpochMs) return state
        return state.copy(maxSeenEpochMs = nowEpochMs)
    }

    fun computeComboBonus(nextCombo: Int): Int =
        if (nextCombo >= 2) (nextCombo.coerceAtMost(MAX_COMBO_LEVEL) - 1) * 3 else 0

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

            var coinsAwarded = 0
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

            val nextState = state.copy(
                coins = safeAddCoins(state.coins, coinsAwarded),
                highestUnlockedLevel = nextUnlocked,
                lastPlayedLevel = if (allDone && unlockedNow != null) unlockedNow else level.id,
                levelProgress = state.levelProgress + (level.id to updatedProg),
                rewardedCompletedLevels = rewardedLevels,
                rewardedPerfectLevels = rewardedPerfect,
                stats = state.stats.copy(
                    totalWordsFound = state.stats.totalWordsFound + 1,
                    totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, coinsAwarded),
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
                coins = safeAddCoins(state.coins, award),
                levelProgress = state.levelProgress + (level.id to updatedProg),
                globalBonusWordsFound = state.globalBonusWordsFound + globalBonusId,
                stats = state.stats.copy(
                    totalWordsFound = state.stats.totalWordsFound + 1,
                    totalBonusWordsFound = state.stats.totalBonusWordsFound + 1,
                    totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, award),
                ),
            )
            return nextState to WordSubmitOutcome.BonusFound(bonusMatch, award)
        }

        return state to WordSubmitOutcome.InvalidWord(rawInput)
    }

    fun spendCoins(state: GameSaveState, amount: Int): EconomyResult {
        if (amount < 0) return EconomyResult.Failure("مبلغ نامعتبر است.")
        if (amount == 0) return EconomyResult.Success(state, "", 0)
        if (state.coins < amount) {
            return EconomyResult.Failure("سکه کافی نیست! به ${PersianNormalizer.toPersianDigits(amount)} سکه نیاز دارید.")
        }
        return EconomyResult.Success(state.copy(coins = state.coins - amount), "", -amount)
    }

    fun buyShopItem(state: GameSaveState, item: ShopItem): EconomyResult {
        // Always resolve authoritative item definition & price from GameCatalogs (never trust caller price!)
        val catalogItem = GameCatalogs.shopItemById(item.id)
            ?: return EconomyResult.Failure("این آیتم در فروشگاه رسمی وجود ندارد.")
        if (catalogItem.id in state.ownedItemIds) {
            return EconomyResult.Failure("این آیتم قبلاً خریداری شده است.")
        }
        val spend = spendCoins(state, catalogItem.priceCoins)
        if (spend is EconomyResult.Failure) return spend
        val afterSpend = (spend as EconomyResult.Success).newState
        val equipped = equipItemInternal(afterSpend.equipped, catalogItem)
        return EconomyResult.Success(
            newState = afterSpend.copy(
                ownedItemIds = afterSpend.ownedItemIds + catalogItem.id,
                equipped = equipped,
            ),
            message = "«${catalogItem.name}» خریداری و فعال شد!",
            coinsDelta = -catalogItem.priceCoins,
        )
    }

    fun equipShopItem(state: GameSaveState, item: ShopItem): EconomyResult {
        val catalogItem = GameCatalogs.shopItemById(item.id)
            ?: return EconomyResult.Failure("این آیتم در فروشگاه رسمی وجود ندارد.")
        if (catalogItem.id !in state.ownedItemIds) {
            return EconomyResult.Failure("ابتدا باید این آیتم را تهیه کنید.")
        }
        return EconomyResult.Success(
            newState = state.copy(equipped = equipItemInternal(state.equipped, catalogItem)),
            message = "«${catalogItem.name}» فعال شد.",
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
        val official = GameCatalogs.missions.firstOrNull { it.id == def.id }
            ?: return EconomyResult.Failure("این مأموریت معتبر نیست.")
        if (official.id in state.claimedMissionIds) {
            return EconomyResult.Failure("جایزه این مأموریت قبلاً دریافت شده است.")
        }
        val progress = GameCatalogs.getMissionCurrentValue(official, state)
        if (progress < official.target) {
            return EconomyResult.Failure("این مأموریت هنوز تکمیل نشده است.")
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, official.rewardCoins),
                claimedMissionIds = state.claimedMissionIds + official.id,
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, official.rewardCoins)),
            ),
            message = "جایزه «${official.title}» دریافت شد: +${PersianNormalizer.toPersianDigits(official.rewardCoins)} سکه",
            coinsDelta = official.rewardCoins,
        )
    }

    fun claimAchievement(state: GameSaveState, def: AchievementDef): EconomyResult {
        val official = GameCatalogs.achievements.firstOrNull { it.id == def.id }
            ?: return EconomyResult.Failure("این دستاورد معتبر نیست.")
        if (official.id in state.claimedAchievementIds) {
            return EconomyResult.Failure("پاداش این دستاورد قبلاً دریافت شده است.")
        }
        val progress = GameCatalogs.getAchievementCurrentValue(official, state)
        if (progress < official.target) {
            return EconomyResult.Failure("این دستاورد هنوز آزاد نشده است.")
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, official.rewardCoins),
                claimedAchievementIds = state.claimedAchievementIds + official.id,
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, official.rewardCoins)),
            ),
            message = "دستاورد «${official.title}» دریافت شد: +${PersianNormalizer.toPersianDigits(official.rewardCoins)} سکه",
            coinsDelta = official.rewardCoins,
        )
    }

    fun claimChest(state: GameSaveState, chest: TreasureChestDef): EconomyResult {
        val official = GameCatalogs.chests.firstOrNull { it.levelMilestone == chest.levelMilestone }
            ?: return EconomyResult.Failure("این صندوق معتبر نیست.")
        if (official.levelMilestone in state.claimedChestLevels) {
            return EconomyResult.Failure("این صندوق قبلاً باز شده است.")
        }
        if (state.completedLevelsCount < official.levelMilestone) {
            return EconomyResult.Failure("برای باز کردن این صندوق باید ${PersianNormalizer.toPersianDigits(official.levelMilestone)} مرحله را کامل کنید.")
        }
        val owned = if (official.unlockShopItemId != null && GameCatalogs.shopItemById(official.unlockShopItemId) != null) {
            state.ownedItemIds + official.unlockShopItemId
        } else {
            state.ownedItemIds
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, official.rewardCoins),
                ownedItemIds = owned,
                claimedChestLevels = state.claimedChestLevels + official.levelMilestone,
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, official.rewardCoins)),
            ),
            message = "${official.title} باز شد! ${official.rewardDescription}",
            coinsDelta = official.rewardCoins,
        )
    }

    fun canClaimDaily(state: GameSaveState, todayEpochDay: Long, nowEpochMs: Long = todayEpochDay * 86_400_000L): Boolean {
        if (nowEpochMs > 0L && isClockRolledBack(state, nowEpochMs)) return false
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

    fun claimDailyReward(
        state: GameSaveState,
        todayEpochDay: Long,
        nowEpochMs: Long = todayEpochDay * 86_400_000L,
    ): EconomyResult {
        if (nowEpochMs > 0L && isClockRolledBack(state, nowEpochMs)) {
            return EconomyResult.Failure("تنظیم ساعت دستگاه به عقب تغییر کرده است؛ لطفاً ساعت گوشی را روی حالت خودکار قرار دهید.")
        }
        if (!canClaimDaily(state, todayEpochDay, nowEpochMs)) {
            return EconomyResult.Failure("جایزه امروز قبلاً دریافت شده است. فردا دوباره سر بزنید!")
        }
        val dayNum = nextDailyDayNumber(state, todayEpochDay)
        val rewardDef = GameCatalogs.dailyRewards.first { it.day == dayNum }
        val nextMaxEpoch = maxOf(state.maxSeenEpochMs, nowEpochMs)
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, rewardDef.rewardCoins),
                maxSeenEpochMs = nextMaxEpoch,
                daily = DailyRewardState(
                    lastClaimEpochDay = todayEpochDay,
                    streakDay = dayNum,
                    totalClaims = state.daily.totalClaims + 1,
                ),
                stats = state.stats.copy(
                    dailyClaimsCount = state.daily.totalClaims + 1,
                    totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, rewardDef.rewardCoins),
                ),
            ),
            message = "جایزه ${rewardDef.title} دریافت شد: +${PersianNormalizer.toPersianDigits(rewardDef.rewardCoins)} سکه",
            coinsDelta = rewardDef.rewardCoins,
        )
    }

    fun canClaimEventGift(state: GameSaveState, status: ActiveEventStatus?, nowEpochMs: Long = 0L): Boolean {
        if (status == null || status.isPreview) return false
        if (nowEpochMs > 0L && isClockRolledBack(state, nowEpochMs)) return false
        return status.eventYearKey !in state.claimedEventYearKeys
    }

    fun claimEventGift(
        state: GameSaveState,
        status: ActiveEventStatus?,
        nowEpochMs: Long = 0L,
    ): EconomyResult {
        if (status == null) return EconomyResult.Failure("در حال حاضر رویداد فعالی وجود ندارد.")
        if (status.isPreview) return EconomyResult.Failure("در حالت پیش‌نمایش امکان دریافت عیدی نیست. در تاریخ واقعی رویداد بازگردد!")
        if (nowEpochMs > 0L && isClockRolledBack(state, nowEpochMs)) {
            return EconomyResult.Failure("ساعت دستگاه به عقب تغییر کرده است؛ برای دریافت عیدی ساعت را روی حالت خودکار بگذارید.")
        }
        if (status.eventYearKey in state.claimedEventYearKeys) {
            return EconomyResult.Failure("عیدی ${status.event.title} قبلاً دریافت شده است.")
        }
        val award = status.event.rewardCoins
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, award),
                maxSeenEpochMs = maxOf(state.maxSeenEpochMs, nowEpochMs),
                claimedEventYearKeys = state.claimedEventYearKeys + status.eventYearKey,
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, award)),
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

    fun canClaimDailyChallenge(state: GameSaveState, todayEpochDay: Long, nowEpochMs: Long = 0L): Boolean {
        if (nowEpochMs > 0L && isClockRolledBack(state, nowEpochMs)) return false
        return state.lastDailyChallengeEpochDay < todayEpochDay
    }

    fun canSpinWheel(state: GameSaveState, nowEpochMs: Long): Boolean {
        if (isClockRolledBack(state, nowEpochMs)) return false
        val todayDay = nowEpochMs / 86_400_000L
        if (state.lastWheelSpinEpochDay == todayDay && state.wheelSpinCountToday >= MAX_WHEEL_SPINS_PER_DAY) {
            return false
        }
        if (state.lastWheelSpinEpochMs <= 0L) return true
        val effectiveNow = maxOf(nowEpochMs, state.maxSeenEpochMs)
        return (effectiveNow - state.lastWheelSpinEpochMs) >= WHEEL_COOLDOWN_MS
    }

    fun wheelRemainingMinutes(state: GameSaveState, nowEpochMs: Long): Int {
        if (canSpinWheel(state, nowEpochMs)) return 0
        if (isClockRolledBack(state, nowEpochMs)) return 240
        val todayDay = nowEpochMs / 86_400_000L
        if (state.lastWheelSpinEpochDay == todayDay && state.wheelSpinCountToday >= MAX_WHEEL_SPINS_PER_DAY) {
            val nextDayMs = (todayDay + 1L) * 86_400_000L
            return (((nextDayMs - nowEpochMs).coerceAtLeast(60_000L) + 59_999L) / 60_000L).toInt()
        }
        val remMs = (WHEEL_COOLDOWN_MS - (nowEpochMs - state.lastWheelSpinEpochMs)).coerceAtLeast(0L)
        return ((remMs + 59_999L) / 60_000L).toInt()
    }

    /**
     * Authoritative sector-based wheel payout: never trusts arbitrary coin integers from UI.
     */
    fun claimWheelRewardByIndex(state: GameSaveState, sectorIndex: Int, nowEpochMs: Long): EconomyResult {
        if (isClockRolledBack(state, nowEpochMs)) {
            return EconomyResult.Failure("تغییر ساعت دستگاه به عقب تشخیص داده شد؛ گردونه موقتاً متوقف است.")
        }
        if (sectorIndex !in WHEEL_PRIZES.indices) {
            return EconomyResult.Failure("نتیجه گردونه معتبر نیست.")
        }
        if (!canSpinWheel(state, nowEpochMs)) {
            return EconomyResult.Failure("گردونه هنوز در حال شارژ است. کمی بعد دوباره سر بزنید!")
        }
        val safePrize = WHEEL_PRIZES[sectorIndex]
        val todayDay = nowEpochMs / 86_400_000L
        val nextSpinCount = if (state.lastWheelSpinEpochDay == todayDay) state.wheelSpinCountToday + 1 else 1
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, safePrize),
                lastWheelSpinEpochMs = nowEpochMs,
                lastWheelSpinEpochDay = todayDay,
                wheelSpinCountToday = nextSpinCount,
                maxSeenEpochMs = maxOf(state.maxSeenEpochMs, nowEpochMs),
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, safePrize)),
            ),
            message = "هدیه گردونه خوش‌یمن: +${PersianNormalizer.toPersianDigits(safePrize)} سکه!",
            coinsDelta = safePrize,
        )
    }

    fun claimWheelReward(state: GameSaveState, prizeCoins: Int, nowEpochMs: Long): EconomyResult {
        val idx = WHEEL_PRIZES.indexOf(prizeCoins)
        if (idx == -1) return EconomyResult.Failure("مبلغ جایزه گردونه معتبر نیست.")
        return claimWheelRewardByIndex(state, idx, nowEpochMs)
    }

    /**
     * Applies a real-money coin pack purchase strictly after SERVER verification.
     * Enforces:
     * - Verification status == Verified
     * - Official CoinStoreCatalog pack lookup
     * - Exact coin count match with catalog pack
     * - Strict idempotency via processedTransactionIds ledger (zero replay / double-credit!)
     */
    fun applyVerifiedCoinPurchase(
        state: GameSaveState,
        receipt: com.vazhehchin.game.store.PurchaseReceipt,
        verification: com.vazhehchin.game.store.ReceiptVerificationResult,
    ): EconomyResult {
        if (verification !is com.vazhehchin.game.store.ReceiptVerificationResult.Verified) {
            val reason = (verification as? com.vazhehchin.game.store.ReceiptVerificationResult.Rejected)?.reason
                ?: "تأیید تراکنش انجام نشد."
            return EconomyResult.Failure(reason)
        }
        val orderId = verification.orderId.trim()
        if (orderId.isEmpty() || orderId != receipt.orderId.trim()) {
            return EconomyResult.Failure("شناسه تراکنش معتبر نیست.")
        }
        if (orderId in state.processedTransactionIds) {
            return EconomyResult.Failure("این رسید پرداخت قبلاً روی حساب اعمال شده است.")
        }
        val pack = com.vazhehchin.game.store.CoinStoreCatalog.packById(verification.packId)
            ?: return EconomyResult.Failure("بسته سکه انتخابی در فروشگاه رسمی وجود ندارد.")
        if (verification.packId != receipt.packId || verification.coinsGranted != pack.coins) {
            return EconomyResult.Failure("مغایرت در اطلاعات بسته سکه؛ تراکنش اعمال نشد.")
        }
        return EconomyResult.Success(
            newState = state.copy(
                coins = safeAddCoins(state.coins, pack.coins),
                processedTransactionIds = state.processedTransactionIds + orderId,
                stats = state.stats.copy(totalCoinsEarned = safeAddCoins(state.stats.totalCoinsEarned, pack.coins)),
            ),
            message = "خرید «${pack.title}» تأیید شد! +${PersianNormalizer.toPersianDigits(pack.coins)} سکه به حساب شما افزوده شد.",
            coinsDelta = pack.coins,
        )
    }
}

