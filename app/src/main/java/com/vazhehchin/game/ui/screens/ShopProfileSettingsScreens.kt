package com.vazhehchin.game.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.*
import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.store.CoinStoreCatalog
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*
import com.vazhehchin.game.update.AppUpdateManager
import com.vazhehchin.game.update.UpdateCheckResult

@Composable
fun ShopScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onBuyOrEquip: (ShopItem) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(ShopCategory.WHEEL_THEME) }
    val itemsInCat = remember(selectedCategory) {
        GameCatalogs.shopItems.filter { it.category == selectedCategory }
    }

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.34f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_shop),
                coins = uiState.save.coins,
                onBack = onBack,
            )

            Text(
                text = "تمام آیتم‌های فروشگاه تزئینی هستند و تنها با سکه‌های به دست‌آمده از بازی تهیه می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = WarmSand,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )

            // Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShopCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                text = cat.titleFa,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldPrimary,
                            selectedLabelColor = CharcoalDeep,
                            containerColor = CharcoalCard.copy(alpha = 0.9f),
                            labelColor = WarmIvory,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = BronzeBorder,
                            selectedBorderColor = WarmIvory,
                        ),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "future_coin_packs_section") {
                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        borderColor = TurquoiseMist.copy(alpha = 0.65f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = TurquoiseMist,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "بسته‌های سکه (درگاه پرداخت)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = GoldBright,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = CharcoalDeep,
                                    border = BorderStroke(1.dp, TurquoiseMist.copy(alpha = 0.6f)),
                                ) {
                                    Text(
                                        text = "بزودی",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = TurquoiseMist,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = "زیرساخت خرید امن و تأیید سروری آماده است؛ پس از اتصال درگاه رسمی، بسته‌های زیر فعال خواهند شد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmSand,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CoinStoreCatalog.packs.forEach { pack ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = CharcoalDeep.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, BronzeBorder.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.MonetizationOn,
                                                    contentDescription = null,
                                                    tint = GoldBright,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Column {
                                                    Text(
                                                        text = "${pack.title} • ${PersianNormalizer.toPersianDigits(pack.coins)} سکه",
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                        color = WarmIvory,
                                                    )
                                                    pack.bonusLabel?.let { bonus ->
                                                        Text(
                                                            text = bonus,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = SageBright,
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = pack.displayPriceToman,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = WarmSand,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                items(itemsInCat, key = { it.id }) { item ->
                    val owned = item.id in uiState.save.ownedItemIds
                    val equipped = isItemEquipped(uiState.save.equipped, item)
                    val canAfford = uiState.save.coins >= item.priceCoins

                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = when {
                            equipped -> SageBright
                            owned -> GoldPrimary.copy(alpha = 0.7f)
                            else -> BronzeBorder.copy(alpha = 0.7f)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ShopItemPreviewSwatch(item = item)

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (equipped) SageBright else GoldBright,
                                )
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand,
                                )
                                if (!owned) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = GoldBright, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "${PersianNormalizer.toPersianDigits(item.priceCoins)} سکه",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (canAfford) GoldBright else CrimsonSoft,
                                        )
                                    }
                                }
                            }

                            when {
                                equipped -> {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SageDark,
                                        border = BorderStroke(1.dp, SageBright),
                                    ) {
                                        Text(
                                            text = "فعال",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = SageBright,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                                owned -> {
                                    WalnutButton3D(
                                        text = "انتخاب",
                                        onClick = { onBuyOrEquip(item) },
                                        height = 44.dp,
                                        highlightBorder = true,
                                        modifier = Modifier.width(88.dp),
                                        testTag = "shop_equip_${item.id}",
                                    )
                                }
                                else -> {
                                    GoldButton3D(
                                        text = "خرید",
                                        onClick = { onBuyOrEquip(item) },
                                        enabled = canAfford,
                                        height = 44.dp,
                                        modifier = Modifier.width(88.dp),
                                        testTag = "shop_buy_${item.id}",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isItemEquipped(eq: EquippedItems, item: ShopItem): Boolean = when (item.category) {
    ShopCategory.WHEEL_THEME -> eq.wheelThemeId == item.id
    ShopCategory.BACKGROUND -> eq.backgroundId == item.id
    ShopCategory.PROFILE_FRAME -> eq.profileFrameId == item.id
    ShopCategory.AVATAR -> eq.avatarId == item.id
    ShopCategory.BADGE -> eq.badgeId == item.id
    ShopCategory.WORD_EFFECT -> eq.wordEffectId == item.id
}

@Composable
private fun ShopItemPreviewSwatch(item: ShopItem) {
    when (item.category) {
        ShopCategory.BACKGROUND -> {
            val resId = backgroundDrawableForId(item.id)
            val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
            AsyncImage(
                model = resId,
                contentDescription = item.name,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.5.dp, GoldPrimary, RoundedCornerShape(14.dp)),
            )
        }
        ShopCategory.AVATAR -> {
            AvatarBadgeView(avatarId = item.id, frameId = "frame_gold", size = 56.dp)
        }
        ShopCategory.PROFILE_FRAME -> {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CharcoalDeep)
                    .border(4.dp, frameColorForId(item.id), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = WarmSand, modifier = Modifier.size(26.dp))
            }
        }
        ShopCategory.WHEEL_THEME -> {
            val c = when (item.id) {
                "wheel_emerald" -> SageBright
                "wheel_amber" -> AmberGlow
                "wheel_turquoise" -> TurquoiseMist
                "wheel_royal" -> Color(0xFFC27FB3)
                else -> GoldBright
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(c.copy(alpha = 0.45f), CharcoalDeep)))
                    .border(2.5.dp, c, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.DonutLarge, contentDescription = null, tint = c, modifier = Modifier.size(28.dp))
            }
        }
        ShopCategory.BADGE -> {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(WalnutWarm)
                    .border(1.5.dp, GoldPrimary, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MilitaryTech, contentDescription = null, tint = GoldBright, modifier = Modifier.size(28.dp))
            }
        }
        ShopCategory.WORD_EFFECT -> {
            val fx = when (item.id) {
                "fx_emerald" -> SageBright
                "fx_sunburst" -> AmberGlow
                else -> GoldBright
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.radialGradient(listOf(fx.copy(alpha = 0.5f), CharcoalDeep)))
                    .border(1.5.dp, fx, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = fx, modifier = Modifier.size(28.dp))
            }
        }
    }
}

@Composable
fun ProfileScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onUpdateName: (String) -> Unit,
) {
    val save = uiState.save
    var showEditName by remember { mutableStateOf(false) }
    val unlockedAchievements = GameCatalogs.achievements.count {
        GameCatalogs.getAchievementCurrentValue(it, save) >= it.target
    }

    FantasyBackground(backgroundId = save.equipped.backgroundId, scrimAlpha = 0.32f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_profile),
                coins = save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero Profile Card
                LuxuryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = GoldPrimary,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AvatarBadgeView(
                            avatarId = save.equipped.avatarId,
                            frameId = save.equipped.profileFrameId,
                            size = 96.dp,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = save.playerName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = GoldBright,
                            )
                            IconButton(
                                onClick = { showEditName = true },
                                modifier = Modifier.testTag("edit_profile_name_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "ویرایش نام",
                                    tint = WarmSand,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = WalnutWarm,
                            border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "${save.playerRankTitle} • نشان ${badgeLabelForId(save.equipped.badgeId)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmIvory,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Stats Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("مراحل تکمیل‌شده", "${PersianNormalizer.toPersianDigits(save.completedLevelsCount)} / ۱۵۰", Icons.Filled.Flag, Modifier.weight(1f))
                    StatTile("کلمات کشف‌شده", PersianNormalizer.toPersianDigits(save.stats.totalWordsFound), Icons.Filled.MenuBook, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("سکه‌ها", PersianNormalizer.toPersianDigits(save.coins), Icons.Filled.MonetizationOn, Modifier.weight(1f))
                    StatTile("ستاره‌های کسب‌شده", PersianNormalizer.toPersianDigits(save.totalStars), Icons.Filled.Star, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("دستاوردهای بازشده", "${PersianNormalizer.toPersianDigits(unlockedAchievements)} / ${PersianNormalizer.toPersianDigits(GameCatalogs.achievements.size)}", Icons.Filled.EmojiEvents, Modifier.weight(1f))
                    StatTile("کلمات مخفی", PersianNormalizer.toPersianDigits(save.stats.totalBonusWordsFound), Icons.Filled.AutoAwesome, Modifier.weight(1f))
                }

                WalnutButton3D(
                    text = "تغییر آواتار، قاب و نشان در فروشگاه",
                    onClick = onOpenShop,
                    icon = Icons.Filled.Storefront,
                    highlightBorder = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showEditName) {
        var draft by remember { mutableStateOf(save.playerName) }
        Dialog(onDismissRequest = { showEditName = false }) {
            LuxuryCard(borderColor = GoldBright, backgroundColor = CharcoalSurface) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "ویرایش نام بازیکن",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldBright,
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 20) draft = it },
                        singleLine = true,
                        label = { Text("نام نمایشی") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldBright,
                            unfocusedBorderColor = BronzeBorder,
                            focusedTextColor = WarmIvory,
                            unfocusedTextColor = WarmIvory,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WalnutButton3D(
                            text = "لغو",
                            onClick = { showEditName = false },
                            modifier = Modifier.weight(1f),
                        )
                        GoldButton3D(
                            text = "ذخیره",
                            onClick = {
                                onUpdateName(draft)
                                showEditName = false
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "save_profile_name_button",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    LuxuryCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = GoldBright, modifier = Modifier.size(24.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = WarmIvory,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmSand,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onChangeTextScale: (Float) -> Unit,
    onToggleReducedAnimations: (Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onExportBackupCode: () -> String,
    onImportBackupCode: (String) -> Boolean,
    onCheckForUpdates: () -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenDaily: () -> Unit = {},
    onOpenMissions: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
) {
    val settings = uiState.save.settings
    val clipboard = LocalClipboardManager.current
    var resetStep by remember { mutableStateOf(0) } // 0 none, 1 first confirm, 2 final confirm
    var showBackupRestore by remember { mutableStateOf(false) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var backupCopiedHint by remember { mutableStateOf(false) }
    var restoreInput by remember { mutableStateOf("") }

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.34f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = stringResource(R.string.nav_settings),
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Quick-access game rooms card (keeps HomeScreen ultra-clean with strictly 2 buttons!)
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "بخش‌های بازی",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WalnutButton3D(
                                text = "نقشه مراحل",
                                onClick = onOpenMap,
                                icon = Icons.Filled.Map,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_map_button",
                            )
                            WalnutButton3D(
                                text = "فروشگاه",
                                onClick = onOpenShop,
                                icon = Icons.Filled.Storefront,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_shop_button",
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WalnutButton3D(
                                text = "جایزه روزانه",
                                onClick = onOpenDaily,
                                icon = Icons.Filled.CardGiftcard,
                                badgeCount = if (uiState.canClaimDailyToday) 1 else 0,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_daily_button",
                            )
                            WalnutButton3D(
                                text = "پروفایل",
                                onClick = onOpenProfile,
                                icon = Icons.Filled.Person,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_profile_button",
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WalnutButton3D(
                                text = "مأموریت‌ها",
                                onClick = onOpenMissions,
                                icon = Icons.Filled.AssignmentTurnedIn,
                                badgeCount = uiState.claimableMissionsCount,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_missions_button",
                            )
                            WalnutButton3D(
                                text = "دستاوردها",
                                onClick = onOpenAchievements,
                                icon = Icons.Filled.EmojiEvents,
                                badgeCount = uiState.claimableAchievementsCount,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_achievements_button",
                            )
                        }
                    }
                }

                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SettingSwitchRow("موسیقی زمینه", Icons.Filled.MusicNote, settings.musicEnabled, onToggleMusic, "switch_music")
                        HorizontalDivider(color = BronzeBorder.copy(alpha = 0.35f))
                        SettingSwitchRow("افکت‌های صوتی", Icons.Filled.VolumeUp, settings.soundEnabled, onToggleSound, "switch_sound")
                        HorizontalDivider(color = BronzeBorder.copy(alpha = 0.35f))
                        SettingSwitchRow("لرزش لمسی", Icons.Filled.Vibration, settings.vibrationEnabled, onToggleVibration, "switch_vibration")
                        HorizontalDivider(color = BronzeBorder.copy(alpha = 0.35f))
                        SettingSwitchRow("کاهش انیمیشن‌ها", Icons.Filled.Speed, settings.reducedAnimations, onToggleReducedAnimations, "switch_reduced_anim")
                    }
                }

                // Text Size Slider
                LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("اندازه متن", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                            Text(
                                text = "${PersianNormalizer.toPersianDigits((settings.textScale * 100).toInt())}٪",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldBright,
                            )
                        }
                        Slider(
                            value = settings.textScale,
                            onValueChange = onChangeTextScale,
                            valueRange = 0.85f..1.25f,
                            steps = 7,
                            colors = SliderDefaults.colors(
                                thumbColor = GoldBright,
                                activeTrackColor = GoldPrimary,
                                inactiveTrackColor = CharcoalDeep,
                            ),
                            modifier = Modifier.testTag("text_scale_slider"),
                        )
                    }
                }

                // Reset Data (Two-Step Confirmation)
                LuxuryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = CrimsonSoft.copy(alpha = 0.65f),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "مدیریت اطلاعات و محافظت امنیتی",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmIvory,
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (uiState.clockAnomalyDetected) CrimsonSoft.copy(alpha = 0.16f) else SageDark.copy(alpha = 0.5f),
                            border = BorderStroke(
                                1.dp,
                                if (uiState.clockAnomalyDetected) CrimsonSoft else SageBright.copy(alpha = 0.65f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.clockAnomalyDetected) Icons.Filled.Schedule else Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = if (uiState.clockAnomalyDetected) CrimsonSoft else SageBright,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (uiState.clockAnomalyDetected) {
                                        "تغییر ساعت دستگاه تشخیص داده شد؛ جوایز زمان‌دار موقتاً متوقف هستند."
                                    } else {
                                        "ذخیره‌سازی با امضای سخت‌افزاری (VZC3) در برابر دستکاری محافظت می‌شود."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmIvory,
                                )
                            }
                        }
                        Text(
                            text = "تمام پیشرفت‌ها به‌صورت محلی و امن روی گوشی شما ذخیره می‌شوند. کد پشتیبان تنها روی همین دستگاه معتبر است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmSand,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WalnutButton3D(
                                text = if (backupCopiedHint) "کپی شد ✓" else "کپی پشتیبان",
                                onClick = {
                                    clipboard.setText(AnnotatedString(onExportBackupCode()))
                                    backupCopiedHint = true
                                },
                                icon = Icons.Filled.ContentCopy,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "export_backup_button",
                            )
                            WalnutButton3D(
                                text = "بازیابی کد",
                                onClick = {
                                    restoreInput = ""
                                    showBackupRestore = true
                                },
                                icon = Icons.Filled.Restore,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "open_restore_button",
                            )
                        }
                        OutlinedButton(
                            onClick = { showPrivacyPolicy = true },
                            border = BorderStroke(1.dp, BronzeBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmIvory),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("privacy_policy_button"),
                        ) {
                            Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("سیاست حریم خصوصی و اطلاعات نسخه", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = { resetStep = 1 },
                            border = BorderStroke(1.dp, CrimsonSoft),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonSoft),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reset_data_button"),
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("پاک کردن اطلاعات بازی", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // App Update & Version Info
                LuxuryCard(modifier = Modifier.fillMaxWidth(), borderColor = GoldPrimary.copy(alpha = 0.72f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "واژه‌چین — افسانهٔ کلمات فارسی",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldBright,
                        )
                        Text(
                            text = "${stringResource(R.string.version_label)} (بیلد ${PersianNormalizer.toPersianDigits(AppUpdateManager.currentVersionCode())}) • ۱۵۰ مرحله در ۷ مسیر",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmSand,
                            textAlign = TextAlign.Center,
                        )
                        val checking = uiState.updateCheckResult is UpdateCheckResult.Checking
                        GoldButton3D(
                            text = if (checking) "در حال بررسی..." else "بررسی نسخه جدید",
                            onClick = onCheckForUpdates,
                            enabled = !checking,
                            icon = Icons.Filled.SystemUpdate,
                            height = 46.dp,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "check_update_button",
                        )
                    }
                }
            }
        }
    }

    if (showBackupRestore) {
        AlertDialog(
            onDismissRequest = { showBackupRestore = false },
            containerColor = CharcoalSurface,
            title = { Text("بازیابی پیشرفت از کد پشتیبان", color = GoldBright) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "کد پشتیبانی که قبلاً با «کپی پشتیبان» ذخیره کرده‌اید را اینجا وارد کنید:",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmSand,
                    )
                    OutlinedTextField(
                        value = restoreInput,
                        onValueChange = { restoreInput = it },
                        placeholder = { Text("VZC3:...") },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldBright,
                            unfocusedBorderColor = BronzeBorder,
                            focusedTextColor = WarmIvory,
                            unfocusedTextColor = WarmIvory,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onImportBackupCode(restoreInput)) {
                            showBackupRestore = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = CharcoalDeep),
                ) {
                    Text("بازیابی")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupRestore = false }) {
                    Text("انصراف", color = WarmSand)
                }
            },
        )
    }

    if (showPrivacyPolicy) {
        AlertDialog(
            onDismissRequest = { showPrivacyPolicy = false },
            containerColor = CharcoalSurface,
            title = { Text("سیاست حریم خصوصی واژه‌چین", color = GoldBright) },
            text = {
                Text(
                    text = "بازی «واژه‌چین» آفلاین‌محور است و هیچ اطلاعات شخصی، موقعیت مکانی، شماره تماس یا ایمیلی از شما دریافت نمی‌کند. مراحل، سکه‌ها و تنظیمات به‌صورت محلی با امضای امنیتی دستگاه ذخیره می‌شوند. بررسی وجود نسخه جدید تنها در صورت اتصال اینترنت و از طریق HTTPS انجام می‌پذیرد و پس از اتصال درگاه پرداخت رسمی، تمام خریدها صرفاً پس از تأیید سروری اعمال خواهند شد.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmIvory,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyPolicy = false }) {
                    Text("متوجه شدم", color = GoldBright)
                }
            },
        )
    }

    if (resetStep == 1) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            containerColor = CharcoalSurface,
            title = { Text("پاک کردن پیشرفت؟", color = GoldBright) },
            text = { Text("آیا مطمئن هستید که می‌خواهید تمام مراحل، سکه‌ها، آیتم‌ها و دستاوردها پاک شوند؟", color = WarmIvory) },
            confirmButton = {
                TextButton(onClick = { resetStep = 2 }) {
                    Text("بله، ادامه", color = CrimsonSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text("انصراف", color = WarmSand)
                }
            },
        )
    } else if (resetStep == 2) {
        AlertDialog(
            onDismissRequest = { resetStep = 0 },
            containerColor = CharcoalSurface,
            title = { Text("تأیید نهایی", color = CrimsonSoft) },
            text = { Text("این عملیات قابل بازگشت نیست. بازی از مرحله اول و با ۱۰۰ سکه شروع خواهد شد.", color = WarmIvory) },
            confirmButton = {
                Button(
                    onClick = {
                        resetStep = 0
                        onResetProgress()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonSoft, contentColor = WarmIvory),
                ) {
                    Text("تأیید و پاک‌سازی")
                }
            },
            dismissButton = {
                TextButton(onClick = { resetStep = 0 }) {
                    Text("انصراف", color = WarmSand)
                }
            },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = GoldBright, modifier = Modifier.size(22.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = WarmIvory)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CharcoalDeep,
                checkedTrackColor = GoldBright,
                uncheckedThumbColor = WarmSand,
                uncheckedTrackColor = CharcoalDeep,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
