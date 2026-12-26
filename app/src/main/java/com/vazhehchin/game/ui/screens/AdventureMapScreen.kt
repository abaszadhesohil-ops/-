package com.vazhehchin.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.GameRules
import com.vazhehchin.game.domain.PersianNormalizer
import com.vazhehchin.game.domain.TreasureChestDef
import com.vazhehchin.game.domain.ZoneInfo
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

@Composable
fun AdventureMapScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onClaimChest: (TreasureChestDef) -> Unit,
    onOpenDaily: () -> Unit = {},
    onOpenMissions: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenEvents: () -> Unit = {},
) {
    var previewChest by remember { mutableStateOf<TreasureChestDef?>(null) }
    val activeZoneDefault = remember(uiState.save.lastPlayedLevel) {
        GameCatalogs.zoneForLevel(uiState.save.lastPlayedLevel).index
    }
    var selectedZoneIndex by remember { mutableStateOf(activeZoneDefault) }
    val zone = GameCatalogs.zones[selectedZoneIndex]
    val zoneBgId = when (selectedZoneIndex) {
        0, 1 -> "bg_mountains"
        2, 3, 4 -> "bg_bridge"
        else -> "bg_castle"
    }

    FantasyBackground(
        backgroundId = zoneBgId,
        scrimAlpha = 0.30f,
        reducedAnim = uiState.save.settings.reducedAnimations,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_map),
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            // Compact secondary hub preserving every game feature cleanly off HomeScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapHubChip("روزانه", Icons.Filled.CardGiftcard, uiState.canClaimDailyToday, onOpenDaily, "hub_daily_chip")
                MapHubChip("مأموریت", Icons.Filled.AssignmentTurnedIn, uiState.claimableMissionsCount > 0, onOpenMissions, "hub_missions_chip")
                MapHubChip("دستاورد", Icons.Filled.EmojiEvents, uiState.claimableAchievementsCount > 0, onOpenAchievements, "hub_achievements_chip")
                MapHubChip("چالش روز", Icons.Filled.Bolt, uiState.canClaimDailyChallenge || uiState.canClaimActiveEventGift, onOpenEvents, "hub_events_chip")
                MapHubChip("فروشگاه", Icons.Filled.Storefront, false, onOpenShop, "hub_shop_chip")
                MapHubChip("پروفایل", Icons.Filled.Person, false, onOpenProfile, "hub_profile_chip")
            }

            // 7 Progressive Paths Selector Strip (Horizontally Scrollable)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GameCatalogs.zones.forEach { z ->
                    val unlocked = GameRules.isLevelUnlocked(uiState.save, z.startLevel)
                    val selected = z.index == selectedZoneIndex
                    Surface(
                        onClick = { selectedZoneIndex = z.index },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            selected -> GoldPrimary
                            unlocked -> CharcoalCard.copy(alpha = 0.88f)
                            else -> LockedStone.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = when {
                                selected -> WarmIvory
                                unlocked -> BronzeBorder
                                else -> LockedText.copy(alpha = 0.35f)
                            },
                        ),
                        modifier = Modifier
                            .widthIn(min = 68.dp)
                            .heightIn(min = 48.dp)
                            .testTag("zone_tab_${z.index}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "مسیر ${PersianNormalizer.toPersianDigits(z.index + 1)}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    selected -> CharcoalDeep
                                    unlocked -> GoldBright
                                    else -> LockedText
                                },
                                maxLines = 1,
                            )
                            Text(
                                text = z.difficultyRange,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = when {
                                    selected -> CharcoalDeep
                                    unlocked -> WarmSand
                                    else -> LockedText
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Zone Header Card
            ZoneSummaryBanner(
                zone = zone,
                completedInZone = (zone.startLevel..zone.endLevel).count {
                    uiState.save.levelProgress[it]?.completed == true
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )

            // Vertical Golden Path of 30 Levels in Selected Zone + Chests Every 10 Levels
            val rows = remember(zone.index) {
                (zone.startLevel..zone.endLevel).toList()
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rows, key = { it }) { levelId ->
                    val unlocked = GameRules.isLevelUnlocked(uiState.save, levelId)
                    val prog = uiState.save.levelProgress[levelId]
                    val completed = prog?.completed == true
                    val stars = prog?.stars ?: 0
                    val isCurrent = levelId == uiState.save.lastPlayedLevel && unlocked

                    // Subtle serpentine golden-path wave
                    val step = (levelId - zone.startLevel) % 4
                    val alignment = when (step) {
                        0 -> Alignment.CenterHorizontally
                        1 -> Alignment.Start
                        2 -> Alignment.CenterHorizontally
                        else -> Alignment.End
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = alignment,
                    ) {
                        // Golden path connector line
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 36.dp)
                                .width(4.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (completed || unlocked) GoldPrimary.copy(alpha = 0.78f)
                                    else LockedStone.copy(alpha = 0.55f)
                                ),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LevelPathNode(
                            levelId = levelId,
                            unlocked = unlocked,
                            completed = completed,
                            isCurrent = isCurrent,
                            stars = stars,
                            onClick = { onSelectLevel(levelId) },
                        )
                    }

                    // Place Treasure Chest every 10 levels!
                    if (levelId % 10 == 0) {
                        val chest = GameCatalogs.chests.firstOrNull { it.levelMilestone == levelId }
                        if (chest != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            ChestMilestoneCard(
                                chest = chest,
                                unlocked = uiState.save.completedLevelsCount >= chest.levelMilestone,
                                claimed = chest.levelMilestone in uiState.save.claimedChestLevels,
                                onClick = { previewChest = chest },
                            )
                        }
                    }
                }
            }
        }
    }

    previewChest?.let { chest ->
        val unlocked = uiState.save.completedLevelsCount >= chest.levelMilestone
        val claimed = chest.levelMilestone in uiState.save.claimedChestLevels
        TreasureChestDialog(
            chest = chest,
            unlocked = unlocked,
            claimed = claimed,
            completedCount = uiState.save.completedLevelsCount,
            onClaim = {
                previewChest = null
                onClaimChest(chest)
            },
            onDismiss = { previewChest = null },
        )
    }
}

@Composable
private fun ZoneSummaryBanner(
    zone: ZoneInfo,
    completedInZone: Int,
    modifier: Modifier = Modifier,
) {
    val totalInZone = (zone.endLevel - zone.startLevel + 1).coerceAtLeast(1)
    LuxuryCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = GoldPrimary.copy(alpha = 0.65f),
        backgroundColor = CharcoalCard.copy(alpha = 0.88f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = zone.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = GoldBright,
                )
                Text(
                    text = "${PersianNormalizer.toPersianDigits(completedInZone)} / ${PersianNormalizer.toPersianDigits(totalInZone)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = SageBright,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${zone.subtitle} • مراحل ${PersianNormalizer.toPersianDigits(zone.startLevel)} تا ${PersianNormalizer.toPersianDigits(zone.endLevel)} (${zone.difficultyRange})",
                style = MaterialTheme.typography.bodySmall,
                color = WarmSand,
            )
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (completedInZone / totalInZone.toFloat()).coerceIn(0f, 1f) },
                color = GoldBright,
                trackColor = CharcoalDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }
    }
}

@Composable
private fun LevelPathNode(
    levelId: Int,
    unlocked: Boolean,
    completed: Boolean,
    isCurrent: Boolean,
    stars: Int,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 12.dp),
    ) {
        val size = if (isCurrent) 72.dp else 62.dp
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    when {
                        completed -> Brush.verticalGradient(listOf(SageBright, SageDark))
                        isCurrent -> Brush.verticalGradient(listOf(GoldBright, GoldPrimary, GoldDeep))
                        unlocked -> Brush.verticalGradient(listOf(WalnutWarm, CharcoalCard))
                        else -> Brush.verticalGradient(listOf(LockedStone, CharcoalDeep))
                    }
                )
                .border(
                    width = if (isCurrent) 3.dp else 1.8.dp,
                    color = when {
                        isCurrent -> WarmIvory
                        completed -> SageBright
                        unlocked -> GoldPrimary
                        else -> LockedText.copy(alpha = 0.5f)
                    },
                    shape = CircleShape,
                )
                .testTag("map_level_$levelId")
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (!unlocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "قفل‌شده",
                    tint = LockedText,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = PersianNormalizer.toPersianDigits(levelId),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isCurrent || completed) CharcoalDeep else WarmIvory,
                    )
                    if (completed) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "تکمیل‌شده",
                            tint = CharcoalDeep,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (s in 1..3) {
                Icon(
                    imageVector = if (s <= stars) Icons.Filled.Star else Icons.Filled.StarOutline,
                    contentDescription = null,
                    tint = if (s <= stars) GoldBright else LockedText.copy(alpha = 0.55f),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun ChestMilestoneCard(
    chest: TreasureChestDef,
    unlocked: Boolean,
    claimed: Boolean,
    onClick: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_treasure_chest) else null
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = when {
            claimed -> CharcoalCard.copy(alpha = 0.72f)
            unlocked -> WalnutWarm.copy(alpha = 0.96f)
            else -> CharcoalCard.copy(alpha = 0.85f)
        },
        border = BorderStroke(
            width = if (unlocked && !claimed) 1.8.dp else 1.dp,
            color = when {
                claimed -> SagePrimary.copy(alpha = 0.6f)
                unlocked -> GoldBright
                else -> BronzeBorder.copy(alpha = 0.6f)
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chest_card_${chest.levelMilestone}"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_treasure_chest,
                contentDescription = stringResource(R.string.cd_chest),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chest.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = GoldBright,
                )
                Text(
                    text = chest.rewardDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmSand,
                )
            }
            Text(
                text = when {
                    claimed -> "دریافت شد"
                    unlocked -> "باز کن!"
                    else -> "مرحله ${PersianNormalizer.toPersianDigits(chest.levelMilestone)}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    claimed -> SageBright
                    unlocked -> GoldBright
                    else -> LockedText
                },
            )
        }
    }
}

@Composable
private fun TreasureChestDialog(
    chest: TreasureChestDef,
    unlocked: Boolean,
    claimed: Boolean,
    completedCount: Int,
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_treasure_chest) else null
    Dialog(onDismissRequest = onDismiss) {
        LuxuryCard(borderColor = GoldBright, backgroundColor = CharcoalSurface.copy(alpha = 0.98f)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_treasure_chest,
                    contentDescription = stringResource(R.string.cd_chest),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(130.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, GoldPrimary, RoundedCornerShape(20.dp)),
                )
                Text(
                    text = chest.title,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
                    color = GoldBright,
                )
                Text(
                    text = "محتویات ثابت صندوق:\n${chest.rewardDescription}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmIvory,
                    textAlign = TextAlign.Center,
                )
                if (!unlocked) {
                    Text(
                        text = "پیشرفت: ${PersianNormalizer.toPersianDigits(completedCount)} از ${PersianNormalizer.toPersianDigits(chest.levelMilestone)} مرحله",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmSand,
                    )
                }
                GoldButton3D(
                    text = when {
                        claimed -> "قبلاً دریافت شده"
                        unlocked -> "دریافت جایزه صندوق"
                        else -> "هنوز قفل است"
                    },
                    onClick = onClaim,
                    enabled = unlocked && !claimed,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = onDismiss) {
                    Text("بستن", color = WarmSand)
                }
            }
        }
    }
}

@Composable
private fun MapHubChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    hasBadge: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = CharcoalCard.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, if (hasBadge) SageBright else BronzeBorder.copy(alpha = 0.72f)),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (hasBadge) SageBright else GoldBright,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = WarmIvory,
                maxLines = 1,
            )
            if (hasBadge) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SageBright),
                )
            }
        }
    }
}

