package com.vazhehchin.game.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.audio.GameAudioFeedback
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.BannerMessage
import com.vazhehchin.game.ui.FeedbackKind
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@DrawableRes
fun backgroundDrawableForId(backgroundId: String): Int = when (backgroundId) {
    "bg_bridge" -> R.drawable.img_bg_bridge
    "bg_castle" -> R.drawable.img_bg_castle
    "bg_nowruz" -> R.drawable.img_bg_nowruz
    "bg_yalda" -> R.drawable.img_bg_yalda
    "bg_eid" -> R.drawable.img_bg_eid
    else -> R.drawable.img_bg_mountains
}

@Composable
fun FantasyBackground(
    backgroundId: String,
    scrimAlpha: Float = 0.28f,
    reducedAnim: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val activeEvent = LocalActiveEvent.current
    val effectiveBgId = activeEvent?.event?.backgroundId ?: backgroundId
    val resId = backgroundDrawableForId(effectiveBgId)
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    val tintBase = activeEvent?.event?.palette?.scrimTint ?: CharcoalDeep
    val sunWash = activeEvent?.event?.palette?.secondaryBright ?: GoldBright

    val scrimBrush = remember(scrimAlpha, tintBase, sunWash) {
        Brush.verticalGradient(
            0f to sunWash.copy(alpha = 0.14f),
            0.28f to tintBase.copy(alpha = (scrimAlpha * 0.55f).coerceAtMost(0.45f)),
            0.68f to tintBase.copy(alpha = (scrimAlpha * 0.90f).coerceAtMost(0.58f)),
            1f to tintBase.copy(alpha = (scrimAlpha + 0.18f).coerceAtMost(0.68f)),
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(tintBase)) {
        AsyncImage(
            model = resId,
            contentDescription = stringResource(R.string.cd_background),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // Bright sunlit atmospheric glaze tinted gently by active Iranian celebration
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )
        // Subtle GPU-accelerated holiday particle ambiance (auto-off when no holiday or reducedAnim)
        if (activeEvent != null) {
            HolidayAmbientOverlay(
                activeEvent = activeEvent,
                reducedAnim = reducedAnim,
            )
        } else if (!reducedAnim) {
            SoftFireflyOverlay()
        }
        content()
    }
}

@Composable
private fun SoftFireflyOverlay(modifier: Modifier = Modifier) {
    val seeds = remember {
        val rng = Random(5102)
        List(14) {
            Triple(rng.nextFloat(), rng.nextFloat(), 1.8f + rng.nextFloat() * 2.6f)
        }
    }
    val inf = rememberInfiniteTransition(label = "fireflies")
    val clock by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(15000, easing = LinearEasing), RepeatMode.Restart),
        label = "firefly_t",
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = clock * 2f * PI.toFloat()
        seeds.forEachIndexed { i, (xf, yf, sz) ->
            val px = (xf + sin(t * 0.9f + i * 1.4f) * 0.025f) * w
            val py = (((yf - clock * (0.14f + (i % 3) * 0.05f)) % 1f) + 1f) % 1f * h
            val glow = (0.22f + 0.65f * ((sin(t * 2.6f + i * 2.1f) + 1f) * 0.5f))
            val r = sz.dp.toPx()
            drawCircle(GoldBright.copy(alpha = glow * 0.22f), radius = r * 2.5f, center = Offset(px, py))
            drawCircle(WarmIvory.copy(alpha = glow * 0.72f), radius = r, center = Offset(px, py))
        }
    }
}

@Composable
fun GoldButton3D(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    icon: ImageVector? = null,
    testTag: String? = null,
) {
    val activeEvent = LocalActiveEvent.current?.event?.palette
    val btnBright = activeEvent?.accentBright ?: GoldBright
    val btnPrimary = activeEvent?.accentPrimary ?: GoldPrimary
    val btnDeep = activeEvent?.accentDeep ?: GoldDeep
    val btnEdge = if (activeEvent != null) activeEvent.accentDeep.copy(alpha = 0.72f) else GoldDarkEdge

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 700f),
        label = "gold_btn_press",
    )

    val shimmerProgress = if (enabled) {
        val inf = rememberInfiniteTransition(label = "btn_shimmer")
        inf.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmer_x",
        ).value
    } else -1f

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(height + 4.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clip(shape)
            .background(if (enabled) btnEdge else Color(0xFF28231E))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = WarmIvory.copy(alpha = 0.35f)),
                enabled = enabled,
                onClick = {
                    GameAudioFeedback.playTap()
                    onClick()
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(listOf(btnBright, btnPrimary, btnDeep))
                    } else {
                        Brush.verticalGradient(listOf(LockedStone, Color(0xFF24201C)))
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (enabled) WarmIvory.copy(alpha = 0.45f) else LockedText.copy(alpha = 0.3f),
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (enabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = shimmerProgress * size.width
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, WarmIvory.copy(alpha = 0.24f), Color.Transparent),
                            startX = x - size.width * 0.22f,
                            endX = x + size.width * 0.22f,
                        )
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 18.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (enabled) CharcoalDeep else LockedText,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) CharcoalDeep else LockedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun WalnutButton3D(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    badgeCount: Int = 0,
    highlightBorder: Boolean = false,
    height: Dp = 54.dp,
    testTag: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed) 2.dp else 0.dp,
        animationSpec = spring(stiffness = 700f),
        label = "walnut_btn_press",
    )
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .height(height + 3.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height + 3.dp)
                .clip(shape)
                .background(Color(0xFF2B1F14)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(listOf(WalnutWarm.copy(alpha = 0.92f), CharcoalCard.copy(alpha = 0.92f)))
                )
                .border(
                    width = if (highlightBorder) 1.5.dp else 1.dp,
                    color = if (highlightBorder) GoldBright else BronzeBorder.copy(alpha = 0.85f),
                    shape = shape,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(color = GoldBright.copy(alpha = 0.25f)),
                    onClick = {
                        GameAudioFeedback.playSoftTap()
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (highlightBorder) GoldBright else GoldPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = WarmIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = (-5).dp)
                    .sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                    .clip(CircleShape)
                    .background(SageBright)
                    .border(1.5.dp, CharcoalDeep, CircleShape)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = PersianNormalizer.toPersianDigits(badgeCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CharcoalDeep,
                )
            }
        }
    }
}

@Composable
fun LuxuryCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderColor: Color = BronzeBorder.copy(alpha = 0.78f),
    backgroundColor: Color = CharcoalCard.copy(alpha = 0.86f),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(content = content)
    }
}

@Composable
fun CoinPill(
    coins: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(50)
    Surface(
        modifier = modifier
            .heightIn(min = 38.dp)
            .let {
                if (onClick != null) {
                    it.minimumInteractiveComponentSize().clickable {
                        GameAudioFeedback.playSoftTap()
                        onClick()
                    }
                } else it
            },
        shape = shape,
        color = CharcoalDeep.copy(alpha = 0.85f),
        border = BorderStroke(1.2.dp, GoldPrimary.copy(alpha = 0.9f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.MonetizationOn,
                contentDescription = stringResource(R.string.cd_coins),
                tint = GoldBright,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = PersianNormalizer.toPersianDigits(coins),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = GoldBright,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun LuxuryTopBar(
    title: String,
    coins: Int,
    onBack: () -> Unit,
    onCoinClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = {
                GameAudioFeedback.playSoftTap()
                onBack()
            },
            modifier = Modifier
                .testTag("back_button")
                .clip(CircleShape)
                .background(CharcoalCard.copy(alpha = 0.88f))
                .border(1.dp, BronzeBorder.copy(alpha = 0.85f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = GoldBright,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
            color = GoldBright,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
            textAlign = TextAlign.Center,
        )
        CoinPill(coins = coins, onClick = onCoinClick)
    }
}

@Composable
fun FeedbackBannerOverlay(
    banner: BannerMessage?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        banner?.let { msg ->
            val (bg, border, icon, tint) = when (msg.kind) {
                FeedbackKind.SUCCESS -> Quad(SageDark.copy(alpha = 0.96f), SageBright, Icons.Filled.CheckCircle, SageBright)
                FeedbackKind.BONUS -> Quad(WalnutWarm.copy(alpha = 0.96f), GoldBright, Icons.Filled.AutoAwesome, GoldBright)
                FeedbackKind.ERROR -> Quad(CrimsonDark.copy(alpha = 0.96f), CrimsonSoft, Icons.Filled.ErrorOutline, CrimsonSoft)
                FeedbackKind.ALREADY -> Quad(CharcoalCardHigh.copy(alpha = 0.96f), WarmSand, Icons.Filled.Info, WarmSand)
                FeedbackKind.HINT -> Quad(WalnutDark.copy(alpha = 0.96f), AmberGlow, Icons.Filled.Lightbulb, AmberGlow)
                FeedbackKind.NONE -> Quad(CharcoalCard.copy(alpha = 0.95f), BronzeBorder, Icons.Filled.Info, WarmIvory)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bg,
                border = BorderStroke(1.2.dp, border),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 460.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = msg.text,
                        style = MaterialTheme.typography.titleSmall,
                        color = WarmIvory,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun avatarIconForId(avatarId: String): ImageVector = when (avatarId) {
    "avatar_owl" -> Icons.Filled.Visibility
    "avatar_lion" -> Icons.Filled.Shield
    "avatar_simorgh" -> Icons.Filled.LocalFireDepartment
    "avatar_crown" -> Icons.Filled.WorkspacePremium
    else -> Icons.Filled.Explore
}

@Composable
fun frameColorForId(frameId: String): Color = when (frameId) {
    "frame_gold" -> GoldBright
    "frame_sage" -> SageBright
    "frame_royal" -> AmberGlow
    else -> BronzeBorder
}

@Composable
fun badgeLabelForId(badgeId: String): String = when (badgeId) {
    "badge_sage" -> "فرزانه"
    "badge_lantern" -> "فانوس‌دار"
    "badge_legend" -> "افسانه"
    else -> "مسافر"
}

@Composable
fun AvatarBadgeView(
    avatarId: String,
    frameId: String,
    size: Dp = 76.dp,
    modifier: Modifier = Modifier,
) {
    val borderColor = frameColorForId(frameId)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(listOf(WalnutWarm, CharcoalDeep))
            )
            .border(
                width = if (frameId == "frame_royal") 4.dp else 3.dp,
                brush = Brush.linearGradient(listOf(borderColor, GoldDeep, borderColor)),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = avatarIconForId(avatarId),
            contentDescription = "آواتار بازیکن",
            tint = GoldBright,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

@Composable
fun VazhehChinEmblem(modifier: Modifier = Modifier) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_launcher_icon) else null
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(102.dp)
                .shadow(16.dp, CircleShape, ambientColor = GoldPrimary, spotColor = GoldBright)
                .clip(CircleShape)
                .border(2.5.dp, Brush.linearGradient(listOf(GoldBright, GoldDeep, GoldBright)), CircleShape),
        ) {
            AsyncImage(
                model = R.drawable.img_launcher_icon,
                contentDescription = stringResource(R.string.cd_logo),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 46.sp,
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = CharcoalDeep.copy(alpha = 0.9f),
                    offset = androidx.compose.ui.geometry.Offset(0f, 5f),
                    blurRadius = 10f,
                ),
            ),
            color = GoldBright,
        )
        Text(
            text = stringResource(R.string.app_subtitle),
            style = MaterialTheme.typography.titleSmall,
            color = WarmSand,
        )
    }
}
