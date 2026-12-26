package com.vazhehchin.game.data

import com.vazhehchin.game.domain.*

object GameCatalogs {

    val economy = EconomyConfig()

    val zones: List<ZoneInfo> = listOf(
        ZoneInfo(0, "مسیر کوهستان", "آغاز سفر در دامنه‌های روشن", 1, 20, "آسان"),
        ZoneInfo(1, "دره آبشار", "زمزمه آب و نسیم واژه‌ها", 21, 40, "متوسط"),
        ZoneInfo(2, "پل باستانی", "گذرگاه سنگی میان صخره‌ها", 41, 60, "سخت"),
        ZoneInfo(3, "صخره‌های بلند", "آزمون هوش در فراز ابرها", 61, 80, "خیلی سخت"),
        ZoneInfo(4, "ارتفاعات مه‌آلود", "قلمرو واژه‌های دیرینه و نغز", 81, 100, "استاد"),
        ZoneInfo(5, "دروازه قلعه", "آستانه چیره‌دستی در ادب پارسی", 101, 120, "چیره‌دست"),
        ZoneInfo(6, "قلعه نهایی", "پادشاهی استادان واژه‌چین", 121, 150, "استاد واژه‌ها"),
    )

    val dailyRewards: List<DailyRewardDef> = listOf(
        DailyRewardDef(1, "روز اول", 25),
        DailyRewardDef(2, "روز دوم", 35),
        DailyRewardDef(3, "روز سوم", 45),
        DailyRewardDef(4, "روز چهارم", 60),
        DailyRewardDef(5, "روز پنجم", 75),
        DailyRewardDef(6, "روز ششم", 90),
        DailyRewardDef(7, "جایزه ویژه روز هفتم", 150, isSpecial = true),
    )

    val missions: List<MissionDef> = listOf(
        MissionDef("m_levels_5", "گام‌های نخست", "۵ مرحله را با موفقیت تکمیل کنید", MissionMetric.LEVELS_COMPLETED, 5, 40),
        MissionDef("m_words_10", "واژه‌ساز جوان", "۱۰ کلمه درست پیدا کنید", MissionMetric.WORDS_FOUND, 10, 30),
        MissionDef("m_bonus_5", "کاشف پنهان", "۵ کلمه مخفی را کشف کنید", MissionMetric.BONUS_WORDS_FOUND, 5, 45),
        MissionDef("m_hint_1", "جوینده راهنما", "یک بار از سیستم راهنمایی استفاده کنید", MissionMetric.HINTS_USED, 1, 20),
        MissionDef("m_no_hint_3", "ذهن روشن", "۳ مرحله را بدون استفاده از راهنما حل کنید", MissionMetric.LEVELS_NO_HINT, 3, 55),
        MissionDef("m_coins_100", "جمع‌آورنده سکه", "در مجموع ۱۰۰ سکه از بازی به دست آورید", MissionMetric.COINS_EARNED_TOTAL, 100, 35),
        MissionDef("m_levels_10", "ماجراجوی کوهستان", "۱۰ مرحله را کامل کنید", MissionMetric.LEVELS_COMPLETED, 10, 60),
        MissionDef("m_words_20", "استاد جستجو", "۲۰ کلمه درست بسازید", MissionMetric.WORDS_FOUND, 20, 50),
        MissionDef("m_daily_3", "وفاداری روزانه", "۳ بار جایزه روزانه دریافت کنید", MissionMetric.DAILY_CLAIMS, 3, 70),
        MissionDef("m_zone_1", "فاتح مسیر", "یک مسیر کامل (۲۰ مرحله) را به پایان برسانید", MissionMetric.ZONES_COMPLETED, 1, 150),
        MissionDef("m_hard_1", "آزمون سخت", "یک مرحله سخت یا استاد را کامل کنید", MissionMetric.HARD_LEVELS_COMPLETED, 1, 80),
        MissionDef("m_stars_5", "درخشش ستاره‌ها", "در ۵ مرحله امتیاز ۳ ستاره بگیرید", MissionMetric.THREE_STAR_LEVELS, 5, 75),
    )

    val achievements: List<AchievementDef> = listOf(
        AchievementDef("a_first_word", "اولین کلمه", "نخستین واژه درست خود را بسازید", AchievementMetric.WORDS_FOUND, 1, 15, "spark"),
        AchievementDef("a_first_level", "اولین مرحله", "مرحله نخست را فتح کنید", AchievementMetric.LEVELS_COMPLETED, 1, 25, "flag"),
        AchievementDef("a_levels_10", "ده گام طلایی", "۱۰ مرحله را تکمیل کنید", AchievementMetric.LEVELS_COMPLETED, 10, 60, "mountain"),
        AchievementDef("a_levels_50", "جهانگرد واژه‌ها", "۵۰ مرحله را پشت سر بگذارید", AchievementMetric.LEVELS_COMPLETED, 50, 150, "compass"),
        AchievementDef("a_levels_100", "اسطوره مسیر", "۱۰۰ مرحله را کامل کنید", AchievementMetric.LEVELS_COMPLETED, 100, 250, "crown"),
        AchievementDef("a_bonus_master", "استاد کلمات مخفی", "۲۵ کلمه مخفی را کشف کنید", AchievementMetric.BONUS_WORDS_FOUND, 25, 120, "eye"),
        AchievementDef("a_no_hint", "بی‌نیاز از راهنما", "۱۰ مرحله را بدون راهنما حل کنید", AchievementMetric.LEVELS_NO_HINT, 10, 100, "bolt"),
        AchievementDef("a_coins_1000", "گنج‌اندوز", "در مجموع ۱۰۰۰ سکه جمع‌آوری کنید", AchievementMetric.COINS_EARNED_TOTAL, 1000, 120, "coin"),
        AchievementDef("a_coins_5000", "خزانه‌دار قلعه", "در مجموع ۵۰۰۰ سکه جمع‌آوری کنید", AchievementMetric.COINS_EARNED_TOTAL, 5000, 300, "vault"),
        AchievementDef("a_zone_1", "فاتح یک سرزمین", "یک منطقه از نقشه را کامل کنید", AchievementMetric.ZONES_COMPLETED, 1, 180, "map"),
        AchievementDef("a_stars_10", "ستاره‌چین", "۱۰ ستاره کسب کنید", AchievementMetric.TOTAL_STARS, 10, 40, "star"),
        AchievementDef("a_stars_50", "آسمان پرستاره", "۵۰ ستاره کسب کنید", AchievementMetric.TOTAL_STARS, 50, 110, "stars"),
        AchievementDef("a_all_150", "تکمیل همه ۱۵۰ مرحله", "تمام ۱۵۰ مرحله بازی را به پایان برسانید", AchievementMetric.ALL_LEVELS_COMPLETED, 150, 500, "castle"),
        AchievementDef("a_secret_hunter", "شکارچی رازها", "۱۰ کلمه مخفی پیدا کنید", AchievementMetric.BONUS_WORDS_FOUND, 10, 55, "key"),
        AchievementDef("a_collector", "کلکسیونر سلطنتی", "۳ آیتم جدید از فروشگاه تهیه کنید", AchievementMetric.SHOP_ITEMS_OWNED, 9, 90, "gem"),
        AchievementDef("a_master_all", "استاد واژه‌چین", "تمام ۱۵۰ مرحله و حداقل ۳۰۰ ستاره بگیرید", AchievementMetric.TOTAL_STARS, 300, 400, "trophy"),
    )

    val shopItems: List<ShopItem> = listOf(
        // Wheel Themes
        ShopItem("wheel_gold", "طلای کهن", "چرخ حروف کلاسیک زغالی و طلایی", ShopCategory.WHEEL_THEME, 0, isDefault = true),
        ShopItem("wheel_emerald", "زمرد دره", "چرخ حروف با هاله سبز ملایم و برنز", ShopCategory.WHEEL_THEME, 180),
        ShopItem("wheel_amber", "کهربای آتشین", "حلقه‌های گرم و درخشان کهربایی", ShopCategory.WHEEL_THEME, 260),
        ShopItem("wheel_turquoise", "فیروزه کاشان", "طرح فیروزه‌ای و طلایی اصیل ایرانی", ShopCategory.WHEEL_THEME, 340),
        ShopItem("wheel_royal", "سلطنتی قلعه", "تم فاخر مخملی با حاشیه طلایی", ShopCategory.WHEEL_THEME, 450),

        // Backgrounds
        ShopItem("bg_mountains", "مسیر کوهستان", "منظره کوهستان و آبشار در غروب طلایی", ShopCategory.BACKGROUND, 0, isDefault = true),
        ShopItem("bg_bridge", "پل باستانی", "پل سنگی با فانوس‌های گرم بر فراز دره", ShopCategory.BACKGROUND, 220),
        ShopItem("bg_castle", "قلعه نهایی", "دژ باشکوه بر فراز ابرهای طلایی", ShopCategory.BACKGROUND, 380),

        // Profile Frames
        ShopItem("frame_bronze", "قاب برنزی", "قاب ساده و اصیل برنزی", ShopCategory.PROFILE_FRAME, 0, isDefault = true),
        ShopItem("frame_gold", "قاب طلایی", "حاشیه درخشان طلای ناب", ShopCategory.PROFILE_FRAME, 150),
        ShopItem("frame_sage", "قاب زمردی", "ترکیب سنگ تیره و سبز زمردی", ShopCategory.PROFILE_FRAME, 220),
        ShopItem("frame_royal", "قاب تاجدار", "قاب افتخارآمیز قلعه نهایی", ShopCategory.PROFILE_FRAME, 360),

        // Avatars
        ShopItem("avatar_falcon", "شاهین کوهستان", "نشان هوش و تیزبینی در آسمان", ShopCategory.AVATAR, 0, isDefault = true),
        ShopItem("avatar_owl", "جغد دانا", "نماد خرد و واژه‌شناسی", ShopCategory.AVATAR, 120),
        ShopItem("avatar_lion", "شیر دژ", "نماد شجاعت و ایستادگی", ShopCategory.AVATAR, 180),
        ShopItem("avatar_simorgh", "سیمرغ افسانه", "پرنده افسانه‌ای سرزمین واژه‌ها", ShopCategory.AVATAR, 320),
        ShopItem("avatar_crown", "تاجدار قلعه", "نشان قهرمان بزرگ", ShopCategory.AVATAR, 400),

        // Badges
        ShopItem("badge_traveler", "مسافر", "آغازگر سفر واژه‌چین", ShopCategory.BADGE, 0, isDefault = true),
        ShopItem("badge_sage", "فرزانه", "نشان دقت در یافتن کلمات", ShopCategory.BADGE, 140),
        ShopItem("badge_lantern", "فانوس‌دار", "نشان روشنگری و پشتکار", ShopCategory.BADGE, 210),
        ShopItem("badge_legend", "افسانه", "نشان ویژه استادان بزرگ", ShopCategory.BADGE, 350),

        // Word Complete Effects
        ShopItem("fx_spark", "جرقه طلایی", "درخشش ملایم و سریع هنگام یافتن کلمه", ShopCategory.WORD_EFFECT, 0, isDefault = true),
        ShopItem("fx_emerald", "موج زمردی", "بازتاب سبز لطیف و آرامش‌بخش", ShopCategory.WORD_EFFECT, 160),
        ShopItem("fx_sunburst", "پرتو خورشید", "انفجار نور طلایی روی خانه کلمه", ShopCategory.WORD_EFFECT, 280),
    )

    val chests: List<TreasureChestDef> = listOf(
        TreasureChestDef(10, "صندوق دهم", 60, null, "۶۰ سکه طلا"),
        TreasureChestDef(20, "صندوق بیستم", 80, null, "۸۰ سکه طلا"),
        TreasureChestDef(30, "صندوق پایان کوهستان", 120, "frame_gold", "۱۲۰ سکه + قاب طلایی"),
        TreasureChestDef(40, "صندوق چهلم", 90, null, "۹۰ سکه طلا"),
        TreasureChestDef(50, "صندوق پنجاهم", 110, null, "۱۱۰ سکه طلا"),
        TreasureChestDef(60, "صندوق دره آبشار", 140, "wheel_emerald", "۱۴۰ سکه + تم زمرد دره"),
        TreasureChestDef(70, "صندوق هفتادم", 110, null, "۱۱۰ سکه طلا"),
        TreasureChestDef(80, "صندوق هشتادم", 125, null, "۱۲۵ سکه طلا"),
        TreasureChestDef(90, "صندوق پل باستانی", 160, "bg_bridge", "۱۶۰ سکه + پس‌زمینه پل باستانی"),
        TreasureChestDef(100, "صندوق صدم", 180, "badge_lantern", "۱۸۰ سکه + نشان فانوس‌دار"),
        TreasureChestDef(110, "صندوق صد و دهم", 130, null, "۱۳۰ سکه طلا"),
        TreasureChestDef(120, "صندوق ارتفاعات", 200, "frame_sage", "۲۰۰ سکه + قاب زمردی"),
        TreasureChestDef(130, "صندوق صد و سیم", 150, null, "۱۵۰ سکه طلا"),
        TreasureChestDef(140, "صندوق صد و چهلم", 180, null, "۱۸۰ سکه طلا"),
        TreasureChestDef(150, "صندوق سلطنتی قلعه", 350, "bg_castle", "۳۵۰ سکه + پس‌زمینه قلعه نهایی"),
    )

    fun shopItemById(id: String): ShopItem? = shopItems.find { it.id == id }

    fun zoneForLevel(levelId: Int): ZoneInfo =
        zones.firstOrNull { levelId in it.startLevel..it.endLevel } ?: zones.first()

    fun getMissionCurrentValue(def: MissionDef, state: GameSaveState): Int = when (def.metric) {
        MissionMetric.LEVELS_COMPLETED -> state.completedLevelsCount
        MissionMetric.WORDS_FOUND -> state.stats.totalWordsFound
        MissionMetric.BONUS_WORDS_FOUND -> state.stats.totalBonusWordsFound
        MissionMetric.HINTS_USED -> state.stats.totalHintsUsed
        MissionMetric.LEVELS_NO_HINT -> state.stats.levelsCompletedNoHint
        MissionMetric.COINS_EARNED_TOTAL -> state.stats.totalCoinsEarned
        MissionMetric.DAILY_CLAIMS -> state.daily.totalClaims
        MissionMetric.ZONES_COMPLETED -> state.completedZonesCount
        MissionMetric.HARD_LEVELS_COMPLETED -> state.stats.hardLevelsCompleted
        MissionMetric.THREE_STAR_LEVELS -> state.threeStarLevelsCount
    }

    fun getAchievementCurrentValue(def: AchievementDef, state: GameSaveState): Int = when (def.metric) {
        AchievementMetric.WORDS_FOUND -> state.stats.totalWordsFound
        AchievementMetric.LEVELS_COMPLETED -> state.completedLevelsCount
        AchievementMetric.BONUS_WORDS_FOUND -> state.stats.totalBonusWordsFound
        AchievementMetric.LEVELS_NO_HINT -> state.stats.levelsCompletedNoHint
        AchievementMetric.COINS_EARNED_TOTAL -> state.stats.totalCoinsEarned
        AchievementMetric.ZONES_COMPLETED -> state.completedZonesCount
        AchievementMetric.TOTAL_STARS -> state.totalStars
        AchievementMetric.ALL_LEVELS_COMPLETED -> state.completedLevelsCount
        AchievementMetric.SHOP_ITEMS_OWNED -> state.ownedItemIds.size
    }
}
