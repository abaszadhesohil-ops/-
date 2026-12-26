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
) {
    val currentLevelId = uiState.save.lastPlayedLevel.coerceIn(1, 150)
    val currentZone = GameCatalogs.zoneForLevel(currentLevelId)

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.44f) {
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
                    color = CharcoalDeep.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.85f)),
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
                        color = CharcoalDeep.copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.85f)),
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
                                tint = GoldBright,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Brand Emblem & Title
            VazhehChinEmblem()

            Spacer(modifier = Modifier.height(24.dp))

            // Current Level Card
            LuxuryCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = GoldPrimary.copy(alpha = 0.7f),
                backgroundColor = CharcoalCard.copy(alpha = 0.82f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "مرحله فعلی: ${PersianNormalizer.toPersianDigits(currentLevelId)} از ۱۵۰",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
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

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Raised 3D Start Button
            GoldButton3D(
                text = if (uiState.save.completedLevelsCount == 0 && uiState.save.levelProgress.isEmpty()) {
                    stringResource(R.string.btn_start_game)
                } else {
                    "شروع بازی • مرحله ${PersianNormalizer.toPersianDigits(currentLevelId)}"
                },
                onClick = onStartGame,
                icon = Icons.Filled.PlayArrow,
                height = 62.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "start_game_button",
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Navigation Feature Grid (Clean, Balanced, Zero Clutter)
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

            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
