package com.vazhehchin.game.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.audio.GameAudioFeedback
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.data.PersianGlossary
import com.vazhehchin.game.data.PersianWisdomCatalog
import com.vazhehchin.game.data.PersianWisdomEntry
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.domain.WordEntry
import com.vazhehchin.game.ui.LevelCompleteSummary
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class WheelThemePalette(
    val outerRing: Color,
    val baseFill: Color,
    val nodeBg: Color,
    val nodeSelectedBg: Color,
    val lineColor: Color,
    val nodeBorder: Color,
    val letterText: Color,
)

private fun wheelPaletteFor(themeId: String): WheelThemePalette = when (themeId) {
    "wheel_emerald" -> WheelThemePalette(
        outerRing = SageBright,
        baseFill = Color(0xCC284236),
        nodeBg = Color(0xFFF3FBF5),
        nodeSelectedBg = SageBright,
        lineColor = SageBright,
        nodeBorder = SagePrimary,
        letterText = Color(0xFF1B3025),
    )
    "wheel_amber" -> WheelThemePalette(
        outerRing = AmberGlow,
        baseFill = Color(0xCC4A321E),
        nodeBg = Color(0xFFFFF6E3),
        nodeSelectedBg = AmberGlow,
        lineColor = AmberGlow,
        nodeBorder = GoldPrimary,
        letterText = Color(0xFF332010),
    )
    "wheel_turquoise" -> WheelThemePalette(
        outerRing = TurquoiseMist,
        baseFill = Color(0xCC223E42),
        nodeBg = Color(0xFFF0FCFB),
        nodeSelectedBg = TurquoiseMist,
        lineColor = TurquoiseMist,
        nodeBorder = GoldPrimary,
        letterText = Color(0xFF162F33),
    )
    "wheel_royal" -> WheelThemePalette(
        outerRing = GoldBright,
        baseFill = Color(0xCC43283B),
        nodeBg = Color(0xFFFFF4F8),
        nodeSelectedBg = GoldBright,
        lineColor = GoldBright,
        nodeBorder = GoldBright,
        letterText = Color(0xFF2E1828),
    )
    else -> WheelThemePalette(
        outerRing = GoldBright,
        baseFill = Color(0xCC3B2D20),
        nodeBg = Color(0xFFFFF5DF),
        nodeSelectedBg = GoldBright,
        lineColor = GoldBright,
        nodeBorder = GoldPrimary,
        letterText = Color(0xFF2A1D11),
    )
}

@Composable
fun GamePlayScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenMap: () -> Unit,
    onLetterStepFeedback: (Int) -> Unit,
    onSubmitWord: (String) -> Unit,
    onShuffle: () -> Unit,
    onHintLetter: () -> Unit,
    onHintWord: () -> Unit,
    onHintPath: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onClaimChestFromSummary: (Int) -> Unit,
    onDismissSummary: () -> Unit,
    onDismissTutorial: () -> Unit,
    onWheelTick: () -> Unit = {},
    onWheelStop: () -> Unit = {},
    onClaimWheelPrize: (Int) -> Unit = {},
    onRefreshWheelClock: () -> Unit = {},
    onPlayScrollSound: () -> Unit = {},
) {
    val level = uiState.activeLevel
    val prog = uiState.activeLevelProgress
    val economy = GameCatalogs.economy
    val reducedAnim = uiState.save.settings.reducedAnimations
    var showLuckyWheel by remember { mutableStateOf(false) }
    var wisdomEntry by remember { mutableStateOf<PersianWisdomEntry?>(null) }

    if (level == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CharcoalDeep),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = GoldBright)
        }
        return
    }

    val foundCount = prog.foundTargetKeys.size
    val totalCount = level.targetWords.size
    val remaining = (totalCount - foundCount).coerceAtLeast(0)
    val foundRatio = if (totalCount == 0) 0f else foundCount.toFloat() / totalCount
    val zone = remember(level.id) { GameCatalogs.zoneForLevel(level.id) }
    val fxColor = remember(uiState.save.equipped.wordEffectId) {
        when (uiState.save.equipped.wordEffectId) {
            "fx_emerald" -> SageBright
            "fx_sunburst" -> AmberGlow
            else -> GoldBright
        }
    }
    val wheelPalette = remember(uiState.save.equipped.wheelThemeId) {
        wheelPaletteFor(uiState.save.equipped.wheelThemeId)
    }

    // Local ultra-fast drag state (never recomposes root/header/word board!)
    var localSelected by remember(level.id, uiState.wheelOrder) { mutableStateOf<List<Int>>(emptyList()) }
    val previewWord by remember(localSelected, uiState.wheelOrder) {
        derivedStateOf {
            localSelected.mapNotNull { uiState.wheelOrder.getOrNull(it) }.joinToString("")
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(uiState.shakeNonce) {
        if (uiState.shakeNonce > 0L && !reducedAnim) {
            shakeOffset.snapTo(0f)
            val seq = listOf(14f, -14f, 9f, -9f, 4f, 0f)
            for (target in seq) {
                shakeOffset.animateTo(target, tween(40))
            }
        }
    }

    // Floating +coin / combo popup animation triggered on combo or bonus discovery
    val coinPopProgress = remember { Animatable(0f) }
    var visibleCoinPop by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.coinPopupNonce) {
        val text = uiState.lastCoinPopupText
        if (uiState.coinPopupNonce > 0L && text != null) {
            visibleCoinPop = text
            coinPopProgress.snapTo(0f)
            coinPopProgress.animateTo(1f, tween(if (reducedAnim) 950 else 1350, easing = FastOutSlowInEasing))
            visibleCoinPop = null
        }
    }

    // Floating +coin / combo popup animation triggered on combo or bonus discovery
    val coinPopProgress = remember { Animatable(0f) }
    var visibleCoinPop by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(uiState.coinPopupNonce) {
        val text = uiState.lastCoinPopupText
        if (uiState.coinPopupNonce > 0L && text != null) {
            visibleCoinPop = text
            coinPopProgress.snapTo(0f)
            coinPopProgress.animateTo(1f, tween(if (reducedAnim) 950 else 1350, easing = FastOutSlowInEasing))
            visibleCoinPop = null
        }
    }

    FantasyBackground(
        backgroundId = uiState.save.equipped.backgroundId,
        scrimAlpha = 0.34f,
        reducedAnim = reducedAnim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .testTag("game_back_button")
                            .clip(CircleShape)
                            .background(CharcoalCard.copy(alpha = 0.9f))
                            .border(1.dp, BronzeBorder, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = GoldBright,
                        )
                    }
                    IconButton(
                        onClick = onOpenMap,
                        modifier = Modifier
                            .testTag("game_map_button")
                            .clip(CircleShape)
                            .background(CharcoalCard.copy(alpha = 0.9f))
                            .border(1.dp, BronzeBorder, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = stringResource(R.string.nav_map),
                            tint = GoldBright,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (uiState.isDailyChallengeMode) {
                            "چالش روزانه • ${PersianNormalizer.toPersianDigits(level.id)}"
                        } else {
                            "مرحله ${PersianNormalizer.toPersianDigits(level.id)}"
                        },
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 21.sp),
                        color = LocalActiveEvent.current?.event?.palette?.accentBright ?: GoldBright,
                    )
                    Text(
                        text = if (uiState.isDailyChallengeMode) "پاداش ویژه: +۴۰ سکه" else "${zone.title} • ${level.difficulty}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmSand,
                    )
                }

                CoinPill(coins = uiState.save.coins, onClick = onOpenShop)
            }

            // Progress & Bonus Row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CharcoalCard.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${PersianNormalizer.toPersianDigits(foundCount)}/${PersianNormalizer.toPersianDigits(totalCount)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldBright,
                    )
                    LinearProgressIndicator(
                        progress = { foundRatio },
                        color = GoldBright,
                        trackColor = CharcoalCardHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                    )
                    Text(
                        text = "باقی‌مانده: ${PersianNormalizer.toPersianDigits(remaining)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = WarmIvory,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WalnutDark.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "کلمه مخفی",
                                tint = GoldBright,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = PersianNormalizer.toPersianDigits(prog.foundBonusKeys.size),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldBright,
                            )
                        }
                    }
                }
            }

            // Target Word Slots Board + Animated Non-Obstructive Side Spinning Wheel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (totalCount >= 7) 6.dp else if (totalCount >= 6) 8.dp else 10.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items(level.targetWords, key = { it.key }) { entry ->
                        val isFound = entry.key in prog.foundTargetKeys
                        val revealedSet = prog.revealedLetters[entry.key] ?: emptySet()
                        val justFound = isFound && uiState.lastWordFoundKey == entry.key
                        WordSlotRow(
                            entry = entry,
                            totalRows = totalCount,
                            isFound = isFound,
                            revealedIndices = revealedSet,
                            highlightColor = fxColor,
                            pulse = justFound && !reducedAnim,
                        )
                    }
                }

                // Golden light burst fired on every correct or bonus word!
                GoldenBurstEffect(
                    triggerNonce = uiState.wordFoundAnimNonce,
                    accentColor = fxColor,
                    reducedAnim = reducedAnim,
                )

                // Elegant animated decorative/bonus side wheel (zero obstruction to gameplay!)
                SideSpinWheelBadge(
                    isReady = uiState.canSpinWheel,
                    reducedAnim = reducedAnim,
                    onClick = {
                        onRefreshWheelClock()
                        showLuckyWheel = true
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp, bottom = 2.dp),
                )
            }

            // Live Connected Word Preview Ribbon + Combo Flame Badge + Rising +Coin Popup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .graphicsLayer { translationX = shakeOffset.value },
                contentAlignment = Alignment.Center,
            ) {
                if (previewWord.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GoldPrimary,
                        border = BorderStroke(1.5.dp, WarmIvory.copy(alpha = 0.78f)),
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            text = previewWord,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = CharcoalDeep,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    Text(
                        text = "انگشت خود را روی حروف بکشید",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSand.copy(alpha = 0.85f),
                    )
                }

                // Active Combo Multiplier badge on the side when player is on a streak
                if (uiState.comboCount >= 2 && previewWord.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WalnutDark.copy(alpha = 0.92f),
                        border = BorderStroke(1.2.dp, AmberGlow),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = AmberGlow,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "کومبو ×${PersianNormalizer.toPersianDigits(uiState.comboCount)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldBright,
                            )
                        }
                    }
                }

                // Rising golden +coin / combo streak popup
                visibleCoinPop?.let { popText ->
                    val p = coinPopProgress.value
                    val popAlpha = if (p < 0.18f) p / 0.18f else ((1f - p) / 0.82f).coerceIn(0f, 1f)
                    val popY = if (reducedAnim) -18f else -10f - p * 46f
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = CharcoalDeep.copy(alpha = 0.92f),
                        border = BorderStroke(1.2.dp, GoldBright),
                        modifier = Modifier.graphicsLayer {
                            translationY = popY * density
                            alpha = popAlpha
                        },
                    ) {
                        Text(
                            text = popText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // Interactive Level 1 Tutorial Banner (auto-hides once player discovers first word!)
            val showTutorial = level.id == 1 && !uiState.save.tutorialCompleted && prog.foundTargetKeys.isEmpty() && !uiState.isDailyChallengeMode
            val tutorialPath = remember(showTutorial, uiState.wheelOrder) {
                if (showTutorial) {
                    PersianNormalizer.findLetterPath("اب", uiState.wheelOrder) ?: emptyList()
                } else emptyList()
            }

            if (showTutorial) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WalnutWarm.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, GoldBright),
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 2.dp)
                        .testTag("tutorial_hint_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "انگشت را از «ا» تا «ب» بکشید تا «آب» ساخته شود!",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmIvory,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        TextButton(
                            onClick = onDismissTutorial,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("بستن", style = MaterialTheme.typography.labelSmall, color = GoldBright)
                        }
                    }
                }
            }

            // Circular Interactive Letter Wheel — Strictly LTR coordinates so touch, Canvas lines, and visuals NEVER mirror!
            LetterWheel(
                letters = uiState.wheelOrder,
                selectedIndices = localSelected,
                guidedPathIndices = if (uiState.guidedPathIndices.isNotEmpty()) uiState.guidedPathIndices else tutorialPath,
                showTutorialHand = showTutorial && tutorialPath.size >= 2 && localSelected.isEmpty(),
                palette = wheelPalette,
                reducedAnim = reducedAnim,
                onSelectionChanged = { next ->
                    if (next.size > localSelected.size) {
                        onLetterStepFeedback(next.size - 1)
                    }
                    localSelected = next
                },
                onRelease = { builtIndices ->
                    val builtWord = builtIndices.mapNotNull { uiState.wheelOrder.getOrNull(it) }.joinToString("")
                    localSelected = emptyList()
                    if (builtWord.isNotEmpty()) {
                        onSubmitWord(builtWord)
                    }
                },
                onCancelSelection = {
                    localSelected = emptyList()
                },
                onShuffle = {
                    localSelected = emptyList()
                    onShuffle()
                },
                modifier = Modifier
                    .size(268.dp)
                    .padding(vertical = 4.dp),
            )

            // Action & Hint Bar (Clear Costs Shown Before Spending!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HintChipButton(
                    icon = Icons.Filled.TextFields,
                    label = "یک حرف",
                    cost = economy.hintRevealLetterCost,
                    canAfford = uiState.save.coins >= economy.hintRevealLetterCost,
                    onClick = onHintLetter,
                    modifier = Modifier.weight(1f),
                    testTag = "hint_letter_button",
                )
                HintChipButton(
                    icon = Icons.Filled.Lightbulb,
                    label = "یک کلمه",
                    cost = economy.hintRevealWordCost,
                    canAfford = uiState.save.coins >= economy.hintRevealWordCost,
                    onClick = onHintWord,
                    modifier = Modifier.weight(1f),
                    testTag = "hint_word_button",
                )
                HintChipButton(
                    icon = Icons.Filled.Route,
                    label = "مسیر",
                    cost = economy.hintShowPathCost,
                    canAfford = uiState.save.coins >= economy.hintShowPathCost,
                    onClick = onHintPath,
                    modifier = Modifier.weight(1f),
                    testTag = "hint_path_button",
                )
            }
        }
    }

    // Lucky Side Wheel Dialog
    if (showLuckyWheel) {
        LuckyWheelDialog(
            isReady = uiState.canSpinWheel,
            remainingMinutes = uiState.wheelRemainingMinutes,
            reducedAnim = reducedAnim,
            onTickSound = onWheelTick,
            onStopSound = onWheelStop,
            onClaimPrize = onClaimWheelPrize,
            onDismiss = { showLuckyWheel = false },
        )
    }

    // Level Complete Dialog with Persian Glossary Word Note + Wisdom Lantern + Confetti Celebration
    uiState.levelCompleteSummary?.let { summary ->
        val sampleGlossaryEntry = remember(summary.levelId) {
            level.targetWords.firstNotNullOfOrNull { tw ->
                PersianGlossary.meaningFor(tw.key)?.let { meaning -> tw.display to meaning }
            }
        }
        LevelCompleteDialog(
            summary = summary,
            wordNote = sampleGlossaryEntry,
            reducedAnim = reducedAnim,
            onOpenWisdom = {
                onPlayScrollSound()
                wisdomEntry = PersianWisdomCatalog.pickForWords(
                    words = level.targetWords.map { it.display },
                    seed = summary.levelId,
                )
            },
            onNextLevel = {
                val next = summary.unlockedNextLevel
                onDismissSummary()
                if (next != null) onNextLevel(next) else onOpenMap()
            },
            onOpenMap = {
                onDismissSummary()
                onOpenMap()
            },
            onClaimChest = { milestone ->
                onDismissSummary()
                onClaimChestFromSummary(milestone)
            },
        )
    }

    // Classical Persian Wisdom Scroll revealed from level completion
    wisdomEntry?.let { entry ->
        WisdomScrollDialog(
            initialEntry = entry,
            reducedAnim = reducedAnim,
            onDrawNew = onPlayScrollSound,
            onDismiss = { wisdomEntry = null },
        )
    }
}

@Composable
private fun WordSlotRow(
    entry: WordEntry,
    totalRows: Int,
    isFound: Boolean,
    revealedIndices: Set<Int>,
    highlightColor: Color,
    pulse: Boolean,
) {
    // Use proper Persian display characters (e.g., آب instead of اب) when lengths match!
    val chars = remember(entry.key, entry.display) {
        val disp = entry.display.trim()
        if (disp.length == entry.key.length) disp.toList() else entry.key.toList()
    }
    val tileSize = when {
        totalRows >= 7 || chars.size >= 8 -> 33.dp
        totalRows == 6 || chars.size >= 7 -> 37.dp
        else -> 42.dp
    }
    val slotFontSize = when {
        totalRows >= 7 || chars.size >= 8 -> 17.sp
        totalRows == 6 || chars.size >= 7 -> 19.sp
        else -> 21.sp
    }

    val scale by animateFloatAsState(
        targetValue = if (pulse) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "word_slot_pulse",
    )

    val foundBrush = remember(highlightColor) {
        Brush.verticalGradient(listOf(highlightColor.copy(alpha = 0.96f), GoldDeep))
    }
    val revealedBrush = remember {
        Brush.verticalGradient(listOf(WalnutWarm, CharcoalCardHigh))
    }
    val emptyBrush = remember {
        Brush.verticalGradient(listOf(Color(0xE65C4834), Color(0xE6433425)))
    }
    val tileShape = remember { RoundedCornerShape(10.dp) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(if (chars.size >= 7) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        // Inside RTL Theme, Row places index 0 on the right, index 1 to its left (natural Persian order!)
        chars.forEachIndexed { idx, ch ->
            val showChar = isFound || idx in revealedIndices
            Box(
                modifier = Modifier
                    .size(tileSize)
                    .clip(tileShape)
                    .background(
                        when {
                            isFound -> foundBrush
                            idx in revealedIndices -> revealedBrush
                            else -> emptyBrush
                        }
                    )
                    .border(
                        width = if (isFound) 1.5.dp else 1.1.dp,
                        color = when {
                            isFound -> WarmIvory.copy(alpha = 0.8f)
                            idx in revealedIndices -> GoldPrimary
                            else -> GoldPrimary.copy(alpha = 0.68f)
                        },
                        shape = tileShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (showChar) {
                    Text(
                        text = ch.toString(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = slotFontSize,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isFound) CharcoalDeep else GoldBright,
                    )
                }
            }
        }
    }
}

@Composable
private fun HintChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    cost: Int,
    canAfford: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Surface(
        onClick = {
            GameAudioFeedback.playSoftTap()
            onClick()
        },
        shape = RoundedCornerShape(14.dp),
        color = if (canAfford) CharcoalCard.copy(alpha = 0.94f) else CharcoalDeep.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (canAfford) GoldPrimary.copy(alpha = 0.82f) else LockedText.copy(alpha = 0.35f),
        ),
        modifier = modifier
            .heightIn(min = 54.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (canAfford) GoldBright else LockedText,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (canAfford) WarmIvory else LockedText,
                    maxLines = 1,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = null,
                    tint = if (canAfford) GoldPrimary else LockedText,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = PersianNormalizer.toPersianDigits(cost),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (canAfford) GoldBright else LockedText,
                )
            }
        }
    }
}

@Composable
private fun LetterWheel(
    letters: List<String>,
    selectedIndices: List<Int>,
    guidedPathIndices: List<Int>,
    showTutorialHand: Boolean,
    palette: WheelThemePalette,
    reducedAnim: Boolean,
    onSelectionChanged: (List<Int>) -> Unit,
    onRelease: (List<Int>) -> Unit,
    onCancelSelection: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnChanged by rememberUpdatedState(onSelectionChanged)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnCancel by rememberUpdatedState(onCancelSelection)

    // Stored as State object and read ONLY inside Canvas draw lambda to avoid recomposing nodes on drag!
    val dragFingerState = remember { mutableStateOf<Offset?>(null) }
    // Fixed-cap trail ring buffer updated during drag & drawn strictly inside Canvas (zero node recomposition!)
    val trailBuffer = remember { ArrayList<Offset>(14) }
    val trailTickState = remember { mutableIntStateOf(0) }
    // Fixed-cap trail ring buffer updated during drag & drawn strictly inside Canvas (zero node recomposition!)
    val trailBuffer = remember { ArrayList<Offset>(14) }
    val trailTickState = remember { mutableIntStateOf(0) }

    val guideAlphaState = if (guidedPathIndices.isNotEmpty() && !reducedAnim) {
        val inf = rememberInfiniteTransition(label = "guide_pulse")
        inf.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "guide_alpha",
        )
    } else {
        rememberUpdatedState(0.88f)
    }

    val density = LocalDensity.current

    // CRITICAL FIX: Force LTR layout direction inside the circular wheel so
    // Modifier.absoluteOffset, Canvas draw coordinates, and pointerInput touch coordinates
    // are 100% mathematically identical on RTL Persian devices!
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val sizePx = with(density) { minOf(maxWidth, maxHeight).toPx() }
            val center = remember(sizePx) { Offset(sizePx / 2f, sizePx / 2f) }
            val ringRadius = remember(sizePx, letters.size) {
                if (letters.size >= 8) sizePx * 0.372f else sizePx * 0.352f
            }
            val nodeRadiusPx = remember(sizePx, letters.size) {
                val base = when {
                    letters.size >= 8 -> sizePx * 0.095f
                    letters.size == 7 -> sizePx * 0.102f
                    letters.size >= 6 -> sizePx * 0.11f
                    else -> sizePx * 0.122f
                }
                base.coerceIn(34f, 92f)
            }
            val nodeSizeDp = remember(nodeRadiusPx, density) { with(density) { (nodeRadiusPx * 2f).toDp() } }

            val positions = remember(letters.size, sizePx, ringRadius) {
                if (letters.isEmpty()) emptyList()
                else List(letters.size) { i ->
                    val angle = -PI / 2.0 + (2.0 * PI * i / letters.size)
                    Offset(
                        x = center.x + (cos(angle) * ringRadius).toFloat(),
                        y = center.y + (sin(angle) * ringRadius).toFloat(),
                    )
                }
            }
            val currentPositions by rememberUpdatedState(positions)
            val currentSelected by rememberUpdatedState(selectedIndices)

            // Wheel Surface + Multi-touch-safe Drag Gesture Handler
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(palette.baseFill)
                    .border(2.5.dp, palette.outerRing.copy(alpha = 0.82f), CircleShape)
                    .testTag("letter_wheel")
                    .pointerInput(letters.size, sizePx) {
                        fun hitNode(pos: Offset): Int {
                            val pts = currentPositions
                            val hitR = nodeRadiusPx * 1.24f
                            var best = -1
                            var bestDist = Float.MAX_VALUE
                            for (i in pts.indices) {
                                val d = (pos - pts[i]).getDistance()
                                if (d <= hitR && d < bestDist) {
                                    best = i
                                    bestDist = d
                                }
                            }
                            return best
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val activeId: PointerId = down.id
                            val startIdx = hitNode(down.position)
                            if (startIdx == -1) {
                                return@awaitEachGesture
                            }
                            down.consume()
                            val path = mutableListOf(startIdx)
                            trailBuffer.clear()
                            trailBuffer.add(down.position)
                            trailTickState.intValue++
                            dragFingerState.value = down.position
                            currentOnChanged(path.toList())

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == activeId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        trailBuffer.clear()
                                        trailTickState.intValue++
                                        dragFingerState.value = null
                                        currentOnRelease(path.toList())
                                        break
                                    }
                                    change.consume()
                                    if (!reducedAnim) {
                                        val last = trailBuffer.lastOrNull()
                                        if (last == null || (change.position - last).getDistance() >= 8f) {
                                            if (trailBuffer.size >= 12) trailBuffer.removeAt(0)
                                            trailBuffer.add(change.position)
                                            trailTickState.intValue++
                                        }
                                    }
                                    dragFingerState.value = change.position
                                    val idx = hitNode(change.position)
                                    if (idx != -1) {
                                        if (path.size >= 2 && path[path.size - 2] == idx) {
                                            // Drag back to previous letter cancels last selection
                                            path.removeAt(path.lastIndex)
                                            currentOnChanged(path.toList())
                                        } else if (idx !in path) {
                                            path.add(idx)
                                            currentOnChanged(path.toList())
                                        }
                                    }
                                }
                            } catch (_: Throwable) {
                                trailBuffer.clear()
                                trailTickState.intValue++
                                dragFingerState.value = null
                                currentOnCancel()
                            }
                        }
                    },
            ) {
                // Pre-allocated strokes/effects for zero GC inside draw loop
                val ringStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }
                val guideDash = remember { PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f) }

                // Isolated Draw-Only Canvas — dragging NEVER recomposes the node composables!
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = palette.outerRing.copy(alpha = 0.22f),
                        radius = ringRadius,
                        center = center,
                        style = ringStroke,
                    )

                    if (guidedPathIndices.size >= 2) {
                        val aVal = guideAlphaState.value
                        val strokePx = 7.dp.toPx()
                        for (i in 0 until guidedPathIndices.lastIndex) {
                            val a = positions.getOrNull(guidedPathIndices[i]) ?: continue
                            val b = positions.getOrNull(guidedPathIndices[i + 1]) ?: continue
                            drawLine(
                                color = AmberGlow.copy(alpha = aVal),
                                start = a,
                                end = b,
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round,
                                pathEffect = guideDash,
                            )
                        }
                    }

                    val sel = currentSelected
                    if (sel.isNotEmpty()) {
                        val lineW = 9.dp.toPx()
                        for (i in 0 until sel.lastIndex) {
                            val a = positions.getOrNull(sel[i]) ?: continue
                            val b = positions.getOrNull(sel[i + 1]) ?: continue
                            drawLine(
                                color = palette.lineColor,
                                start = a,
                                end = b,
                                strokeWidth = lineW,
                                cap = StrokeCap.Round,
                            )
                        }
                        val lastPos = positions.getOrNull(sel.last())
                        val finger = dragFingerState.value
                        if (lastPos != null && finger != null) {
                            drawLine(
                                color = palette.lineColor.copy(alpha = 0.72f),
                                start = lastPos,
                                end = finger,
                                strokeWidth = 7.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Glowing golden sparkle trail following the player's finger
                    @Suppress("UNUSED_EXPRESSION")
                    trailTickState.intValue
                    if (!reducedAnim && trailBuffer.isNotEmpty()) {
                        val count = trailBuffer.size
                        for (i in 0 until count) {
                            val t = (i + 1).toFloat() / count
                            val pt = trailBuffer[i]
                            drawCircle(
                                color = palette.lineColor.copy(alpha = t * 0.32f),
                                radius = (3.5f + t * 8.5f).dp.toPx(),
                                center = pt,
                            )
                            drawCircle(
                                color = WarmIvory.copy(alpha = t * 0.65f),
                                radius = (1.5f + t * 2.8f).dp.toPx(),
                                center = pt,
                            )
                            // Tiny 4-point star sparkle on the freshest trail points
                            if (i >= count - 3) {
                                val arm = (3.5f + t * 3.5f).dp.toPx()
                                val sw = 1.4.dp.toPx()
                                drawLine(
                                    color = WarmIvory.copy(alpha = t * 0.72f),
                                    start = Offset(pt.x - arm, pt.y),
                                    end = Offset(pt.x + arm, pt.y),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    color = WarmIvory.copy(alpha = t * 0.72f),
                                    start = Offset(pt.x, pt.y - arm),
                                    end = Offset(pt.x, pt.y + arm),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }

                // Letter Nodes placed with absoluteOffset (100% aligned with Canvas & pointerInput!)
                letters.forEachIndexed { idx, letter ->
                    val pos = positions.getOrNull(idx) ?: return@forEachIndexed
                    val isSelected = idx in selectedIndices
                    val guideOrder = guidedPathIndices.indexOf(idx)
                    val isGuided = guideOrder >= 0

                    val offsetXDp = remember(pos.x, nodeRadiusPx, density) {
                        with(density) { (pos.x - nodeRadiusPx).toDp() }
                    }
                    val offsetYDp = remember(pos.y, nodeRadiusPx, density) {
                        with(density) { (pos.y - nodeRadiusPx).toDp() }
                    }

                    val nodeScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedAnim) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 560f),
                        label = "node_sel_scale",
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .absoluteOffset(x = offsetXDp, y = offsetYDp)
                            .size(nodeSizeDp)
                            .graphicsLayer {
                                scaleX = nodeScale
                                scaleY = nodeScale
                            }
                            .clip(CircleShape)
                            .background(if (isSelected) palette.nodeSelectedBg else palette.nodeBg)
                            .border(
                                width = if (isSelected || isGuided) 2.5.dp else 1.6.dp,
                                color = when {
                                    isSelected -> WarmIvory
                                    isGuided -> AmberGlow
                                    else -> palette.nodeBorder
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = letter,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = when {
                                    letters.size >= 8 -> 19.sp
                                    letters.size >= 6 -> 21.sp
                                    else -> 25.sp
                                },
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (isSelected) CharcoalDeep else palette.letterText,
                            textAlign = TextAlign.Center,
                        )
                        if (isGuided && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .absoluteOffset(x = (-2).dp, y = 2.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(AmberGlow),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = PersianNormalizer.toPersianDigits(guideOrder + 1),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = CharcoalDeep,
                                )
                            }
                        }
                    }
                }

                    if (showTutorialHand && !reducedAnim && guidedPathIndices.size >= 2) {
                        val handInf = rememberInfiniteTransition(label = "tutorial_hand")
                        val t by handInf.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Restart),
                            label = "hand_progress",
                        )
                        val startPos = positions.getOrNull(guidedPathIndices.first())
                        val endPos = positions.getOrNull(guidedPathIndices.last())
                        if (startPos != null && endPos != null) {
                            val hx = startPos.x + (endPos.x - startPos.x) * t
                            val hy = startPos.y + (endPos.y - startPos.y) * t
                            val hxDp = with(density) { hx.toDp() } - 16.dp
                            val hyDp = with(density) { hy.toDp() } - 10.dp
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = WarmIvory,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .absoluteOffset(x = hxDp, y = hyDp)
                                    .size(34.dp),
                            )
                        }
                    }

                // Center Shuffle Button
                Surface(
                    onClick = {
                        GameAudioFeedback.playSoftTap()
                        onShuffle()
                    },
                    shape = CircleShape,
                    color = WalnutWarm.copy(alpha = 0.96f),
                    border = BorderStroke(1.6.dp, GoldPrimary.copy(alpha = 0.92f)),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(50.dp)
                        .testTag("shuffle_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.cd_shuffle),
                            tint = GoldBright,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelCompleteDialog(
    summary: LevelCompleteSummary,
    wordNote: Pair<String, String>?,
    reducedAnim: Boolean,
    onOpenWisdom: () -> Unit,
    onNextLevel: () -> Unit,
    onOpenMap: () -> Unit,
    onClaimChest: (Int) -> Unit,
) {
    val popScale = remember { Animatable(if (reducedAnim) 1f else 0.80f) }
    LaunchedEffect(summary.levelId) {
        if (!reducedAnim) {
            popScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 320f))
        }
    }
    Dialog(onDismissRequest = onOpenMap) {
        Box(modifier = Modifier.fillMaxWidth()) {
            CelebrationConfettiEffect(
                active = true,
                reducedAnim = reducedAnim,
                modifier = Modifier.matchParentSize(),
            )
            LuxuryCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = popScale.value
                        scaleY = popScale.value
                    },
                borderColor = GoldBright,
                backgroundColor = CharcoalSurface.copy(alpha = 0.98f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                Text(
                    text = "آفرین! مرحله ${PersianNormalizer.toPersianDigits(summary.levelId)} تکمیل شد",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 23.sp),
                    color = GoldBright,
                    textAlign = TextAlign.Center,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (s in 1..3) {
                        Icon(
                            imageVector = if (s <= summary.stars) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = null,
                            tint = if (s <= summary.stars) GoldBright else LockedText,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = WalnutDark,
                    border = BorderStroke(1.dp, GoldPrimary),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.MonetizationOn,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = if (summary.coinsEarned > 0) {
                                "+${PersianNormalizer.toPersianDigits(summary.coinsEarned)} سکه پاداش"
                            } else {
                                "مرحله قبلاً پاداش گرفته است"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = WarmIvory,
                        )
                    }
                }

                summary.unlockedNewZone?.let { newZone ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SageDark,
                        border = BorderStroke(1.dp, SageBright),
                    ) {
                        Text(
                            text = "منطقه جدید آزاد شد: ${newZone.title}!",
                            style = MaterialTheme.typography.titleSmall,
                            color = SageBright,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                // Persian Glossary Cultural Word Note
                wordNote?.let { (word, meaning) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CharcoalCard,
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "واژه‌نامه مرحله • «$word»",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldBright,
                            )
                            Text(
                                text = meaning,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmSand,
                            )
                        }
                    }
                }

                summary.newlyClaimableChest?.let { chest ->
                    WalnutButton3D(
                        text = "باز کردن ${chest.title}",
                        onClick = { onClaimChest(chest.levelMilestone) },
                        icon = Icons.Filled.Inventory2,
                        highlightBorder = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedButton(
                    onClick = {
                        GameAudioFeedback.playSoftTap()
                        onOpenWisdom()
                    },
                    border = BorderStroke(1.2.dp, TurquoiseMist.copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("level_complete_wisdom_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = TurquoiseMist,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "باز کردن فانوس حکمت و شعر",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = TurquoiseMist,
                    )
                }

                GoldButton3D(
                    text = if (summary.unlockedNextLevel != null) {
                        "مرحله بعد (${PersianNormalizer.toPersianDigits(summary.unlockedNextLevel)})"
                    } else {
                        "بازگشت به نقشه"
                    },
                    onClick = onNextLevel,
                    icon = Icons.Filled.PlayArrow,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "next_level_button",
                )

                TextButton(
                    onClick = {
                        GameAudioFeedback.playSoftTap()
                        onOpenMap()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "مشاهده نقشه مراحل",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmSand,
                    )
                }
            }
            }
        }
    }
}
