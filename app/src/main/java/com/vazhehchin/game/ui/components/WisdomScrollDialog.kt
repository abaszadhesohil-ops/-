package com.vazhehchin.game.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import com.vazhehchin.game.data.PersianWisdomCatalog
import com.vazhehchin.game.data.PersianWisdomEntry

/**
 * Signature Vazheh Chin surprise feature: «فانوس حکمت» (Lantern of Persian Wisdom).
 * Unfurls a luminous gilded parchment scroll with authentic classical Iranian verses
 * (Hafez, Saadi, Ferdowsi, Rumi, Khayyam, ...) tied to the beauty of Persian words!
 */
@Composable
fun WisdomScrollDialog(
    initialEntry: PersianWisdomEntry? = null,
    reducedAnim: Boolean = false,
    onDrawNew: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var entry by remember { mutableStateOf(initialEntry ?: PersianWisdomCatalog.pickRandom()) }
    var nonce by remember { mutableStateOf(0) }
    val scaleY = remember { Animatable(if (reducedAnim) 1f else 0.12f) }
    val alpha = remember { Animatable(if (reducedAnim) 1f else 0f) }

    LaunchedEffect(nonce) {
        if (!reducedAnim) {
            scaleY.snapTo(0.18f)
            alpha.snapTo(0f)
            alpha.animateTo(1f, tween(280))
        }
    }
    LaunchedEffect(nonce) {
        if (!reducedAnim) {
            scaleY.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.scaleY = scaleY.value
                    this.alpha = alpha.value
                },
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CharcoalSurface.copy(alpha = 0.98f),
                border = BorderStroke(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(GoldBright, GoldPrimary, TurquoiseMist, GoldBright)),
                ),
                shadowElevation = 18.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(WalnutWarm.copy(alpha = 0.55f), CharcoalSurface, CharcoalDeep.copy(alpha = 0.96f))
                            )
                        )
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Glowing Lantern Emblem
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(GoldBright, GoldDeep)))
                            .border(2.dp, WarmIvory, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "فانوس حکمت",
                            tint = CharcoalDeep,
                            modifier = Modifier.size(30.dp),
                        )
                    }

                    Text(
                        text = "فانوس حکمت و شعر",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 23.sp),
                        color = GoldBright,
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SageDark.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SageBright.copy(alpha = 0.8f)),
                    ) {
                        Text(
                            text = "واژهٔ الهام: «${entry.keyword}»  •  ${entry.poet}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = WarmIvory,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        )
                    }

                    // Gilded Verse Parchment Box
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = WarmIvory.copy(alpha = 0.95f),
                        border = BorderStroke(1.6.dp, GoldPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = entry.verseLine1,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 28.sp,
                                ),
                                color = CharcoalDeep,
                                textAlign = TextAlign.Center,
                            )
                            HorizontalDivider(
                                color = GoldPrimary.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(0.55f),
                            )
                            Text(
                                text = entry.verseLine2,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 28.sp,
                                ),
                                color = CharcoalDeep,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Text(
                        text = entry.reflection,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 21.sp),
                        color = WarmSand,
                        textAlign = TextAlign.Center,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WalnutButton3D(
                            text = "نیت تازه",
                            onClick = {
                                onDrawNew()
                                entry = PersianWisdomCatalog.pickRandom(excludeId = entry.id)
                                nonce++
                            },
                            icon = Icons.Filled.Refresh,
                            height = 46.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "wisdom_new_button",
                        )
                        GoldButton3D(
                            text = "بستن",
                            onClick = onDismiss,
                            height = 46.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "wisdom_close_button",
                        )
                    }
                }
            }
        }
    }
}
