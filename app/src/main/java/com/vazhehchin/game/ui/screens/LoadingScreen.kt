package com.vazhehchin.game.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.domain.ActiveEventStatus
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.components.HolidayAmbientOverlay
import com.vazhehchin.game.ui.components.backgroundDrawableForId
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-progress animated loading screen reflecting actual async initialization stages:
 * dictionary loading -> 150-level indexing -> save migration -> Persian audio warmup -> theme check.
 * ZERO artificial sleep delays!
 */
@Composable
fun LoadingScreen(
    progress: Float,
    statusMessage: String,
    activeEvent: ActiveEventStatus?,
) {
    val bgId = activeEvent?.event?.backgroundId ?: "bg_mountains"
    val bgRes = backgroundDrawableForId(bgId)
    val accent = activeEvent?.event?.palette?.accentBright ?: GoldBright
    val previewBg = if (LocalInspectionMode.current) painterResource(bgRes) else null
    val previewLogo = if (LocalInspectionMode.current) painterResource(R.drawable.img_launcher_icon) else null

    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        logoScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 260f))
    }
    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "loading_progress",
    )

    val inf = rememberInfiniteTransition(label = "loading_glow")
    val glowPulse by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow_pulse",
    )
    val dustClock by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(10000, easing = LinearEasing), RepeatMode.Restart),
        label = "dust_clock",
    )
    val motes = remember {
        val rng = Random(3091)
        List(18) { Triple(rng.nextFloat(), rng.nextFloat(), 2f + rng.nextFloat() * 3f) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CharcoalDeep)
            .testTag("loading_screen"),
    ) {
        AsyncImage(
            model = bgRes,
            contentDescription = stringResource(R.string.cd_background),
            placeholder = previewBg,
            error = previewBg,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to CharcoalDeep.copy(alpha = 0.42f),
                        0.45f to CharcoalDeep.copy(alpha = 0.56f),
                        1f to CharcoalDeep.copy(alpha = 0.86f),
                    )
                ),
        )

        // Subtle golden floating stardust
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            motes.forEachIndexed { idx, (xf, yf, sz) ->
                val y = ((yf - dustClock * (0.28f + (idx % 3) * 0.08f)) % 1f + 1f) % 1f
                val alpha = (0.2f + 0.55f * ((sin((dustClock * 2f * PI + idx).toDouble()).toFloat() + 1f) * 0.5f))
                drawCircle(
                    color = accent.copy(alpha = alpha),
                    radius = sz.dp.toPx(),
                    center = Offset(xf * w, y * h),
                )
            }
        }

        if (activeEvent != null) {
            HolidayAmbientOverlay(activeEvent = activeEvent, reducedAnim = false)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Animated Brand Emblem + Warm Halo
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .graphicsLayer {
                                scaleX = glowPulse
                                scaleY = glowPulse
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), Color.Transparent))
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .shadow(20.dp, CircleShape, ambientColor = accent, spotColor = GoldPrimary)
                            .clip(CircleShape)
                            .border(3.dp, Brush.linearGradient(listOf(accent, GoldDeep, accent)), CircleShape),
                    ) {
                        AsyncImage(
                            model = R.drawable.img_launcher_icon,
                            contentDescription = stringResource(R.string.cd_logo),
                            placeholder = previewLogo,
                            error = previewLogo,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                    color = accent,
                )
                Text(
                    text = activeEvent?.event?.greeting ?: stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmSand,
                    textAlign = TextAlign.Center,
                )
            }

            // Real Progress Bar + Engaging Persian Stage Text
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = WarmIvory,
                        maxLines = 1,
                    )
                    Text(
                        text = "${PersianNormalizer.toPersianDigits((smoothProgress * 100).toInt())}٪",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(50))
                        .background(CharcoalCard.copy(alpha = 0.88f))
                        .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(50)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(smoothProgress.coerceAtLeast(0.04f))
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(listOf(GoldDeep, accent, WarmIvory.copy(alpha = 0.9f)))
                            ),
                    )
                }
            }
        }
    }
}
