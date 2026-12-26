package com.vazhehchin.game.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.audio.GameAudioFeedback
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

/**
 * Rich, luminous, balanced HomeScreen:
 * - Unobstructed mountain/waterfall/castle fantasy backdrop with golden fireflies (or holiday ambiance).
 * - Top corner bar: Profile avatar badge, Coin pill, and quick Audio mute toggle.
 * - Sleek vertical floating side icons along left & right edges (Map, Daily, Shop | Wisdom Lantern, Missions, Achievements)
 *   keeping the center airy and regal while putting every feature one tap away!
 * - Hero center emblem & two unmistakable bottom actions: «شروع بازی» (shimmering gold) and «تنظیمات».
 */
@Composable
fun HomeScreen(
    uiState: MainUiState,
    onStartGame: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenMissions: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenShop: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onToggleMusicQuick: () -> Unit = {},
    onOpenWisdomScroll: () -> Unit = {},
    onOpenActiveHolidayGift: (() -> Unit)? = null,
) {
    val currentLevelId = uiState.save.lastPlayedLevel.coerceIn(1, 150)
    val activeEvent = uiState.activeEvent
    val accent = activeEvent?.event?.palette?.accentBright ?: GoldBright
    val reducedAnim = uiState.save.settings.reducedAnimations
    val musicOn = uiState.save.settings.musicEnabled

    val floatOffset = if (!reducedAnim) {
        val inf = rememberInfiniteTransition(label = "emblem_float")
        inf.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "emblem_y",
        ).value
    } else 0f

    FantasyBackground(
        backgroundId = uiState.save.equipped.backgroundId,
        scrimAlpha = 0.22f,
        reducedAnim = reducedAnim,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
        ) {
            // Top Corner Luxury Utility Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Profile Avatar Pill
                    Surface(
                        onClick = {
                            GameAudioFeedback.playSoftTap()
                            onOpenProfile()
                        },
                        shape = RoundedCornerShape(50),
                        color = CharcoalCard.copy(alpha = 0.80f),
                        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_profile_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            AvatarBadgeView(
                                avatarId = uiState.save.equipped.avatarId,
                                frameId = uiState.save.equipped.profileFrameId,
                                size = 30.dp,
                            )
                            Text(
                                text = uiState.save.playerName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = WarmIvory,
                                maxLines = 1,
                            )
                        }
                    }

                    // Coins + Quick Sound Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CoinPill(coins = uiState.save.coins, onClick = onOpenShop)
                        Surface(
                            onClick = {
                                GameAudioFeedback.playSoftTap()
                                onToggleMusicQuick()
                            },
                            shape = CircleShape,
                            color = CharcoalCard.copy(alpha = 0.82f),
                            border = BorderStroke(1.2.dp, if (musicOn) accent.copy(alpha = 0.8f) else LockedText.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_music_toggle"),
                        ) {
                            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (musicOn) Icons.Filled.MusicNote else Icons.Filled.MusicOff,
                                    contentDescription = if (musicOn) "قطع موسیقی" else "پخش موسیقی",
                                    tint = if (musicOn) accent else LockedText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Automatic Iranian Holiday Greeting Pill (ONLY shown on real calendar holiday dates!)
                if (activeEvent != null) {
                    Surface(
                        onClick = {
                            GameAudioFeedback.playTap()
                            onOpenActiveHolidayGift?.invoke()
                        },
                        enabled = onOpenActiveHolidayGift != null && uiState.canClaimActiveEventGift,
                        shape = RoundedCornerShape(50),
                        color = activeEvent.event.palette.secondaryDark.copy(alpha = 0.90f),
                        border = BorderStroke(1.3.dp, accent),
                        modifier = Modifier.testTag("home_active_event_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = holidayIconForKey(activeEvent.event.iconKey),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = activeEvent.event.greeting,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = WarmIvory,
                                maxLines = 1,
                            )
                            if (uiState.canClaimActiveEventGift) {
                                Surface(shape = RoundedCornerShape(50), color = accent) {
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

            // Right Side Floating Luxury Badges (Map, Daily Gift, Shop)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp, bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EdgeFloatBadge(
                    label = "نقشه",
                    icon = Icons.Filled.Map,
                    accent = accent,
                    badgeCount = uiState.claimableChestsCount,
                    onClick = onOpenMap,
                    testTag = "home_edge_map",
                )
                EdgeFloatBadge(
                    label = "روزانه",
                    icon = Icons.Filled.CardGiftcard,
                    accent = if (uiState.canClaimDailyToday) SageBright else accent,
                    badgeCount = if (uiState.canClaimDailyToday) 1 else 0,
                    glowing = uiState.canClaimDailyToday,
                    onClick = onOpenDaily,
                    testTag = "home_edge_daily",
                )
                EdgeFloatBadge(
                    label = "فروشگاه",
                    icon = Icons.Filled.Storefront,
                    accent = accent,
                    onClick = onOpenShop,
                    testTag = "home_edge_shop",
                )
            }

            // Left Side Floating Luxury Badges (SIGNATURE Wisdom Lantern!, Missions, Achievements)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp, bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EdgeFloatBadge(
                    label = "حکمت",
                    icon = Icons.Filled.AutoAwesome,
                    accent = TurquoiseMist,
                    glowing = true,
                    onClick = onOpenWisdomScroll,
                    testTag = "home_edge_wisdom",
                )
                EdgeFloatBadge(
                    label = "مأموریت",
                    icon = Icons.Filled.AssignmentTurnedIn,
                    accent = accent,
                    badgeCount = uiState.claimableMissionsCount,
                    glowing = uiState.claimableMissionsCount > 0,
                    onClick = onOpenMissions,
                    testTag = "home_edge_missions",
                )
                EdgeFloatBadge(
                    label = "دستاورد",
                    icon = Icons.Filled.EmojiEvents,
                    accent = accent,
                    badgeCount = uiState.claimableAchievementsCount,
                    glowing = uiState.claimableAchievementsCount > 0,
                    onClick = onOpenAchievements,
                    testTag = "home_edge_achievements",
                )
            }

            // Center Brand Emblem (gentle levitation!) + Compact Level/Star Pill
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 86.dp)
                    .graphicsLayer { translationY = floatOffset.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                VazhehChinEmblem()

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CharcoalCard.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.62f)),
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

            // Hero Bottom Actions: «شروع بازی» (shimmering gold) & «تنظیمات»
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .padding(horizontal = 28.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GoldButton3D(
                    text = if (uiState.save.completedLevelsCount == 0 && uiState.save.levelProgress.isEmpty()) {
                        stringResource(R.string.btn_start_game)
                    } else {
                        "ادامه بازی • مرحله ${PersianNormalizer.toPersianDigits(currentLevelId)}"
                    },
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
                    height = 52.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_settings_button",
                )
            }
        }
    }
}

@Composable
private fun EdgeFloatBadge(
    label: String,
    icon: ImageVector,
    accent: Color,
    badgeCount: Int = 0,
    glowing: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(onClick = {
                GameAudioFeedback.playSoftTap()
                onClick()
            }),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(if (glowing) 12.dp else 4.dp, CircleShape, ambientColor = accent, spotColor = accent)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(listOf(WalnutWarm.copy(alpha = 0.90f), CharcoalCard.copy(alpha = 0.90f)))
                    )
                    .border(
                        width = if (glowing) 1.8.dp else 1.1.dp,
                        color = if (glowing) accent else BronzeBorder.copy(alpha = 0.8f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (glowing) accent else GoldBright,
                    modifier = Modifier.size(23.dp),
                )
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .sizeIn(minWidth = 18.dp, minHeight = 18.dp)
                        .clip(CircleShape)
                        .background(SageBright)
                        .border(1.5.dp, CharcoalDeep, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = PersianNormalizer.toPersianDigits(badgeCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = CharcoalDeep,
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = CharcoalDeep.copy(alpha = 0.72f),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = WarmIvory,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}
