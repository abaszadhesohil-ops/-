package com.vazhehchin.game.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.theme.CharcoalDeep
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.GoldBright
import com.example.ui.theme.WarmIvory
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.GameViewModel
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.AchievementUnlockBanner
import com.vazhehchin.game.ui.components.AnimatedTreasureChestArt
import com.vazhehchin.game.ui.components.CelebrationConfettiEffect
import com.vazhehchin.game.ui.components.FeedbackBannerOverlay
import com.vazhehchin.game.ui.components.GoldButton3D
import com.vazhehchin.game.ui.components.LuxuryCard
import com.vazhehchin.game.ui.components.WisdomScrollDialog
import com.vazhehchin.game.ui.screens.*
import com.vazhehchin.game.update.UpdateCheckResult
import com.vazhehchin.game.update.UpdateDownloadState

object VazhehRoutes {
    const val HOME = "home"
    const val PLAY = "play"
    const val MAP = "map"
    const val DAILY = "daily"
    const val MISSIONS = "missions"
    const val ACHIEVEMENTS = "achievements"
    const val SHOP = "shop"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val EVENTS = "events"
}

@Composable
fun VazhehChinApp(
    viewModel: GameViewModel,
    uiState: MainUiState,
) {
    AnimatedContent(
        targetState = uiState.isLoading,
        transitionSpec = {
            fadeIn(tween(360)) togetherWith fadeOut(tween(280))
        },
        label = "loading_to_home",
    ) { loading ->
        if (loading) {
            LoadingScreen(
                progress = uiState.loadingProgress,
                statusMessage = uiState.loadingMessage,
                activeEvent = uiState.activeEvent,
            )
        } else {
            VazhehChinMainContent(viewModel = viewModel, uiState = uiState)
        }
    }
}

@Composable
private fun VazhehChinMainContent(
    viewModel: GameViewModel,
    uiState: MainUiState,
) {
    val navController = rememberNavController()
    val reducedAnim = uiState.save.settings.reducedAnimations
    var showWisdomScroll by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = VazhehRoutes.HOME,
            enterTransition = { if (reducedAnim) EnterTransition.None else fadeIn(tween(220)) },
            exitTransition = { if (reducedAnim) ExitTransition.None else fadeOut(tween(180)) },
            popEnterTransition = { if (reducedAnim) EnterTransition.None else fadeIn(tween(220)) },
            popExitTransition = { if (reducedAnim) ExitTransition.None else fadeOut(tween(180)) },
        ) {
            composable(VazhehRoutes.HOME) {
                HomeScreen(
                    uiState = uiState,
                    onStartGame = {
                        viewModel.startLevel(uiState.save.lastPlayedLevel.coerceIn(1, 150))
                        navController.navigate(VazhehRoutes.PLAY)
                    },
                    onOpenSettings = { navController.navigate(VazhehRoutes.SETTINGS) },
                    onOpenMap = { navController.navigate(VazhehRoutes.MAP) },
                    onOpenDaily = { navController.navigate(VazhehRoutes.DAILY) },
                    onOpenMissions = { navController.navigate(VazhehRoutes.MISSIONS) },
                    onOpenAchievements = { navController.navigate(VazhehRoutes.ACHIEVEMENTS) },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onOpenProfile = { navController.navigate(VazhehRoutes.PROFILE) },
                    onToggleMusicQuick = viewModel::toggleMusicQuick,
                    onOpenWisdomScroll = {
                        viewModel.playScrollOpenSound()
                        showWisdomScroll = true
                    },
                    onOpenActiveHolidayGift = {
                        if (uiState.canClaimActiveEventGift) {
                            viewModel.claimActiveEventGift()
                        }
                    },
                )
            }

            composable(VazhehRoutes.EVENTS) {
                EventsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onClaimEventGift = viewModel::claimActiveEventGift,
                    onStartDailyChallenge = {
                        viewModel.startDailyChallenge()
                        navController.navigate(VazhehRoutes.PLAY)
                    },
                )
            }

            composable(VazhehRoutes.PLAY) {
                GamePlayScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onOpenMap = {
                        navController.navigate(VazhehRoutes.MAP) {
                            popUpTo(VazhehRoutes.HOME)
                        }
                    },
                    onLetterStepFeedback = viewModel::onLetterStepFeedback,
                    onSubmitWord = viewModel::submitWord,
                    onShuffle = viewModel::shuffleWheel,
                    onHintLetter = viewModel::useHintRevealLetter,
                    onHintWord = viewModel::useHintRevealWord,
                    onHintPath = viewModel::useHintShowPath,
                    onNextLevel = { nextId -> viewModel.startLevel(nextId) },
                    onClaimChestFromSummary = { milestone ->
                        GameCatalogs.chests.firstOrNull { it.levelMilestone == milestone }?.let {
                            viewModel.claimChest(it)
                        }
                        navController.navigate(VazhehRoutes.MAP) {
                            popUpTo(VazhehRoutes.HOME)
                        }
                    },
                    onDismissSummary = viewModel::dismissLevelComplete,
                    onDismissTutorial = viewModel::completeTutorial,
                    onWheelTick = viewModel::onWheelTick,
                    onWheelStop = viewModel::onWheelStop,
                    onClaimWheelPrize = viewModel::claimWheelPrize,
                    onClaimWheelSector = viewModel::claimWheelPrizeByIndex,
                    onRefreshWheelClock = viewModel::refreshWheelClock,
                    onPlayScrollSound = viewModel::playScrollOpenSound,
                )
            }

            composable(VazhehRoutes.MAP) {
                AdventureMapScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onSelectLevel = { levelId ->
                        viewModel.startLevel(levelId)
                        navController.navigate(VazhehRoutes.PLAY)
                    },
                    onClaimChest = viewModel::claimChest,
                    onOpenDaily = { navController.navigate(VazhehRoutes.DAILY) },
                    onOpenMissions = { navController.navigate(VazhehRoutes.MISSIONS) },
                    onOpenAchievements = { navController.navigate(VazhehRoutes.ACHIEVEMENTS) },
                    onOpenProfile = { navController.navigate(VazhehRoutes.PROFILE) },
                    onOpenEvents = { navController.navigate(VazhehRoutes.EVENTS) },
                )
            }

            composable(VazhehRoutes.DAILY) {
                DailyRewardsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onClaimDaily = viewModel::claimDailyReward,
                )
            }

            composable(VazhehRoutes.MISSIONS) {
                MissionsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onClaimMission = viewModel::claimMission,
                )
            }

            composable(VazhehRoutes.ACHIEVEMENTS) {
                AchievementsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onClaimAchievement = viewModel::claimAchievement,
                )
            }

            composable(VazhehRoutes.SHOP) {
                ShopScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onBuyOrEquip = viewModel::buyOrEquipItem,
                )
            }

            composable(VazhehRoutes.PROFILE) {
                ProfileScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onUpdateName = viewModel::updatePlayerName,
                )
            }

            composable(VazhehRoutes.SETTINGS) {
                SettingsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenShop = { navController.navigate(VazhehRoutes.SHOP) },
                    onToggleMusic = { on -> viewModel.updateSettings { it.copy(musicEnabled = on) } },
                    onToggleSound = { on -> viewModel.updateSettings { it.copy(soundEnabled = on) } },
                    onToggleVibration = { on -> viewModel.updateSettings { it.copy(vibrationEnabled = on) } },
                    onChangeTextScale = { scale -> viewModel.updateSettings { it.copy(textScale = scale) } },
                    onToggleReducedAnimations = { on -> viewModel.updateSettings { it.copy(reducedAnimations = on) } },
                    onResetProgress = viewModel::resetAllProgress,
                    onExportBackupCode = viewModel::exportBackupCode,
                    onImportBackupCode = viewModel::importBackupCode,
                    onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                    onOpenMap = { navController.navigate(VazhehRoutes.MAP) },
                    onOpenDaily = { navController.navigate(VazhehRoutes.DAILY) },
                    onOpenMissions = { navController.navigate(VazhehRoutes.MISSIONS) },
                    onOpenAchievements = { navController.navigate(VazhehRoutes.ACHIEVEMENTS) },
                    onOpenProfile = { navController.navigate(VazhehRoutes.PROFILE) },
                )
            }
        }

        // Global Feedback Toast Banner
        FeedbackBannerOverlay(
            banner = uiState.banner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        )

        // Animated Achievement Unlock Banner (floats above everything with special whistle SFX!)
        AchievementUnlockBanner(
            title = uiState.unlockedAchievementToast?.title,
            rewardCoins = uiState.unlockedAchievementToast?.rewardCoins ?: 0,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
        )

        // Chest Opened Reward Modal with Animated Sunbeam Rays & Confetti
        uiState.pendingChestPopup?.let { chest ->
            Dialog(onDismissRequest = viewModel::dismissChestPopup) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    CelebrationConfettiEffect(
                        active = true,
                        reducedAnim = reducedAnim,
                        modifier = Modifier.matchParentSize(),
                    )
                    LuxuryCard(borderColor = GoldBright, backgroundColor = CharcoalSurface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AnimatedTreasureChestArt(size = 126.dp, reducedAnim = reducedAnim)
                            Text(
                                text = "${chest.title} باز شد!",
                                style = MaterialTheme.typography.headlineLarge,
                                color = GoldBright,
                            )
                            Text(
                                text = chest.rewardDescription,
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmIvory,
                                textAlign = TextAlign.Center,
                            )
                            GoldButton3D(
                                text = "عالی!",
                                onClick = viewModel::dismissChestPopup,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // Safe In-App Update Dialog
        val updateAvailable = uiState.updateCheckResult as? UpdateCheckResult.UpdateAvailable
        if (uiState.showUpdateDialog && updateAvailable != null) {
            val manifest = updateAvailable.manifest
            val dlState = uiState.updateDownloadState
            Dialog(onDismissRequest = { if (!updateAvailable.isMandatory) viewModel.dismissUpdateDialog() }) {
                LuxuryCard(borderColor = GoldBright, backgroundColor = CharcoalSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (updateAvailable.isMandatory) {
                                "به‌روزرسانی ضروری نسخه ${manifest.versionName}"
                            } else {
                                "نسخه جدید ${manifest.versionName} منتشر شد!"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = GoldBright,
                        )
                        Text(
                            text = "پیشرفت مراحل، سکه‌ها و دستاوردهای شما پس از آپدیت به‌طور کامل حفظ می‌شوند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmIvory,
                        )
                        if (manifest.changelog.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                manifest.changelog.forEach { change ->
                                    Text(
                                        text = "• $change",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmIvory.copy(alpha = 0.92f),
                                    )
                                }
                            }
                        }
                        when (dlState) {
                            is UpdateDownloadState.Downloading -> {
                                LinearProgressIndicator(
                                    progress = { dlState.percent / 100f },
                                    color = GoldBright,
                                    trackColor = CharcoalDeep,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                )
                                Text(
                                    text = "در حال دریافت و کنترل امنیت فایل: ${PersianNormalizer.toPersianDigits(dlState.percent)}٪",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmIvory,
                                )
                            }
                            is UpdateDownloadState.ReadyToInstall -> {
                                GoldButton3D(
                                    text = "نصب نسخه تأییدشده",
                                    onClick = { viewModel.installVerifiedApk(dlState.apkFile) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            is UpdateDownloadState.Failed -> {
                                Text(
                                    text = dlState.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonSoft,
                                )
                                GoldButton3D(
                                    text = "باز کردن صفحه رسمی دانلود",
                                    onClick = { viewModel.openOfficialUpdateUrl(manifest) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            UpdateDownloadState.Idle -> {
                                GoldButton3D(
                                    text = "دریافت و بررسی APK جدید",
                                    onClick = { viewModel.startUpdateDownload(manifest) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextButton(
                                    onClick = { viewModel.openOfficialUpdateUrl(manifest) },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Text("باز کردن لینک رسمی در مرورگر", color = GoldBright)
                                }
                            }
                        }
                        if (!updateAvailable.isMandatory) {
                            TextButton(
                                onClick = viewModel::dismissUpdateDialog,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text("بعداً", color = WarmIvory.copy(alpha = 0.78f))
                            }
                        }
                    }
                }
            }
        }

        // Signature Surprise Feature: «فانوس حکمت و شعر» Classical Persian Wisdom Scroll
        if (showWisdomScroll) {
            WisdomScrollDialog(
                reducedAnim = reducedAnim,
                onDrawNew = viewModel::playScrollOpenSound,
                onDismiss = { showWisdomScroll = false },
            )
        }
    }
}
