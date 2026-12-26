package com.vazhehchin.game.ui.components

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
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import com.vazhehchin.game.domain.GameRules
import com.vazhehchin.game.domain.PersianNormalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

val LuckyWheelPrizes: List<Int> = GameRules.WHEEL_PRIZES

/**
 * Small, refined 3D-styled animated side spinning wheel widget for the gameplay screen.
 * Original Vazheh Chin Persian-rosette design: gentle idle spin, warm rim glow,
 * responsive touch bounce, zero obstruction to gameplay.
 */
@Composable
fun SideSpinWheelBadge(
    isReady: Boolean,
    reducedAnim: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "side_wheel_scale",
    )

    val angle = if (!reducedAnim) {
        val inf = rememberInfiniteTransition(label = "side_wheel_idle")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isReady) 9500 else 22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "side_wheel_angle",
        ).value
    } else 0f

    val sectorColors = remember {
        listOf(
            Color(0xFFECB544),
            Color(0xFF2AB5AB),
            Color(0xFFD6455E),
            Color(0xFF5DC489),
            Color(0xFF5694E6),
            Color(0xFFE09132),
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("side_spin_wheel_button")
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 32.dp, color = GoldBright),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Outer golden rim glow + rotating mini wheel
        Box(
            modifier = Modifier
                .size(52.dp)
                .shadow(if (isReady) 10.dp else 4.dp, CircleShape, ambientColor = GoldBright, spotColor = GoldPrimary)
                .clip(CircleShape)
                .background(CharcoalDeep)
                .border(2.2.dp, if (isReady) GoldBright else BronzeBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                val sweep = 360f / sectorColors.size
                rotate(degrees = angle, pivot = c) {
                    sectorColors.forEachIndexed { i, color ->
                        drawArc(
                            color = color,
                            startAngle = i * sweep,
                            sweepAngle = sweep,
                            useCenter = true,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = Size(r * 2f, r * 2f),
                        )
                    }
                    // Inner geometric star ring
                    drawCircle(
                        color = WarmIvory.copy(alpha = 0.72f),
                        radius = r * 0.92f,
                        center = c,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(listOf(GoldBright, GoldDeep), center = c, radius = r * 0.36f),
                    radius = r * 0.32f,
                    center = c,
                )
            }
        }
        // Subtle green dot badge when free spin is ready
        if (isReady) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(SageBright)
                    .border(1.5.dp, CharcoalDeep, CircleShape),
            )
        }
    }
}

/**
 * Interactive fair bonus wheel dialog («گردونهٔ خوش‌یمن»).
 * Zero gambling, zero real money — grants small friendly offline coin rewards on a 4-hour cooldown.
 */
@Composable
fun LuckyWheelDialog(
    isReady: Boolean,
    remainingMinutes: Int,
    reducedAnim: Boolean,
    onTickSound: () -> Unit,
    onStopSound: () -> Unit,
    onClaimPrize: (Int) -> Unit,
    onClaimSector: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val wheelRotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var wonPrize by remember { mutableStateOf<Int?>(null) }

    val sectorColors = remember {
        listOf(
            Color(0xFFD69A28),
            Color(0xFF288C84),
            Color(0xFFB53B52),
            Color(0xFF3E9C69),
            Color(0xFF3C72B8),
            Color(0xFFBE6F22),
        )
    }

    Dialog(onDismissRequest = { if (!spinning) onDismiss() }) {
        LuxuryCard(borderColor = GoldBright, backgroundColor = CharcoalSurface.copy(alpha = 0.98f)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "گردونهٔ خوش‌یمن",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
                    color = GoldBright,
                )
                Text(
                    text = "هدیهٔ دوره‌ای و رایگان برای همراهان واژه‌چین",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmSand,
                    textAlign = TextAlign.Center,
                )

                // Large 3D Wheel with top pointer triangle
                Box(modifier = Modifier.size(236.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(220.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f
                        val count = LuckyWheelPrizes.size
                        val sweep = 360f / count
                        rotate(degrees = wheelRotation.value, pivot = c) {
                            LuckyWheelPrizes.forEachIndexed { i, _ ->
                                drawArc(
                                    color = sectorColors[i],
                                    startAngle = -90f + i * sweep,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    topLeft = Offset(c.x - r, c.y - r),
                                    size = Size(r * 2f, r * 2f),
                                )
                                drawArc(
                                    color = GoldBright.copy(alpha = 0.65f),
                                    startAngle = -90f + i * sweep,
                                    sweepAngle = sweep,
                                    useCenter = true,
                                    style = Stroke(width = 2.dp.toPx()),
                                    topLeft = Offset(c.x - r, c.y - r),
                                    size = Size(r * 2f, r * 2f),
                                )
                            }
                        }
                        drawCircle(
                            color = GoldBright,
                            radius = r,
                            center = c,
                            style = Stroke(width = 6.dp.toPx()),
                        )
                        // Brass pin rivets on outer rim
                        for (k in 0 until 12) {
                            val a = (k * 30.0) * PI / 180.0
                            drawCircle(
                                color = WarmIvory,
                                radius = 3.dp.toPx(),
                                center = Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat()),
                            )
                        }
                        // Center emblem cap
                        drawCircle(
                            brush = Brush.radialGradient(listOf(GoldBright, GoldDeep), center = c, radius = 26.dp.toPx()),
                            radius = 24.dp.toPx(),
                            center = c,
                        )
                        drawCircle(
                            color = WarmIvory,
                            radius = 24.dp.toPx(),
                            center = c,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }

                    // Crisp pointer triangle at top
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-2).dp)
                            .size(width = 26.dp, height = 24.dp),
                    ) {
                        val path = Path().apply {
                            moveTo(size.width / 2f, size.height)
                            lineTo(0f, 0f)
                            lineTo(size.width, 0f)
                            close()
                        }
                        drawPath(path, color = WarmIvory)
                        drawPath(path, color = GoldDeep, style = Stroke(width = 2.dp.toPx()))
                    }

                    // Coin labels rotating smoothly along each sector center
                    Box(modifier = Modifier.size(220.dp)) {
                        LuckyWheelPrizes.forEachIndexed { idx, prize ->
                            val deg = wheelRotation.value - 90f + (idx + 0.5f) * (360f / LuckyWheelPrizes.size)
                            val rad = deg * PI / 180.0
                            val dx = (cos(rad) * 68.0).toFloat()
                            val dy = (sin(rad) * 68.0).toFloat()
                            Text(
                                text = PersianNormalizer.toPersianDigits(prize),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WarmIvory,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset(x = dx.dp, y = dy.dp),
                            )
                        }
                    }
                }

                if (wonPrize != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SageDark,
                        border = BorderStroke(1.2.dp, SageBright),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldBright, modifier = Modifier.size(20.dp))
                            Text(
                                text = "مبارک است! +${PersianNormalizer.toPersianDigits(wonPrize!!)} سکه هدیه",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = WarmIvory,
                            )
                        }
                    }
                } else if (!isReady) {
                    val hrs = remainingMinutes / 60
                    val mins = remainingMinutes % 60
                    Text(
                        text = "چرخش بعدی تا ${PersianNormalizer.toPersianDigits(hrs)} ساعت و ${PersianNormalizer.toPersianDigits(mins)} دقیقه دیگر",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmSand,
                        textAlign = TextAlign.Center,
                    )
                }

                GoldButton3D(
                    text = when {
                        wonPrize != null -> "دریافت و ادامه"
                        spinning -> "در حال چرخش..."
                        isReady -> "بچرخان!"
                        else -> "در انتظار نوبت بعدی"
                    },
                    onClick = {
                        when {
                            wonPrize != null -> {
                                onDismiss()
                            }
                            !spinning && isReady -> {
                                spinning = true
                                scope.launch {
                                    // Fair pseudo-random sector index
                                    val targetIdx = ((System.nanoTime() / 137L) % LuckyWheelPrizes.size).toInt().let { if (it < 0) -it else it }
                                    val sectorAngle = 360f / LuckyWheelPrizes.size
                                    val desiredStop = 360f - (targetIdx + 0.5f) * sectorAngle
                                    val totalDelta = (360f * 5f) + desiredStop
                                    var lastSectorTick = -1

                                    if (reducedAnim) {
                                        wheelRotation.snapTo(desiredStop)
                                        delay(220)
                                    } else {
                                        wheelRotation.animateTo(
                                            targetValue = totalDelta,
                                            animationSpec = tween(durationMillis = 3200, easing = CubicBezierEasing(0.18f, 0.85f, 0.25f, 1f)),
                                        ) {
                                            val currSector = floor(value / sectorAngle).toInt()
                                            if (currSector != lastSectorTick) {
                                                lastSectorTick = currSector
                                                onTickSound()
                                            }
                                        }
                                    }
                                    onStopSound()
                                    val prize = LuckyWheelPrizes[targetIdx]
                                    wonPrize = prize
                                    spinning = false
                                    if (onClaimSector != null) {
                                        onClaimSector(targetIdx)
                                    } else {
                                        onClaimPrize(prize)
                                    }
                                }
                            }
                        }
                    },
                    enabled = (isReady && !spinning) || wonPrize != null,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "spin_wheel_action_button",
                )

                if (!spinning) {
                    TextButton(onClick = onDismiss) {
                        Text("بستن", color = WarmSand)
                    }
                }
            }
        }
    }
}
