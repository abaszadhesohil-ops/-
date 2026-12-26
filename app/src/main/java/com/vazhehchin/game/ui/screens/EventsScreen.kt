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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.vazhehchin.game.domain.*
import com.vazhehchin.game.ui.MainUiState
import com.vazhehchin.game.ui.components.*

fun holidayIconForKey(key: String): ImageVector = when (key) {
    "spring" -> Icons.Filled.LocalFlorist
    "flame" -> Icons.Filled.LocalFireDepartment
    "book" -> Icons.Filled.MenuBook
    "sun" -> Icons.Filled.WbSunny
    "moon" -> Icons.Filled.NightsStay
    "spark" -> Icons.Filled.AutoAwesome
    "star" -> Icons.Filled.Star
    "crescent" -> Icons.Filled.DarkMode
    "crown" -> Icons.Filled.WorkspacePremium
    else -> Icons.Filled.Celebration
}

@Composable
fun EventsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onOpenShop: () -> Unit,
    onClaimEventGift: () -> Unit,
    onStartDailyChallenge: () -> Unit,
    onSelectPreviewEvent: (String?) -> Unit,
) {
    val active = uiState.activeEvent
    val (gy, gm, gd) = uiState.todayGregorian
    val jalaliToday = remember(gy, gm, gd) { IranianCalendar.gregorianToJalali(gy, gm, gd) }
    val upcoming = remember(gy, gm, gd) { IranianEventsCatalog.upcomingEvents(gy, gm, gd) }
    val canClaimGift = uiState.canClaimActiveEventGift
    val isPreviewMode = active?.isPreview == true

    val monthNames = remember {
        listOf(
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
        )
    }
    val jalaliLabel = "${PersianNormalizer.toPersianDigits(jalaliToday.day)} ${monthNames.getOrElse(jalaliToday.month - 1) { "" }} ${PersianNormalizer.toPersianDigits(jalaliToday.year)}"

    FantasyBackground(backgroundId = uiState.save.equipped.backgroundId, scrimAlpha = 0.32f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            LuxuryTopBar(
                title = "رویدادها و جشن‌ها",
                coins = uiState.save.coins,
                onBack = onBack,
                onCoinClick = onOpenShop,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Today's Jalali Date + Auto Theme Notice
                item {
                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "امروز: $jalaliLabel",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isPreviewMode) WalnutWarm else SageDark,
                                    border = BorderStroke(1.dp, if (isPreviewMode) AmberGlow else SageBright),
                                ) {
                                    Text(
                                        text = if (isPreviewMode) "پیش‌نمایش" else "تشخیص خودکار",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isPreviewMode) AmberGlow else SageBright,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = "در هر عید یا مناسبت ملی و مذهبی ایران، رابط کاربری بازی به‌صورت خودکار به رنگ و فضای همان جشن درمی‌آید و پس از پایان روز رویداد، به حالت کلاسیک زغالی و طلایی برمی‌گردد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WarmSand,
                            )
                            if (isPreviewMode) {
                                WalnutButton3D(
                                    text = "بازگشت به تاریخ واقعی گوشی",
                                    onClick = { onSelectPreviewEvent(null) },
                                    icon = Icons.Filled.Restore,
                                    highlightBorder = true,
                                    height = 44.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "exit_event_preview_button",
                                )
                            }
                        }
                    }
                }

                // Active Event Showcase Card
                if (active != null) {
                    item {
                        val pal = active.event.palette
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = pal.secondaryDark.copy(alpha = 0.94f),
                            border = BorderStroke(1.8.dp, pal.accentBright),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(Brush.radialGradient(listOf(pal.accentBright, pal.accentDeep)))
                                        .border(2.dp, WarmIvory.copy(alpha = 0.8f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = holidayIconForKey(active.event.iconKey),
                                        contentDescription = null,
                                        tint = CharcoalDeep,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                                Text(
                                    text = active.event.title,
                                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp),
                                    color = pal.accentBright,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = active.event.greeting,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WarmIvory,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = active.event.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand,
                                    textAlign = TextAlign.Center,
                                )
                                if (!isPreviewMode) {
                                    Text(
                                        text = "${PersianNormalizer.toPersianDigits(active.daysRemaining)} روز تا پایان این رویداد",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = pal.secondaryBright,
                                    )
                                    GoldButton3D(
                                        text = if (canClaimGift) {
                                            "دریافت عیدی ویژه (+${PersianNormalizer.toPersianDigits(active.event.rewardCoins)} سکه)"
                                        } else {
                                            "عیدی این رویداد دریافت شده"
                                        },
                                        onClick = onClaimEventGift,
                                        enabled = canClaimGift,
                                        icon = if (canClaimGift) Icons.Filled.CardGiftcard else Icons.Filled.CheckCircle,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "claim_event_gift_button",
                                    )
                                }
                            }
                        }
                    }
                }

                // Daily Featured Word Challenge Card
                item {
                    val challengeDone = !uiState.canClaimDailyChallenge
                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (challengeDone) SagePrimary.copy(alpha = 0.6f) else GoldBright,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (challengeDone) SageDark else WalnutWarm)
                                    .border(1.5.dp, if (challengeDone) SageBright else GoldBright, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (challengeDone) Icons.Filled.CheckCircle else Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = if (challengeDone) SageBright else GoldBright,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "چالش روزانه ویژه",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = GoldBright,
                                )
                                Text(
                                    text = if (challengeDone) {
                                        "چالش امروز تکمیل شده! فردا دوباره برگردید."
                                    } else {
                                        "مرحله ${PersianNormalizer.toPersianDigits(uiState.dailyChallengeLevelId)} را حل کنید و +۴۰ سکه پاداش ویژه بگیرید."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand,
                                )
                            }
                            WalnutButton3D(
                                text = if (challengeDone) "انجام شد" else "شروع",
                                onClick = onStartDailyChallenge,
                                highlightBorder = !challengeDone,
                                height = 44.dp,
                                modifier = Modifier.width(86.dp),
                                testTag = "start_daily_challenge_button",
                            )
                        }
                    }
                }

                // Section Title: Iranian Calendar Events & Optional Preview
                item {
                    Text(
                        text = "تقویم جشن‌ها و مناسبت‌های ایران (با امکان پیش‌نمایش تم)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WarmIvory,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                items(upcoming, key = { it.event.id }) { item ->
                    val ev = item.event
                    val selectedPreview = uiState.save.previewEventId == ev.id
                    LuxuryCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = when {
                            selectedPreview || item.isActiveNow -> ev.palette.accentBright
                            else -> BronzeBorder.copy(alpha = 0.6f)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ev.palette.secondaryDark)
                                    .border(1.5.dp, ev.palette.accentBright, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = holidayIconForKey(ev.iconKey),
                                    contentDescription = null,
                                    tint = ev.palette.accentBright,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ev.palette.accentBright,
                                )
                                Text(
                                    text = "${ev.dateLabel} • عیدی: ${PersianNormalizer.toPersianDigits(ev.rewardCoins)} سکه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmSand,
                                )
                                Text(
                                    text = if (item.isActiveNow) "هم‌اکنون فعال است!" else "${PersianNormalizer.toPersianDigits(item.daysUntil)} روز مانده",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (item.isActiveNow) SageBright else WarmIvory.copy(alpha = 0.72f),
                                )
                            }
                            WalnutButton3D(
                                text = if (selectedPreview) "لغو" else "پیش‌نمایش",
                                onClick = {
                                    onSelectPreviewEvent(if (selectedPreview) null else ev.id)
                                },
                                highlightBorder = selectedPreview,
                                height = 42.dp,
                                modifier = Modifier.width(92.dp),
                                testTag = "preview_event_${ev.id}",
                            )
                        }
                    }
                }
            }
        }
    }
}
