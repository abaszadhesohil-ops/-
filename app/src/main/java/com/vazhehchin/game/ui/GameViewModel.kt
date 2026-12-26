package com.vazhehchin.game.ui

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vazhehchin.game.audio.GameSoundEngine
import com.vazhehchin.game.audio.HapticHelper
import com.vazhehchin.game.data.GameAssetsRepository
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.storage.AndroidKeystoreSigner
import com.vazhehchin.game.storage.DataStoreGameStorage
import com.vazhehchin.game.storage.GameStateSerializer
import com.vazhehchin.game.storage.GameStorageGateway
import com.vazhehchin.game.storage.SignedBackupCodec
import com.vazhehchin.game.store.CoinStoreGateway
import com.vazhehchin.game.store.UnconfiguredCoinStoreGateway
import com.vazhehchin.game.update.AppUpdateManager
import com.vazhehchin.game.update.AppUpdateManifest
import com.vazhehchin.game.update.UpdateCheckResult
import com.vazhehchin.game.update.UpdateDownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class FeedbackKind { NONE, SUCCESS, BONUS, ALREADY, ERROR, HINT }

data class BannerMessage(
    val id: Long,
    val text: String,
    val kind: FeedbackKind,
)

data class LevelCompleteSummary(
    val levelId: Int,
    val stars: Int,
    val coinsEarned: Int,
    val unlockedNextLevel: Int?,
    val newlyClaimableChest: TreasureChestDef?,
    val unlockedNewZone: ZoneInfo?,
)

data class MainUiState(
    val isLoading: Boolean = true,
    val loadingProgress: Float = 0.08f,
    val loadingMessage: String = "در حال آماده‌سازی واژه‌چین...",
    val levels: List<GameLevel> = emptyList(),
    val save: GameSaveState = GameSaveState(),
    val activeLevelId: Int = 1,
    val wheelOrder: List<String> = emptyList(),
    val guidedPathIndices: List<Int> = emptyList(),
    val lastFeedbackKind: FeedbackKind = FeedbackKind.NONE,
    val lastWordFoundKey: String? = null,
    val wordFoundAnimNonce: Long = 0L,
    val shakeNonce: Long = 0L,
    val banner: BannerMessage? = null,
    val unlockedAchievementToast: AchievementDef? = null,
    val levelCompleteSummary: LevelCompleteSummary? = null,
    val pendingChestPopup: TreasureChestDef? = null,
    val isDailyChallengeMode: Boolean = false,
    val todayEpochDay: Long = currentUtcEpochDay(),
    val todayGregorian: Triple<Int, Int, Int> = IranianCalendar.todayGregorian(),
    val nowEpochMs: Long = System.currentTimeMillis(),
    val comboCount: Int = 0,
    val lastWordTimestampMs: Long = 0L,
    val lastCoinPopupText: String? = null,
    val coinPopupNonce: Long = 0L,
    val updateCheckResult: UpdateCheckResult = UpdateCheckResult.Idle,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val showUpdateDialog: Boolean = false,
) {
    val activeLevel: GameLevel?
        get() = levels.firstOrNull { it.id == activeLevelId }

    val activeLevelProgress: LevelProgress
        get() = save.levelProgress[activeLevelId] ?: LevelProgress(levelId = activeLevelId)

    val canClaimDailyToday: Boolean
        get() = GameRules.canClaimDaily(save, todayEpochDay, nowEpochMs)

    /** 100% automatic Iranian calendar holiday theme (no manual override buttons). */
    val activeEvent: ActiveEventStatus?
        get() = IranianEventsCatalog.resolveAutoEvent(
            gy = todayGregorian.first,
            gm = todayGregorian.second,
            gd = todayGregorian.third,
        )

    val canClaimActiveEventGift: Boolean
        get() = GameRules.canClaimEventGift(save, activeEvent, nowEpochMs)

    val dailyChallengeLevelId: Int
        get() = GameRules.dailyChallengeLevelId(todayEpochDay, levels.size.coerceAtLeast(150))

    val canClaimDailyChallenge: Boolean
        get() = GameRules.canClaimDailyChallenge(save, todayEpochDay, nowEpochMs)

    val clockAnomalyDetected: Boolean
        get() = GameRules.isClockRolledBack(save, nowEpochMs)

    val canSpinWheel: Boolean
        get() = GameRules.canSpinWheel(save, nowEpochMs)

    val wheelRemainingMinutes: Int
        get() = GameRules.wheelRemainingMinutes(save, nowEpochMs)

    val claimableMissionsCount: Int
        get() = GameCatalogs.missions.count {
            it.id !in save.claimedMissionIds && GameCatalogs.getMissionCurrentValue(it, save) >= it.target
        }

    val claimableAchievementsCount: Int
        get() = GameCatalogs.achievements.count {
            it.id !in save.claimedAchievementIds && GameCatalogs.getAchievementCurrentValue(it, save) >= it.target
        }

    val claimableChestsCount: Int
        get() = GameCatalogs.chests.count {
            it.levelMilestone !in save.claimedChestLevels && save.completedLevelsCount >= it.levelMilestone
        }
}

private fun currentUtcEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val assetsRepo = GameAssetsRepository(application)
    private val storage: GameStorageGateway = DataStoreGameStorage(application)
    private val sound = GameSoundEngine(application)
    private val haptics = HapticHelper(application)
    private val saveMutex = Mutex()
    val storeGateway: CoinStoreGateway = UnconfiguredCoinStoreGateway()

    private var dictionary: Set<String> = emptySet()
    private var messageCounter = 1L
    private var bannerJob: Job? = null
    private var achieveToastJob: Job? = null

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingProgress = 0.16f, loadingMessage = "در حال بارگذاری فرهنگ واژه‌های فارسی...") }
            val dict = withContext(Dispatchers.IO) { assetsRepo.loadDictionary() }
            dictionary = dict

            _uiState.update { it.copy(loadingProgress = 0.38f, loadingMessage = "آماده‌سازی ۱۵۰ مرحله و ۷ مسیر...") }
            val levels = withContext(Dispatchers.IO) { assetsRepo.loadLevels() }

            _uiState.update { it.copy(loadingProgress = 0.62f, loadingMessage = "بررسی صحت و بازیابی پیشرفت شما...") }
            val loaded = withContext(Dispatchers.IO) { storage.loadState() }
            val nowMs = System.currentTimeMillis()
            val saved = GameRules.observeClock(loaded, nowMs)
            if (saved !== loaded) {
                withContext(Dispatchers.IO) { storage.saveState(saved) }
            }

            _uiState.update { it.copy(loadingProgress = 0.82f, loadingMessage = "کوک کردن ساز و نوای ایرانی...") }
            sound.warmUp()
            val todayG = IranianCalendar.todayGregorian()
            val autoEvent = IranianEventsCatalog.resolveAutoEvent(todayG.first, todayG.second, todayG.third)
            sound.updateSettings(saved.settings.soundEnabled, saved.settings.musicEnabled)
            sound.updateMusicTheme(autoEvent?.event?.musicTheme ?: HolidayMusicTheme.CLASSIC)
            if (saved.settings.musicEnabled) sound.startMusicIfNeeded()

            val startLvl = saved.lastPlayedLevel.coerceIn(1, levels.size.coerceAtLeast(1))
            val activeLvl = levels.firstOrNull { it.id == startLvl }
            _uiState.update {
                it.copy(
                    loadingProgress = 1f,
                    loadingMessage = "آماده برای آغاز ماجراجویی!",
                    levels = levels,
                    save = saved,
                    activeLevelId = startLvl,
                    wheelOrder = activeLvl?.letters ?: emptyList(),
                    todayEpochDay = currentUtcEpochDay(),
                    todayGregorian = todayG,
                    nowEpochMs = nowMs,
                )
            }
            // Brief frame allow for smooth progress bar completion before crossfade (not a fake wait!)
            delay(180L)
            _uiState.update { it.copy(isLoading = false) }
            // Non-blocking background update check (fails silently when offline!)
            checkForUpdates(manual = false)
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (manual) {
            _uiState.update { it.copy(updateCheckResult = UpdateCheckResult.Checking) }
        }
        viewModelScope.launch {
            val result = AppUpdateManager.checkForUpdates(getApplication())
            _uiState.update { current ->
                val openDialog = result is UpdateCheckResult.UpdateAvailable
                current.copy(
                    updateCheckResult = result,
                    showUpdateDialog = if (openDialog) true else current.showUpdateDialog,
                )
            }
            if (manual) {
                when (result) {
                    is UpdateCheckResult.UpToDate -> showBanner("شما آخرین نسخه واژه‌چین (${result.currentVersionName}) را دارید.", FeedbackKind.SUCCESS)
                    is UpdateCheckResult.Offline -> showBanner("اتصال اینترنت برقرار نیست؛ بازی به‌صورت آفلاین در دسترس است.", FeedbackKind.HINT)
                    is UpdateCheckResult.Error -> showBanner(result.message, FeedbackKind.ERROR)
                    is UpdateCheckResult.UpdateAvailable -> showBanner("نسخه جدید ${result.manifest.versionName} آماده است!", FeedbackKind.BONUS)
                    else -> Unit
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        val current = _uiState.value.updateCheckResult
        if (current is UpdateCheckResult.UpdateAvailable && current.isMandatory) {
            return
        }
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startUpdateDownload(manifest: AppUpdateManifest) {
        _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(0)) }
        viewModelScope.launch {
            val state = AppUpdateManager.downloadAndVerifyApk(
                context = getApplication(),
                manifest = manifest,
                onProgress = { pct ->
                    _uiState.update { it.copy(updateDownloadState = UpdateDownloadState.Downloading(pct)) }
                },
            )
            _uiState.update { it.copy(updateDownloadState = state) }
            if (state is UpdateDownloadState.ReadyToInstall) {
                showBanner("فایل تأیید شد؛ در حال باز کردن نصب‌کننده اندروید...", FeedbackKind.SUCCESS)
                AppUpdateManager.launchInstallIntent(getApplication(), state.apkFile)
            } else if (state is UpdateDownloadState.Failed) {
                showBanner(state.reason, FeedbackKind.ERROR)
            }
        }
    }

    fun openOfficialUpdateUrl(manifest: AppUpdateManifest) {
        val opened = AppUpdateManager.openOfficialDownloadPage(getApplication(), manifest.downloadUrl)
        if (!opened) {
            showBanner("امکان باز کردن لینک رسمی دانلود وجود ندارد.", FeedbackKind.ERROR)
        }
    }

    fun installVerifiedApk(apkFile: java.io.File) {
        if (!AppUpdateManager.launchInstallIntent(getApplication(), apkFile)) {
            showBanner("اجازه نصب از منابع نامشخص را در تنظیمات اندروید بررسی کنید.", FeedbackKind.ERROR)
        }
    }

    fun startLevel(levelId: Int, asDailyChallenge: Boolean = false) {
        val state = _uiState.value
        val level = state.levels.firstOrNull { it.id == levelId } ?: return
        if (!asDailyChallenge && !GameRules.isLevelUnlocked(state.save, levelId)) {
            showBanner("ابتدا مرحله قبل را کامل کنید!", FeedbackKind.ERROR)
            return
        }
        sound.playLevelTransition()
        val updatedSave = if (asDailyChallenge) state.save else state.save.copy(lastPlayedLevel = levelId)
        if (!asDailyChallenge) persistSave(updatedSave)
        _uiState.update {
            it.copy(
                save = updatedSave,
                activeLevelId = levelId,
                wheelOrder = level.letters,
                guidedPathIndices = emptyList(),
                lastFeedbackKind = FeedbackKind.NONE,
                levelCompleteSummary = null,
                comboCount = 0,
                lastWordTimestampMs = 0L,
                lastCoinPopupText = null,
                isDailyChallengeMode = asDailyChallenge,
                nowEpochMs = System.currentTimeMillis(),
            )
        }
    }

    fun startDailyChallenge() {
        val state = _uiState.value
        startLevel(state.dailyChallengeLevelId, asDailyChallenge = true)
    }

    fun completeTutorial() {
        val state = _uiState.value
        if (state.save.tutorialCompleted) return
        val updated = state.save.copy(tutorialCompleted = true)
        persistSave(updated)
        _uiState.update { it.copy(save = updated) }
    }

    fun claimActiveEventGift() {
        val status = _uiState.value.activeEvent
        val now = System.currentTimeMillis()
        when (val res = GameRules.claimEventGift(_uiState.value.save, status, now)) {
            is EconomyResult.Success -> {
                sound.playChestOpen()
                haptics.success(_uiState.value.save.settings.vibrationEnabled)
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState, nowEpochMs = now) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> {
                sound.playWordWrong()
                showBanner(res.reason, FeedbackKind.ERROR)
            }
        }
    }

    fun onWheelTick() {
        sound.playWheelTick()
        haptics.tick(_uiState.value.save.settings.vibrationEnabled)
    }

    fun onWheelStop() {
        sound.playWheelStop()
        haptics.success(_uiState.value.save.settings.vibrationEnabled)
    }

    fun claimWheelPrizeByIndex(sectorIndex: Int) {
        val now = System.currentTimeMillis()
        val prevSave = _uiState.value.save
        when (val res = GameRules.claimWheelRewardByIndex(prevSave, sectorIndex, now)) {
            is EconomyResult.Success -> {
                if (res.coinsDelta >= 40) sound.playSpecialWhistle() else sound.playCoin()
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState, nowEpochMs = now) }
                showBanner(res.message, FeedbackKind.BONUS)
                checkNewlyUnlockedAchievement(prevSave, res.newState)
            }
            is EconomyResult.Failure -> {
                sound.playWordWrong()
                showBanner(res.reason, FeedbackKind.ERROR)
            }
        }
    }

    fun claimWheelPrize(prizeCoins: Int) {
        val idx = GameRules.WHEEL_PRIZES.indexOf(prizeCoins)
        if (idx >= 0) claimWheelPrizeByIndex(idx)
    }

    fun refreshWheelClock() {
        val now = System.currentTimeMillis()
        val current = _uiState.value.save
        val updated = GameRules.observeClock(current, now)
        if (updated !== current) persistSave(updated)
        _uiState.update { it.copy(save = updated, nowEpochMs = now) }
    }

    fun exportBackupCode(): String {
        val json = GameStateSerializer.encode(_uiState.value.save)
        val signed = SignedBackupCodec.encode(json, AndroidKeystoreSigner)
        return signed ?: ""
    }

    fun importBackupCode(rawCode: String): Boolean {
        return when (val decoded = SignedBackupCodec.decode(rawCode, AndroidKeystoreSigner)) {
            is SignedBackupCodec.DecodeResult.LegacyUnsignedRejected -> {
                showBanner("کدهای پشتیبان قدیمی بدون امضای امنیتی پذیرفته نمی‌شوند.", FeedbackKind.ERROR)
                false
            }
            is SignedBackupCodec.DecodeResult.InvalidSignature -> {
                showBanner("امضای امنیتی کد پشتیبان نامعتبر است یا تغییر داده شده؛ اطلاعات شما دست‌نخورده ماند.", FeedbackKind.ERROR)
                false
            }
            is SignedBackupCodec.DecodeResult.Malformed -> {
                showBanner("ساختار کد پشتیبان معتبر نیست.", FeedbackKind.ERROR)
                false
            }
            is SignedBackupCodec.DecodeResult.Valid -> {
                val restored = GameStateSerializer.decodeStrict(decoded.jsonPayload) ?: run {
                    showBanner("کد پشتیبان آسیب‌دیده است؛ اطلاعات فعلی شما حفظ شد.", FeedbackKind.ERROR)
                    return false
                }
                val safeRestored = GameRules.observeClock(restored, System.currentTimeMillis())
                persistSave(safeRestored)
                val lvl = _uiState.value.levels.firstOrNull { it.id == safeRestored.lastPlayedLevel }
                _uiState.update {
                    it.copy(
                        save = safeRestored,
                        activeLevelId = safeRestored.lastPlayedLevel.coerceIn(1, it.levels.size.coerceAtLeast(1)),
                        wheelOrder = lvl?.letters ?: it.wheelOrder,
                    )
                }
                sound.playAchievement()
                showBanner("پیشرفت بازی با تأیید امضای امنیتی بازیابی شد!", FeedbackKind.SUCCESS)
                true
            }
        }
    }

    fun shuffleWheel() {
        val current = _uiState.value.wheelOrder
        if (current.size <= 1) return
        sound.playButtonClick()
        haptics.tick(_uiState.value.save.settings.vibrationEnabled)
        var shuffled = current.shuffled()
        var tries = 0
        while (shuffled == current && tries < 5) {
            shuffled = current.shuffled()
            tries++
        }
        _uiState.update {
            it.copy(
                wheelOrder = shuffled,
                guidedPathIndices = emptyList(),
            )
        }
    }

    /** Lightweight feedback trigger called locally on drag step without recomposing the app tree. */
    fun onLetterStepFeedback(stepIndex: Int) {
        sound.playLetterSelect(stepIndex)
        haptics.tick(_uiState.value.save.settings.vibrationEnabled)
    }

    fun submitWord(rawWord: String) {
        val state = _uiState.value
        val level = state.activeLevel ?: return
        if (rawWord.isEmpty()) return

        val (newSave, outcome) = GameRules.evaluateWord(
            state = state.save,
            level = level,
            rawInput = rawWord,
            dictionary = dictionary,
        )

        when (outcome) {
            is WordSubmitOutcome.TargetFound -> {
                val nowMs = System.currentTimeMillis()
                val nextCombo = if (state.lastWordTimestampMs > 0L && (nowMs - state.lastWordTimestampMs) in 0L..GameRules.COMBO_WINDOW_MS) {
                    (state.comboCount + 1).coerceAtMost(GameRules.MAX_COMBO_LEVEL)
                } else 1
                val comboBonus = GameRules.computeComboBonus(nextCombo)

                val vib = state.save.settings.vibrationEnabled
                if (outcome.levelJustCompleted) {
                    sound.playLevelComplete()
                    haptics.success(vib)
                } else if (nextCombo >= 2) {
                    sound.playComboChime(nextCombo)
                    haptics.success(vib)
                } else {
                    sound.playWordCorrect()
                    haptics.success(vib)
                }
                val today = currentUtcEpochDay()
                var finalSave = newSave.copy(tutorialCompleted = newSave.tutorialCompleted || (level.id == 1))
                var totalCoinsAwarded = outcome.coinsAwarded
                if (comboBonus > 0) {
                    totalCoinsAwarded += comboBonus
                    finalSave = finalSave.copy(
                        coins = GameRules.safeAddCoins(finalSave.coins, comboBonus),
                        stats = finalSave.stats.copy(totalCoinsEarned = GameRules.safeAddCoins(finalSave.stats.totalCoinsEarned, comboBonus)),
                    )
                }
                if (outcome.levelJustCompleted && state.isDailyChallengeMode &&
                    GameRules.canClaimDailyChallenge(finalSave, today, nowMs)
                ) {
                    val dailyBonus = 40
                    totalCoinsAwarded += dailyBonus
                    finalSave = finalSave.copy(
                        coins = GameRules.safeAddCoins(finalSave.coins, dailyBonus),
                        lastDailyChallengeEpochDay = today,
                        stats = finalSave.stats.copy(totalCoinsEarned = GameRules.safeAddCoins(finalSave.stats.totalCoinsEarned, dailyBonus)),
                    )
                }
                persistSave(finalSave)

                val prevCompleted = state.save.completedLevelsCount
                val nowCompleted = finalSave.completedLevelsCount
                val newlyChest = if (outcome.levelJustCompleted) {
                    GameCatalogs.chests.firstOrNull {
                        it.levelMilestone in (prevCompleted + 1)..nowCompleted &&
                            it.levelMilestone !in finalSave.claimedChestLevels
                    }
                } else null

                val unlockedZone = if (outcome.unlockedLevelId != null) {
                    val prevZ = GameCatalogs.zoneForLevel(level.id)
                    val nextZ = GameCatalogs.zoneForLevel(outcome.unlockedLevelId)
                    if (nextZ.index > prevZ.index) nextZ else null
                } else null

                val summary = if (outcome.levelJustCompleted) {
                    LevelCompleteSummary(
                        levelId = level.id,
                        stars = outcome.starsEarned,
                        coinsEarned = totalCoinsAwarded,
                        unlockedNextLevel = outcome.unlockedLevelId,
                        newlyClaimableChest = newlyChest,
                        unlockedNewZone = unlockedZone,
                    )
                } else null

                val popupText = if (comboBonus > 0) {
                    "+${PersianNormalizer.toPersianDigits(comboBonus)} سکه • کومبو ×${PersianNormalizer.toPersianDigits(nextCombo)}"
                } else null

                _uiState.update {
                    it.copy(
                        save = finalSave,
                        guidedPathIndices = emptyList(),
                        lastFeedbackKind = FeedbackKind.SUCCESS,
                        lastWordFoundKey = outcome.word.key,
                        wordFoundAnimNonce = it.wordFoundAnimNonce + 1,
                        comboCount = nextCombo,
                        lastWordTimestampMs = nowMs,
                        lastCoinPopupText = popupText,
                        coinPopupNonce = if (popupText != null) it.coinPopupNonce + 1 else it.coinPopupNonce,
                        levelCompleteSummary = summary,
                    )
                }
                if (outcome.levelJustCompleted) {
                    if (level.id % 5 == 0) sound.playSpecialWhistle()
                } else if (nextCombo >= 2) {
                    showBanner(
                        "فوق‌العاده! کومبو ×${PersianNormalizer.toPersianDigits(nextCombo)} (+${PersianNormalizer.toPersianDigits(comboBonus)} سکه)",
                        FeedbackKind.BONUS,
                    )
                } else {
                    showBanner("آفرین! «${outcome.word.display}» پیدا شد.", FeedbackKind.SUCCESS)
                }
                checkNewlyUnlockedAchievement(state.save, finalSave)
            }

            is WordSubmitOutcome.BonusFound -> {
                val nowMs = System.currentTimeMillis()
                val nextCombo = if (state.lastWordTimestampMs > 0L && (nowMs - state.lastWordTimestampMs) in 0L..GameRules.COMBO_WINDOW_MS) {
                    (state.comboCount + 1).coerceAtMost(GameRules.MAX_COMBO_LEVEL)
                } else 1
                val comboBonus = GameRules.computeComboBonus(nextCombo)
                val finalSave = if (comboBonus > 0) {
                    newSave.copy(
                        coins = GameRules.safeAddCoins(newSave.coins, comboBonus),
                        stats = newSave.stats.copy(totalCoinsEarned = GameRules.safeAddCoins(newSave.stats.totalCoinsEarned, comboBonus)),
                    )
                } else newSave
                val gainedTotal = outcome.coinsAwarded + comboBonus

                if (nextCombo >= 2) sound.playComboChime(nextCombo) else sound.playBonusWord()
                haptics.success(state.save.settings.vibrationEnabled)
                persistSave(finalSave)
                val popupText = "+${PersianNormalizer.toPersianDigits(gainedTotal)} سکه"
                _uiState.update {
                    it.copy(
                        save = finalSave,
                        lastFeedbackKind = FeedbackKind.BONUS,
                        wordFoundAnimNonce = it.wordFoundAnimNonce + 1,
                        comboCount = nextCombo,
                        lastWordTimestampMs = nowMs,
                        lastCoinPopupText = popupText,
                        coinPopupNonce = it.coinPopupNonce + 1,
                    )
                }
                showBanner(
                    "کلمه مخفی «${outcome.word.display}»! +${PersianNormalizer.toPersianDigits(gainedTotal)} سکه",
                    FeedbackKind.BONUS,
                )
                checkNewlyUnlockedAchievement(state.save, finalSave)
            }

            is WordSubmitOutcome.AlreadyFound -> {
                sound.playButtonClick()
                _uiState.update { it.copy(lastFeedbackKind = FeedbackKind.ALREADY) }
                showBanner("«${outcome.displayWord}» قبلاً پیدا شده است.", FeedbackKind.ALREADY)
            }

            is WordSubmitOutcome.TooShort -> Unit

            is WordSubmitOutcome.InvalidWord -> {
                sound.playWordWrong()
                haptics.error(state.save.settings.vibrationEnabled)
                _uiState.update {
                    it.copy(
                        lastFeedbackKind = FeedbackKind.ERROR,
                        shakeNonce = it.shakeNonce + 1,
                    )
                }
                showBanner("این کلمه در فهرست واژه‌های مرحله نیست.", FeedbackKind.ERROR)
            }
        }
    }

    fun dismissLevelComplete() {
        _uiState.update { it.copy(levelCompleteSummary = null) }
    }

    // --- Hints ---

    fun useHintRevealLetter() {
        val state = _uiState.value
        val level = state.activeLevel ?: return
        val prog = state.activeLevelProgress
        val cost = GameCatalogs.economy.hintRevealLetterCost

        val unfound = level.targetWords.firstOrNull { it.key !in prog.foundTargetKeys } ?: run {
            showBanner("همه کلمات این مرحله پیدا شده‌اند!", FeedbackKind.HINT)
            return
        }
        val alreadyRevealed = prog.revealedLetters[unfound.key] ?: emptySet()
        val unrevealedIndex = unfound.key.indices.firstOrNull { it !in alreadyRevealed } ?: run {
            showBanner("تمام حروف این کلمه نمایش داده شده‌اند.", FeedbackKind.HINT)
            return
        }

        val spend = GameRules.spendCoins(state.save, cost)
        if (spend is EconomyResult.Failure) {
            sound.playWordWrong()
            showBanner(spend.reason, FeedbackKind.ERROR)
            return
        }

        sound.playCoin()
        val updatedRevealed = prog.revealedLetters.toMutableMap()
        updatedRevealed[unfound.key] = alreadyRevealed + unrevealedIndex
        val updatedProg = prog.copy(
            revealedLetters = updatedRevealed,
            hintsUsedInRun = prog.hintsUsedInRun + 1,
        )
        val afterSpend = (spend as EconomyResult.Success).newState
        val newSave = afterSpend.copy(
            levelProgress = afterSpend.levelProgress + (level.id to updatedProg),
            stats = afterSpend.stats.copy(totalHintsUsed = afterSpend.stats.totalHintsUsed + 1),
        )
        persistSave(newSave)
        _uiState.update { it.copy(save = newSave) }
        showBanner("یک حرف از کلمه هدف نمایان شد.", FeedbackKind.HINT)
    }

    fun useHintRevealWord() {
        val state = _uiState.value
        val level = state.activeLevel ?: return
        val prog = state.activeLevelProgress
        val cost = GameCatalogs.economy.hintRevealWordCost

        val unfound = level.targetWords.firstOrNull { it.key !in prog.foundTargetKeys } ?: run {
            showBanner("همه کلمات این مرحله پیدا شده‌اند!", FeedbackKind.HINT)
            return
        }

        val spend = GameRules.spendCoins(state.save, cost)
        if (spend is EconomyResult.Failure) {
            sound.playWordWrong()
            showBanner(spend.reason, FeedbackKind.ERROR)
            return
        }

        val afterSpend = (spend as EconomyResult.Success).newState
        val preHintProg = prog.copy(hintsUsedInRun = prog.hintsUsedInRun + 1)
        val preState = afterSpend.copy(
            levelProgress = afterSpend.levelProgress + (level.id to preHintProg),
            stats = afterSpend.stats.copy(totalHintsUsed = afterSpend.stats.totalHintsUsed + 1),
        )
        val (baseNewSave, outcome) = GameRules.evaluateWord(preState, level, unfound.key, dictionary)
        val completedNow = (outcome as? WordSubmitOutcome.TargetFound)?.levelJustCompleted == true
        val nowMs = System.currentTimeMillis()
        val today = currentUtcEpochDay()
        var finalSave = baseNewSave
        var coinsAwarded = (outcome as? WordSubmitOutcome.TargetFound)?.coinsAwarded ?: 0
        if (completedNow && state.isDailyChallengeMode &&
            GameRules.canClaimDailyChallenge(finalSave, today, nowMs)
        ) {
            val dailyBonus = 40
            coinsAwarded += dailyBonus
            finalSave = finalSave.copy(
                coins = GameRules.safeAddCoins(finalSave.coins, dailyBonus),
                lastDailyChallengeEpochDay = today,
                stats = finalSave.stats.copy(totalCoinsEarned = GameRules.safeAddCoins(finalSave.stats.totalCoinsEarned, dailyBonus)),
            )
        }
        persistSave(finalSave)

        if (completedNow) {
            sound.playLevelComplete()
            val tf = outcome as WordSubmitOutcome.TargetFound
            val prevCompleted = state.save.completedLevelsCount
            val nowCompleted = finalSave.completedLevelsCount
            val newlyChest = GameCatalogs.chests.firstOrNull {
                it.levelMilestone in (prevCompleted + 1)..nowCompleted &&
                    it.levelMilestone !in finalSave.claimedChestLevels
            }
            val unlockedZone = tf.unlockedLevelId?.let { nextId ->
                val p = GameCatalogs.zoneForLevel(level.id)
                val n = GameCatalogs.zoneForLevel(nextId)
                if (n.index > p.index) n else null
            }
            _uiState.update {
                it.copy(
                    save = finalSave,
                    guidedPathIndices = emptyList(),
                    comboCount = 0,
                    lastWordTimestampMs = 0L,
                    wordFoundAnimNonce = it.wordFoundAnimNonce + 1,
                    levelCompleteSummary = LevelCompleteSummary(
                        levelId = level.id,
                        stars = tf.starsEarned,
                        coinsEarned = coinsAwarded,
                        unlockedNextLevel = tf.unlockedLevelId,
                        newlyClaimableChest = newlyChest,
                        unlockedNewZone = unlockedZone,
                    ),
                )
            }
            checkNewlyUnlockedAchievement(state.save, finalSave)
        } else {
            sound.playWordCorrect()
            _uiState.update {
                it.copy(
                    save = finalSave,
                    guidedPathIndices = emptyList(),
                    lastWordFoundKey = unfound.key,
                    wordFoundAnimNonce = it.wordFoundAnimNonce + 1,
                )
            }
            showBanner("کلمه «${unfound.display}» آشکار شد!", FeedbackKind.HINT)
            checkNewlyUnlockedAchievement(state.save, finalSave)
        }
    }

    fun useHintShowPath() {
        val state = _uiState.value
        val level = state.activeLevel ?: return
        val prog = state.activeLevelProgress
        val cost = GameCatalogs.economy.hintShowPathCost

        val unfound = level.targetWords.firstOrNull { it.key !in prog.foundTargetKeys } ?: run {
            showBanner("همه کلمات این مرحله پیدا شده‌اند!", FeedbackKind.HINT)
            return
        }
        val path = PersianNormalizer.findLetterPath(unfound.key, state.wheelOrder) ?: run {
            showBanner("مسیر یافت نشد؛ دکمه جابه‌جایی حروف را امتحان کنید.", FeedbackKind.ERROR)
            return
        }

        val spend = GameRules.spendCoins(state.save, cost)
        if (spend is EconomyResult.Failure) {
            sound.playWordWrong()
            showBanner(spend.reason, FeedbackKind.ERROR)
            return
        }

        sound.playCoin()
        val afterSpend = (spend as EconomyResult.Success).newState
        val updatedProg = prog.copy(hintsUsedInRun = prog.hintsUsedInRun + 1)
        val newSave = afterSpend.copy(
            levelProgress = afterSpend.levelProgress + (level.id to updatedProg),
            stats = afterSpend.stats.copy(totalHintsUsed = afterSpend.stats.totalHintsUsed + 1),
        )
        persistSave(newSave)
        _uiState.update {
            it.copy(save = newSave, guidedPathIndices = path)
        }
        showBanner("مسیر اتصال حروف روی چرخ مشخص شد!", FeedbackKind.HINT)
    }

    // --- Daily Rewards ---

    fun claimDailyReward() {
        val today = currentUtcEpochDay()
        val nowMs = System.currentTimeMillis()
        when (val res = GameRules.claimDailyReward(_uiState.value.save, today, nowMs)) {
            is EconomyResult.Success -> {
                sound.playCoin()
                haptics.success(_uiState.value.save.settings.vibrationEnabled)
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState, todayEpochDay = today, nowEpochMs = nowMs) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> {
                sound.playWordWrong()
                showBanner(res.reason, FeedbackKind.ERROR)
            }
        }
    }

    // --- Missions, Achievements, Chests ---

    fun claimMission(def: MissionDef) {
        when (val res = GameRules.claimMission(_uiState.value.save, def)) {
            is EconomyResult.Success -> {
                sound.playCoin()
                haptics.success(_uiState.value.save.settings.vibrationEnabled)
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> showBanner(res.reason, FeedbackKind.ERROR)
        }
    }

    fun claimAchievement(def: AchievementDef) {
        when (val res = GameRules.claimAchievement(_uiState.value.save, def)) {
            is EconomyResult.Success -> {
                sound.playAchievement()
                haptics.success(_uiState.value.save.settings.vibrationEnabled)
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> showBanner(res.reason, FeedbackKind.ERROR)
        }
    }

    fun claimChest(chest: TreasureChestDef) {
        when (val res = GameRules.claimChest(_uiState.value.save, chest)) {
            is EconomyResult.Success -> {
                sound.playChestOpen()
                haptics.success(_uiState.value.save.settings.vibrationEnabled)
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState, pendingChestPopup = chest) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> showBanner(res.reason, FeedbackKind.ERROR)
        }
    }

    fun dismissChestPopup() {
        _uiState.update { it.copy(pendingChestPopup = null) }
    }

    // --- Shop ---

    fun buyOrEquipItem(item: ShopItem) {
        val currentSave = _uiState.value.save
        val res = if (item.id in currentSave.ownedItemIds) {
            GameRules.equipShopItem(currentSave, item)
        } else {
            GameRules.buyShopItem(currentSave, item)
        }
        when (res) {
            is EconomyResult.Success -> {
                if (res.coinsDelta < 0) sound.playCoin() else sound.playButtonClick()
                persistSave(res.newState)
                _uiState.update { it.copy(save = res.newState) }
                showBanner(res.message, FeedbackKind.SUCCESS)
            }
            is EconomyResult.Failure -> {
                sound.playWordWrong()
                showBanner(res.reason, FeedbackKind.ERROR)
            }
        }
    }

    // --- Profile & Settings ---

    fun updatePlayerName(name: String) {
        val clean = name.trim().take(20).ifBlank { "مسافر واژه‌ها" }
        val updated = _uiState.value.save.copy(playerName = clean)
        persistSave(updated)
        _uiState.update { it.copy(save = updated) }
        showBanner("نام بازیکن ذخیره شد.", FeedbackKind.SUCCESS)
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val current = _uiState.value.save
        val nextSettings = transform(current.settings)
        val updated = current.copy(settings = nextSettings)
        sound.updateSettings(nextSettings.soundEnabled, nextSettings.musicEnabled)
        persistSave(updated)
        _uiState.update { it.copy(save = updated) }
    }

    fun toggleMusicQuick() {
        val currentlyOn = _uiState.value.save.settings.musicEnabled
        updateSettings { it.copy(musicEnabled = !currentlyOn) }
        if (!currentlyOn) {
            sound.startMusicIfNeeded()
            showBanner("نوای پس‌زمینه روشن شد.", FeedbackKind.HINT)
        } else {
            showBanner("نوای پس‌زمینه خاموش شد.", FeedbackKind.HINT)
        }
    }

    fun playScrollOpenSound() {
        sound.playScrollOpen()
        haptics.tick(_uiState.value.save.settings.vibrationEnabled)
    }

    fun resetAllProgress() {
        viewModelScope.launch {
            saveMutex.withLock {
                withContext(Dispatchers.IO) {
                    storage.clearState()
                }
            }
            val fresh = GameSaveState()
            val firstLevel = _uiState.value.levels.firstOrNull()
            sound.updateSettings(fresh.settings.soundEnabled, fresh.settings.musicEnabled)
            _uiState.update {
                it.copy(
                    save = fresh,
                    activeLevelId = 1,
                    wheelOrder = firstLevel?.letters ?: emptyList(),
                    guidedPathIndices = emptyList(),
                    comboCount = 0,
                    lastWordTimestampMs = 0L,
                    lastCoinPopupText = null,
                    levelCompleteSummary = null,
                )
            }
            showBanner("اطلاعات بازی با موفقیت پاک شد.", FeedbackKind.HINT)
        }
    }

    fun onAppPause() {
        sound.stopMusic()
    }

    fun onAppResume() {
        val todayG = IranianCalendar.todayGregorian()
        val autoEvent = IranianEventsCatalog.resolveAutoEvent(todayG.first, todayG.second, todayG.third)
        sound.updateMusicTheme(autoEvent?.event?.musicTheme ?: HolidayMusicTheme.CLASSIC)
        if (_uiState.value.save.settings.musicEnabled) {
            sound.startMusicIfNeeded()
        }
        val nowMs = System.currentTimeMillis()
        val current = _uiState.value.save
        val updated = GameRules.observeClock(current, nowMs)
        if (updated !== current) persistSave(updated)
        _uiState.update {
            it.copy(
                save = updated,
                todayEpochDay = currentUtcEpochDay(),
                todayGregorian = todayG,
                nowEpochMs = nowMs,
            )
        }
    }

    private fun checkNewlyUnlockedAchievement(before: GameSaveState, after: GameSaveState) {
        val newly = GameCatalogs.achievements.firstOrNull { def ->
            def.id !in after.claimedAchievementIds &&
                GameCatalogs.getAchievementCurrentValue(def, before) < def.target &&
                GameCatalogs.getAchievementCurrentValue(def, after) >= def.target
        } ?: return

        sound.playSpecialWhistle()
        achieveToastJob?.cancel()
        _uiState.update { it.copy(unlockedAchievementToast = newly) }
        achieveToastJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { st ->
                if (st.unlockedAchievementToast?.id == newly.id) st.copy(unlockedAchievementToast = null) else st
            }
        }
    }

    private fun showBanner(text: String, kind: FeedbackKind) {
        val id = ++messageCounter
        bannerJob?.cancel()
        _uiState.update { it.copy(banner = BannerMessage(id, text, kind)) }
        bannerJob = viewModelScope.launch {
            delay(2300L)
            _uiState.update { state ->
                if (state.banner?.id == id) state.copy(banner = null) else state
            }
        }
    }

    private fun persistSave(state: GameSaveState) {
        viewModelScope.launch(Dispatchers.IO) {
            saveMutex.withLock {
                storage.saveState(state)
            }
        }
    }

    override fun onCleared() {
        sound.release()
        super.onCleared()
    }
}
