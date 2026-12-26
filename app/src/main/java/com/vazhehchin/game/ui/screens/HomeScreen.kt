package com.vazhehchin.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onStartGame: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenMissions: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEvents: () -> Unit,
) {
    val currentLevelId = uiState.save.lastPlayedLevel.coerceIn(1, 150)
    val currentZone = GameCatalogs.zoneForLevel(currentLevelId)
    val activeEvent = uiState.activeEvent
    val eventAccent = activeEvent?.event?.palette?.accentBright ?: GoldBright

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.22f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Utility Bar: Profile, Coins, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(50),
                    color = CharcoalCard.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.72f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_profile_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AvatarBadgeView(
                            avatarId = uiState.save.equipped.avatarId,
                            frameId = uiState.save.equipped.profileFrameId,
                            size = 30.dp,
                        )
                        Text(
                            text = uiState.save.playerName,
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmIvory,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CoinPill(coins = uiState.save.coins, onClick = onOpenShop)
                    Surface(
                        onClick = onOpenSettings,
                        shape = CircleShape,
                        color = CharcoalCard.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button"),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = eventAccent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            // Active Iranian Holiday Banner (auto-appears on Nowruz, Yalda, Mab'ath, Eid, etc. and disappears afterward!)
            if (activeEvent != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    onClick = onOpenEvents,
                    shape = RoundedCornerShape(16.dp),
                    color = activeEvent.event.palette.secondaryDark.copy(alpha = 0.92f),
                    border = BorderStroke(1.4.dp, activeEvent.event.palette.accentBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_active_event_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = holidayIconForKey(activeEvent.event.iconKey),
                            contentDescription = null,
                            tint = activeEvent.event.palette.accentBright,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeEvent.event.title + if (activeEvent.isPreview) " (پیش‌نمایش)" else "",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = activeEvent.event.palette.accentBright,
                            )
                            Text(
                                text = activeEvent.event.greeting,
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmIvory,
                            )
                        }
                        if (uiState.canClaimActiveEventGift) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = activeEvent.event.palette.accentBright,
                            ) {
                                Text(
                                    text = "عیدی!",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CharcoalDeep,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (activeEvent != null) 14.dp else 24.dp))

            // Brand Emblem & Title
            VazhehChinEmblem()

            Spacer(modifier = Modifier.height(20.dp))

            // Current Level Card
            LuxuryCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = eventAccent.copy(alpha = 0.72f),
                backgroundColor = CharcoalCard.copy(alpha = 0.78f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "مرحله فعلی: ${PersianNormalizer.toPersianDigits(currentLevelId)} از ۱۵۰",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = eventAccent,
                        )
                        Text(
                            text = "${currentZone.title} • ${uiState.save.completedLevelsCount} تکمیل‌شده",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmSand,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "ستاره",
                            tint = GoldBright,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = PersianNormalizer.toPersianDigits(uiState.save.totalStars),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WarmIvory,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Raised 3D Start Button
            GoldButton3D(
                text = if (uiState.save.completedLevelsCount == 0 && uiState.save.levelProgress.isEmpty()) {
                    stringResource(R.string.btn_start_game)
                } else {
                    "شروع بازی • مرحله ${PersianNormalizer.toPersianDigits(currentLevelId)}"
                },
                onClick = onStartGame,
                icon = Icons.Filled.PlayArrow,
                height = 60.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_game_button",
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Featured Row: Events & Daily Word Challenge
            WalnutButton3D(
                text = if (uiState.canClaimDailyChallenge) {
                    "رویدادهای ایران و چالش روزانه (+۴۰ سکه)"
                } else {
                    "تقویم جشن‌ها و رویدادهای ایران"
                },
                onClick = onOpenEvents,
                icon = Icons.Filled.Celebration,
                badgeCount = (if (uiState.canClaimActiveEventGift) 1 else 0) + (if (uiState.canClaimDailyChallenge) 1 else 0),
                highlightBorder = uiState.canClaimActiveEventGift || uiState.canClaimDailyChallenge,
                modifier = Modifier.fillMaxWidth(),
                testTag = "home_events_button",
            )

            Spacer(modifier = Modifier.height(11.dp))

            // Navigation Feature Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WalnutButton3D(
                    text = stringResource(R.string.nav_map),
                    onClick = onOpenMap,
                    icon = Icons.Filled.Map,
                    badgeCount = uiState.claimableChestsCount,
                    modifier = Modifier.weight(1f),
                    testTag = "home_map_button",
                )
                WalnutButton3D(
                    text = stringResource(R.string.nav_daily),
                    onClick = onOpenDaily,
                    icon = Icons.Filled.CardGiftcard,
                    badgeCount = if (uiState.canClaimDailyToday) 1 else 0,
                    highlightBorder = uiState.canClaimDailyToday,
                    modifier = Modifier.weight(1f),
                    testTag = "home_daily_button",
                )
            }

            Spacer(modifier = Modifier.height(11.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WalnutButton3D(
                    text = stringResource(R.string.nav_missions),
                    onClick = onOpenMissions,
                    icon = Icons.Filled.AssignmentTurnedIn,
                    badgeCount = uiState.claimableMissionsCount,
                    highlightBorder = uiState.claimableMissionsCount > 0,
                    modifier = Modifier.weight(1f),
                    testTag = "home_missions_button",
                )
                WalnutButton3D(
                    text = stringResource(R.string.nav_achievements),
                    onClick = onOpenAchievements,
                    icon = Icons.Filled.EmojiEvents,
                    badgeCount = uiState.claimableAchievementsCount,
                    highlightBorder = uiState.claimableAchievementsCount > 0,
                    modifier = Modifier.weight(1f),
                    testTag = "home_achievements_button",
                )
            }

            Spacer(modifier = Modifier.height(11.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WalnutButton3D(
                    text = stringResource(R.string.nav_shop),
                    onClick = onOpenShop,
                    icon = Icons.Filled.Storefront,
                    modifier = Modifier.weight(1f),
                    testTag = "home_shop_button",
                )
                WalnutButton3D(
                    text = stringResource(R.string.nav_profile),
                    onClick = onOpenProfile,
                    icon = Icons.Filled.Person,
                    modifier = Modifier.weight(1f),
                    testTag = "home_profile_grid_button",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
