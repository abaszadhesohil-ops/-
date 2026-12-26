package com.vazhehchin.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

@Composable
fun DailyRewardsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onClaimDaily: () -> Unit,
) {
    val canClaim = uiState.canClaimDailyToday
    val activeDay = GameRules.nextDailyDayNumber(uiState.save, uiState.todayEpochDay)

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.32f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_daily),
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = GoldPrimary.copy(alpha = 0.8f),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CardGiftcard,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(38.dp),
                            )
                            Text(
                                text = "تقویم هفت‌روزه جوایز ثابت",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = GoldBright,
                            )
                            Text(
                                text = "هر روز یک پاداش مشخص دریافت کنید. در صورت غیبت، پیشرفت مراحل شما هرگز حذف نمی‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmSand,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                // Grid of Days 1-6 + Featured Day 7
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (row in 0..1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (col in 0..2) {
                                    val dayNum = row * 3 + col + 1
                                    val def = GameCatalogs.dailyRewards.first { it.day == dayNum }
                                    val claimedThis = when {
                                        canClaim -> dayNum < activeDay
                                        else -> dayNum <= uiState.save.daily.streakDay
                                    }
                                    val isTodayTarget = canClaim && dayNum == activeDay
                                    DailyDayCard(
                                        def = def,
                                        claimed = claimedThis,
                                        isToday = isTodayTarget,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        // Day 7 Special Card
                        val day7 = GameCatalogs.dailyRewards.last()
                        val claimed7 = !canClaim && uiState.save.daily.streakDay == 7
                        val isToday7 = canClaim && activeDay == 7
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isToday7) WalnutWarm else CharcoalCard.copy(alpha = 0.94f),
                            border = BorderStroke(
                                width = if (isToday7) 2.dp else 1.2.dp,
                                color = if (claimed7) SageBright else GoldBright,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(GoldBright, GoldDeep))),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = null,
                                            tint = CharcoalDeep,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = day7.title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = GoldBright,
                                        )
                                        Text(
                                            text = if (claimed7) "دریافت شده" else "پاداش ویژه هفته",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (claimed7) SageBright else WarmSand,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldBright, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = PersianNormalizer.toPersianDigits(day7.rewardCoins),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = WarmIvory,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    GoldButton3D(
                        text = if (canClaim) "دریافت جایزه روز ${PersianNormalizer.toPersianDigits(activeDay)}" else "جایزه امروز دریافت شده است",
                        onClick = onClaimDaily,
                        enabled = canClaim,
                        icon = if (canClaim) Icons.Filled.CardGiftcard else Icons.Filled.CheckCircle,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "claim_daily_button",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "مجموع دفعات دریافت: ${PersianNormalizer.toPersianDigits(uiState.save.daily.totalClaims)} روز",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmSand,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyDayCard(
    def: DailyRewardDef,
    claimed: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            isToday -> WalnutWarm
            claimed -> SageDark.copy(alpha = 0.65f)
            else -> CharcoalCard.copy(alpha = 0.9f)
        },
        border = BorderStroke(
            width = if (isToday) 2.dp else 1.dp,
            color = when {
                isToday -> GoldBright
                claimed -> SageBright.copy(alpha = 0.8f)
                else -> BronzeBorder.copy(alpha = 0.7f)
            },
        ),
        modifier = modifier.heightIn(min = 104.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Text(
                text = def.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isToday) GoldBright else WarmSand,
                maxLines = 1,
            )
            Icon(
                imageVector = if (claimed) Icons.Filled.CheckCircle else Icons.Filled.MonetizationOn,
                contentDescription = null,
                tint = if (claimed) SageBright else GoldBright,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = "${PersianNormalizer.toPersianDigits(def.rewardCoins)} سکه",
                style = MaterialTheme.typography.labelLarge,
                color = WarmIvory,
            )
        }
    }
}

@Composable
fun MissionsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onClaimMission: (MissionDef) -> Unit,
) {
    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.32f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_missions),
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(GameCatalogs.missions, key = { it.id }) { def ->
                    val current = GameCatalogs.getMissionCurrentValue(def, uiState.save).coerceAtMost(def.target)
                    val claimed = def.id in uiState.save.claimedMissionIds
                    val completed = current >= def.target

                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = when {
                            claimed -> SagePrimary.copy(alpha = 0.55f)
                            completed -> GoldBright
                            else -> BronzeBorder.copy(alpha = 0.7f)
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = def.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (completed && !claimed) GoldBright else WarmIvory,
                                    )
                                    Text(
                                        text = def.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmSand,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CharcoalDeep,
                                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.8f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldBright, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = PersianNormalizer.toPersianDigits(def.rewardCoins),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = GoldBright,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { (current.toFloat() / def.target).coerceIn(0f, 1f) },
                                    color = if (completed) SageBright else GoldPrimary,
                                    trackColor = CharcoalDeep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                                Text(
                                    text = "${PersianNormalizer.toPersianDigits(current)} / ${PersianNormalizer.toPersianDigits(def.target)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarmSand,
                                )
                            }

                            if (claimed) {
                                Text(
                                    text = "✓ جایزه دریافت شده",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SageBright,
                                )
                            } else if (completed) {
                                GoldButton3D(
                                    text = "دریافت جایزه",
                                    onClick = { onClaimMission(def) },
                                    height = 46.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "claim_mission_${def.id}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun achievementIcon(key: String): ImageVector = when (key) {
    "spark" -> Icons.Filled.AutoAwesome
    "flag" -> Icons.Filled.Flag
    "mountain" -> Icons.Filled.Landscape
    "compass" -> Icons.Filled.Explore
    "crown" -> Icons.Filled.WorkspacePremium
    "eye" -> Icons.Filled.Visibility
    "bolt" -> Icons.Filled.Bolt
    "coin" -> Icons.Filled.MonetizationOn
    "vault" -> Icons.Filled.Savings
    "map" -> Icons.Filled.Map
    "star", "stars" -> Icons.Filled.Star
    "castle" -> Icons.Filled.Castle
    "key" -> Icons.Filled.Key
    "gem" -> Icons.Filled.Diamond
    else -> Icons.Filled.EmojiEvents
}

@Composable
fun AchievementsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onClaimAchievement: (AchievementDef) -> Unit,
) {
    val unlockedCount = GameCatalogs.achievements.count {
        GameCatalogs.getAchievementCurrentValue(it, uiState.save) >= it.target
    }

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.32f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_achievements),
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            Text(
                text = "بازشده: ${PersianNormalizer.toPersianDigits(unlockedCount)} از ${PersianNormalizer.toPersianDigits(GameCatalogs.achievements.size)}",
                style = MaterialTheme.typography.titleSmall,
                color = WarmSand,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(GameCatalogs.achievements, key = { it.id }) { def ->
                    val current = GameCatalogs.getAchievementCurrentValue(def, uiState.save).coerceAtMost(def.target)
                    val claimed = def.id in uiState.save.claimedAchievementIds
                    val completed = current >= def.target

                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = when {
                            claimed -> SagePrimary.copy(alpha = 0.65f)
                            completed -> GoldBright
                            else -> BronzeBorder.copy(alpha = 0.6f)
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (completed) Brush.radialGradient(listOf(GoldBright, GoldDeep))
                                            else Brush.radialGradient(listOf(CharcoalCardHigh, CharcoalDeep))
                                        )
                                        .border(1.5.dp, if (completed) WarmIvory else BronzeBorder, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = achievementIcon(def.iconKey),
                                        contentDescription = null,
                                        tint = if (completed) CharcoalDeep else LockedText,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = def.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                        ),
                                        color = if (completed) GoldBright else WarmIvory,
                                    )
                                    Text(
                                        text = def.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmSand,
                                    )
                                }
                                Text(
                                    text = "+${PersianNormalizer.toPersianDigits(def.rewardCoins)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = GoldBright,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { (current.toFloat() / def.target).coerceIn(0f, 1f) },
                                    color = if (completed) SageBright else GoldPrimary,
                                    trackColor = CharcoalDeep,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                                Text(
                                    text = "${PersianNormalizer.toPersianDigits(current)} / ${PersianNormalizer.toPersianDigits(def.target)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmSand,
                                )
                            }

                            if (claimed) {
                                Text(
                                    text = "✓ پاداش دریافت شده",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SageBright,
                                )
                            } else if (completed) {
                                GoldButton3D(
                                    text = "دریافت پاداش",
                                    onClick = { onClaimAchievement(def) },
                                    height = 46.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "claim_achievement_${def.id}",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
