package com.vazhehchin.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

/**
 * Next-gen minimal, serene luxury HomeScreen.
 * Shows ONLY the brand emblem, subtle progress readout, automatic holiday greeting
 * (strictly on real Iranian calendar dates — zero manual holiday menu!), and
 * EXACTLY TWO main buttons: «شروع بازی» and «تنظیمات».
 */
@Composable
fun HomeScreen(
    uiState: MainUiState,
    onStartGame: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenActiveHolidayGift: (() -> Unit)? = null,
) {
    val currentLevelId = uiState.save.lastPlayedLevel.coerceIn(1, 150)
    val activeEvent = uiState.activeEvent
    val accent = activeEvent?.event?.palette?.accentBright ?: GoldBright
    val reducedAnim = uiState.save.settings.reducedAnimations

    FantasyBackground(
        backgroundId = uiState.save.equipped.backgroundId,
        scrimAlpha = 0.24f,
        reducedAnim = reducedAnim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = 28.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top area: Automatic festive greeting pill ONLY on real Iranian holidays!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (activeEvent != null) {
                    Surface(
                        onClick = { onOpenActiveHolidayGift?.invoke() },
                        enabled = onOpenActiveHolidayGift != null && uiState.canClaimActiveEventGift,
                        shape = RoundedCornerShape(50),
                        color = activeEvent.event.palette.secondaryDark.copy(alpha = 0.88f),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.9f)),
                        modifier = Modifier.testTag("home_active_event_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = holidayIconForKey(activeEvent.event.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = activeEvent.event.greeting,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = WarmIvory,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                            if (uiState.canClaimActiveEventGift) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accent,
                                ) {
                                    Text(
                                        text = "عیدی",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = CharcoalDeep,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Center focal piece: Sculpted new Vazheh Chin Emblem + compact level badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                VazhehChinEmblem()

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CharcoalCard.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "مرحله ${PersianNormalizer.toPersianDigits(currentLevelId)} از ۱۵۰",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = WarmIvory,
                        )
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "ستاره",
                            tint = GoldBright,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = PersianNormalizer.toPersianDigits(uiState.save.totalStars),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
                        )
                    }
                }
            }

            // Bottom focal action zone: STRICTLY TWO main buttons («شروع بازی» and «تنظیمات»)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GoldButton3D(
                    text = stringResource(R.string.btn_start_game),
                    onClick = onStartGame,
                    icon = Icons.Filled.PlayArrow,
                    height = 62.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "start_game_button",
                )
                WalnutButton3D(
                    text = stringResource(R.string.nav_settings),
                    onClick = onOpenSettings,
                    icon = Icons.Filled.Settings,
                    height = 54.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_settings_button",
                )
            }
        }
    }
}
