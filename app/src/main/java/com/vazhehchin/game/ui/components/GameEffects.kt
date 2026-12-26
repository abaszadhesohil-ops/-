package com.vazhehchin.game.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.domain.ActiveEventStatus
import com.vazhehchin.game.domain.HolidayParticleStyle
import com.vazhehchin.game.domain.PersianNormalizer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class AmbientSeed(
    val xFrac: Float,
    val yOffset: Float,
    val speed: Float,
    val sizeDp: Float,
    val drift: Float,
    val phase: Float,
    val isSecondary: Boolean,
)

/**
 * Lightweight, GPU-accelerated ambient holiday particle layer.
 * Zero object allocations per frame; automatically disabled when reducedAnimations is on
 * or on ordinary days with no active holiday.
 */
@Composable
fun HolidayAmbientOverlay(
    activeEvent: ActiveEventStatus?,
    reducedAnim: Boolean,
    modifier: Modifier = Modifier,
) {
    if (activeEvent == null || reducedAnim || activeEvent.event.particleStyle == HolidayParticleStyle.NONE) {
        return
    }
    val style = activeEvent.event.particleStyle
    val c1 = activeEvent.event.palette.particlePrimary
    val c2 = activeEvent.event.palette.particleSecondary

    val seeds = remember(style) {
        val rng = Random(style.ordinal * 9137 + 42)
        val count = if (style == HolidayParticleStyle.STARS_CRESCENT) 20 else 16
        List(count) {
            AmbientSeed(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.05f + rng.nextFloat() * 0.09f,
                sizeDp = 4f + rng.nextFloat() * 6f,
                drift = 0.015f + rng.nextFloat() * 0.03f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                isSecondary = rng.nextBoolean(),
            )
        }
    }

    val inf = rememberInfiniteTransition(label = "holiday_ambient")
    val clock by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "holiday_clock",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = clock * (2f * PI.toFloat())
        for (s in seeds) {
            val baseColor = if (s.isSecondary) c2 else c1
            when (style) {
                HolidayParticleStyle.PETALS, HolidayParticleStyle.LEAVES -> {
                    val progress = (s.yOffset + clock * (0.7f + s.speed * 4f)) % 1.15f - 0.08f
                    val px = (s.xFrac + sin(t * 1.4f + s.phase) * s.drift) * w
                    val py = progress * h
                    val r = s.sizeDp.dp.toPx()
                    rotate(degrees = (clock * 360f + s.phase * 57f) % 360f, pivot = Offset(px, py)) {
                        drawOval(
                            color = baseColor.copy(alpha = 0.62f),
                            topLeft = Offset(px - r, py - r * 0.52f),
                            size = Size(r * 2f, r * 1.04f),
                        )
                    }
                }
                HolidayParticleStyle.EMBERS, HolidayParticleStyle.RUBY_GLOW -> {
                    val progress = 1f - ((s.yOffset + clock * (0.6f + s.speed * 5f)) % 1.1f)
                    val px = (s.xFrac + sin(t * 2f + s.phase) * s.drift) * w
                    val py = progress * h
                    val twinkle = (0.35f + 0.65f * ((sin(t * 3f + s.phase) + 1f) * 0.5f))
                    val r = (s.sizeDp * 0.55f).dp.toPx()
                    drawCircle(color = baseColor.copy(alpha = 0.25f * twinkle), radius = r * 2.4f, center = Offset(px, py))
                    drawCircle(color = baseColor.copy(alpha = 0.78f * twinkle), radius = r, center = Offset(px, py))
                }
                HolidayParticleStyle.STARS_CRESCENT, HolidayParticleStyle.SPARKS -> {
                    val px = s.xFrac * w
                    val py = (s.yOffset * 0.72f + 0.04f) * h
                    val twinkle = (0.2f + 0.8f * ((sin(t * 2.5f + s.phase) + 1f) * 0.5f))
                    val r = (s.sizeDp * 0.62f).dp.toPx()
                    drawCircle(color = baseColor.copy(alpha = 0.22f * twinkle), radius = r * 2.1f, center = Offset(px, py))
                    // 4-point diamond star
                    drawLine(baseColor.copy(alpha = 0.75f * twinkle), Offset(px - r * 1.6f, py), Offset(px + r * 1.6f, py), strokeWidth = 1.6.dp.toPx())
                    drawLine(baseColor.copy(alpha = 0.75f * twinkle), Offset(px, py - r * 1.6f), Offset(px, py + r * 1.6f), strokeWidth = 1.6.dp.toPx())
                }
                HolidayParticleStyle.NONE -> Unit
            }
        }
    }
}

private data class BurstParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val sizeDp: Float,
    val colorAlt: Boolean,
)

/**
 * Crisp radial golden burst fired when a target or bonus word is discovered.
 */
@Composable
fun GoldenBurstEffect(
    triggerNonce: Long,
    accentColor: Color = GoldBright,
    reducedAnim: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (reducedAnim) return
    val progress = remember { Animatable(1f) }
    val particles = remember {
        val rng = Random(2026)
        List(22) { i ->
            BurstParticle(
                angleRad = ((i.toFloat() / 22f) * 2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.22f,
                speedFactor = 0.55f + rng.nextFloat() * 0.75f,
                sizeDp = 4f + rng.nextFloat() * 5.5f,
                colorAlt = i % 3 == 0,
            )
        }
    }

    LaunchedEffect(triggerNonce) {
        if (triggerNonce > 0L) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
        }
    }

    val p = progress.value
    if (p >= 0.99f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height * 0.44f
        val maxR = minOf(size.width, size.height) * 0.38f
        val alpha = (1f - p).coerceIn(0f, 1f)

        // Central golden shockwave halo
        drawCircle(
            color = accentColor.copy(alpha = alpha * 0.28f),
            radius = maxR * (0.2f + p * 0.85f),
            center = Offset(cx, cy),
        )
        for (pt in particles) {
            val dist = maxR * p * pt.speedFactor
            val px = cx + cos(pt.angleRad) * dist
            val py = cy + sin(pt.angleRad) * dist
            val r = pt.sizeDp.dp.toPx() * (1f - p * 0.55f)
            val color = if (pt.colorAlt) WarmIvory else accentColor
            drawCircle(color = color.copy(alpha = alpha * 0.92f), radius = r, center = Offset(px, py))
        }
    }
}

private data class ConfettiPiece(
    val xStart: Float,
    val drift: Float,
    val speed: Float,
    val rotOffset: Float,
    val wDp: Float,
    val hDp: Float,
    val colorIdx: Int,
)

/**
 * Festive lightweight confetti burst rendered behind/around the Level Complete dialog.
 */
@Composable
fun CelebrationConfettiEffect(
    active: Boolean,
    reducedAnim: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!active || reducedAnim) return
    val pieces = remember {
        val rng = Random(7741)
        List(32) {
            ConfettiPiece(
                xStart = 0.08f + rng.nextFloat() * 0.84f,
                drift = (rng.nextFloat() - 0.5f) * 0.18f,
                speed = 0.72f + rng.nextFloat() * 0.58f,
                rotOffset = rng.nextFloat() * 360f,
                wDp = 6f + rng.nextFloat() * 5f,
                hDp = 9f + rng.nextFloat() * 6f,
                colorIdx = rng.nextInt(4),
            )
        }
    }
    val colors = remember { listOf(GoldBright, WarmIvory, SageBright, TurquoiseMist) }
    val inf = rememberInfiniteTransition(label = "confetti")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart),
        label = "confetti_t",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        for (c in pieces) {
            val yFrac = ((t * c.speed) + (c.rotOffset / 360f)) % 1.15f - 0.1f
            val px = (c.xStart + sin(t * 2f * PI.toFloat() + c.rotOffset) * 0.04f + c.drift * t) * w
            val py = yFrac * h
            val cw = c.wDp.dp.toPx()
            val ch = c.hDp.dp.toPx()
            rotate(degrees = (c.rotOffset + t * 520f) % 360f, pivot = Offset(px, py)) {
                drawRect(
                    color = colors[c.colorIdx].copy(alpha = 0.88f),
                    topLeft = Offset(px - cw / 2f, py - ch / 2f),
                    size = Size(cw, ch),
                )
            }
        }
    }
}

/**
 * Animated celebratory toast when the player crosses a new achievement threshold!
 */
@Composable
fun AchievementUnlockBanner(
    title: String?,
    rewardCoins: Int,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = title != null,
        enter = slideInVertically(initialOffsetY = { -it * 2 }, animationSpec = spring(dampingRatio = 0.6f)) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it * 2 }) + fadeOut(),
        modifier = modifier,
    ) {
        if (title != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WalnutWarm.copy(alpha = 0.97f),
                border = BorderStroke(1.8.dp, GoldBright),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 420.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(GoldBright, GoldDeep)))
                            .border(1.5.dp, WarmIvory, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "دستاورد جدید",
                            tint = CharcoalDeep,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "دستاورد تازه آزاد شد!",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
                        )
                        Text(
                            text = "«$title» (+${PersianNormalizer.toPersianDigits(rewardCoins)} سکه آماده دریافت)",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmIvory,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated treasure chest graphic with warm spinning sunbeam rays and bounce pop.
 */
@Composable
fun AnimatedTreasureChestArt(
    size: Dp = 132.dp,
    reducedAnim: Boolean = false,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_treasure_chest) else null
    val popScale = remember { Animatable(if (reducedAnim) 1f else 0.4f) }
    LaunchedEffect(Unit) {
        if (!reducedAnim) {
            popScale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 280f))
        }
    }
    val inf = if (!reducedAnim) rememberInfiniteTransition(label = "chest_rays") else null
    val rayAngle = inf?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "ray_angle",
    )?.value ?: 0f

    Box(modifier = Modifier.size(size + 36.dp), contentAlignment = Alignment.Center) {
        if (!reducedAnim) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(listOf(GoldBright.copy(alpha = 0.55f), Color.Transparent), center = c, radius = r),
                    radius = r,
                    center = c,
                )
                rotate(rayAngle, pivot = c) {
                    val rayPath = Path()
                    for (i in 0 until 8) {
                        val a1 = (i * 45.0) * PI / 180.0
                        val a2 = (i * 45.0 + 18.0) * PI / 180.0
                        rayPath.reset()
                        rayPath.moveTo(c.x, c.y)
                        rayPath.lineTo(c.x + (cos(a1) * r).toFloat(), c.y + (sin(a1) * r).toFloat())
                        rayPath.lineTo(c.x + (cos(a2) * r).toFloat(), c.y + (sin(a2) * r).toFloat())
                        rayPath.close()
                        drawPath(rayPath, color = GoldBright.copy(alpha = 0.22f))
                    }
                }
            }
        }
        AsyncImage(
            model = R.drawable.img_treasure_chest,
            contentDescription = stringResource(R.string.cd_chest),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = popScale.value
                    scaleY = popScale.value
                }
                .clip(RoundedCornerShape(22.dp))
                .border(2.2.dp, GoldBright, RoundedCornerShape(22.dp)),
        )
    }
}
