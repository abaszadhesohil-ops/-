package com.vazhehchin.game.domain

import androidx.compose.ui.graphics.Color
import java.util.Calendar
import kotlin.math.floor

enum class HolidayCalendarType { JALALI, ISLAMIC }

/** Subtle GPU-accelerated ambient visual motif paired automatically with each Iranian holiday. */
enum class HolidayParticleStyle {
    NONE,
    PETALS,         // Nowruz spring blossoms
    EMBERS,         // Chaharshanbe Suri warm amber sparks
    LEAVES,         // Mehregan golden autumn leaves
    RUBY_GLOW,      // Yalda pomegranate/lantern warm sparkles
    STARS_CRESCENT, // Islamic Eids twinkling gold & turquoise stars
    SPARKS,         // Teacher's Day / gentle golden dust
}

/** Musical modal theme automatically applied to the offline Persian sound engine. */
enum class HolidayMusicTheme {
    CLASSIC, // Classic Iranian fantasy Dastgah-inspired calm mood
    NOWRUZ,  // Joyful bright spring Mahour-inspired mood
    YALDA,   // Cozy warm twilight Esfahan-inspired mood
    EID,     // Celebratory radiant Shur/Hijaz-inspired mood
}

data class JalaliDate(val year: Int, val month: Int, val day: Int)
data class IslamicDate(val year: Int, val month: Int, val day: Int)

data class IranianEventThemePalette(
    val accentBright: Color,
    val accentPrimary: Color,
    val accentDeep: Color,
    val secondaryBright: Color,
    val secondaryDark: Color,
    val scrimTint: Color,
    val particlePrimary: Color = accentBright,
    val particleSecondary: Color = secondaryBright,
)

data class IranianEventDef(
    val id: String,
    val title: String,
    val greeting: String,
    val description: String,
    val dateLabel: String,
    val calendarType: HolidayCalendarType,
    val month: Int,
    val startDay: Int,
    val endDay: Int,
    val rewardCoins: Int,
    val iconKey: String,
    val backgroundId: String? = null,
    val particleStyle: HolidayParticleStyle = HolidayParticleStyle.SPARKS,
    val musicTheme: HolidayMusicTheme = HolidayMusicTheme.CLASSIC,
    val palette: IranianEventThemePalette,
)

data class ActiveEventStatus(
    val event: IranianEventDef,
    val eventYearKey: String,
    val isPreview: Boolean,
    val daysRemaining: Int,
)

data class UpcomingEventItem(
    val event: IranianEventDef,
    val isActiveNow: Boolean,
    val daysUntil: Int,
)

/**
 * Pure Kotlin offline Iranian Solar Hijri (Jalali) & Lunar Hijri (Islamic) calendar engine.
 * Works identically across Android API 24+ and JVM unit tests with zero internet required.
 *
 * Features:
 * - Automatic activation on official Iranian holidays (Nowruz, Chaharshanbe Suri, Yalda,
 *   Mehregan, Teacher's Day, Eid al-Fitr, Eid al-Qorban, Eid al-Ghadir, Mab'ath, Nimeh Sha'ban,
 *   Milad al-Nabi).
 * - Automatic revert to classic Vazheh Chin theme immediately after the holiday window ends.
 * - Configurable lunarDayOffset for exact official Iranian crescent-sighting adjustment (±1 day).
 */
object IranianCalendar {

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var jy: Int
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    /**
     * Standard arithmetic/tabular Islamic calendar conversion (offline, zero network).
     * Supports optional [lunarDayOffset] (±1 day) to align with official Iranian sighting announcements.
     */
    fun gregorianToIslamic(gy: Int, gm: Int, gd: Int, lunarDayOffset: Int = 0): IslamicDate {
        val jd = gregorianToJdn(gy, gm, gd) + lunarDayOffset.toLong()
        val l0 = jd - 1948440 + 10632
        val n = ((l0 - 1) / 10631)
        var l = l0 - 10631 * n + 354
        val j = (((10985 - l) / 5316) * ((50 * l) / 17719)) + ((l / 5670) * ((43 * l) / 15238))
        l = l - (((30 - j) / 15) * ((17719 * j) / 50)) - ((j / 16) * ((15238 * j) / 43)) + 29
        val month = ((24 * l) / 709)
        val day = l - ((709 * month) / 24)
        val year = 30 * n + j - 30
        return IslamicDate(year.toInt(), month.toInt(), day.toInt())
    }

    private fun gregorianToJdn(y: Int, m: Int, d: Int): Long {
        val a = floor((14 - m) / 12.0).toLong()
        val yy = y + 4800L - a
        val mm = m + 12L * a - 3L
        return d + floor((153 * mm + 2) / 5.0).toLong() + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045
    }

    fun todayGregorian(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance()
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun addDays(gy: Int, gm: Int, gd: Int, offsetDays: Int): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            add(Calendar.DAY_OF_MONTH, offsetDays)
        }
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }
}

object IranianEventsCatalog {

    /**
     * Global official Iranian lunar sighting adjustment (typically 0 or -1).
     * Can be adjusted cleanly in future app updates without touching any UI or storage code.
     */
    @Volatile
    var defaultLunarDayOffset: Int = 0

    val events: List<IranianEventDef> = listOf(
        IranianEventDef(
            id = "nowruz",
            title = "جشن نوروز باستانی",
            greeting = "نوروزتان پیروز و سال نو مبارک!",
            description = "با فرارسیدن بهار، حال‌وهوای شکوفه و خورشید نوروزی تمام واژه‌چین را فراگرفته است.",
            dateLabel = "۱ تا ۱۳ فروردین",
            calendarType = HolidayCalendarType.JALALI,
            month = 1,
            startDay = 1,
            endDay = 13,
            rewardCoins = 120,
            iconKey = "spring",
            backgroundId = "bg_nowruz",
            particleStyle = HolidayParticleStyle.PETALS,
            musicTheme = HolidayMusicTheme.NOWRUZ,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFA3F0C2),
                accentPrimary = Color(0xFF5DC489),
                accentDeep = Color(0xFF28734A),
                secondaryBright = Color(0xFFFFE082),
                secondaryDark = Color(0xFF234D38),
                scrimTint = Color(0xFF173626),
                particlePrimary = Color(0xFFFFC1D3),
                particleSecondary = Color(0xFFFFE9A8),
            ),
        ),
        IranianEventDef(
            id = "chaharshanbesuri",
            title = "چهارشنبه‌سوری و پیشواز بهار",
            greeting = "زردی من از تو، سرخی تو از من!",
            description = "نور گرم و شراره‌های طلایی آخرین شب‌های سال در ارتفاعات واژه‌چین.",
            dateLabel = "۲۳ تا ۲۹ اسفند",
            calendarType = HolidayCalendarType.JALALI,
            month = 12,
            startDay = 23,
            endDay = 30,
            rewardCoins = 80,
            iconKey = "flame",
            backgroundId = "bg_yalda",
            particleStyle = HolidayParticleStyle.EMBERS,
            musicTheme = HolidayMusicTheme.NOWRUZ,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFFCA73),
                accentPrimary = Color(0xFFF08B33),
                accentDeep = Color(0xFFA84A12),
                secondaryBright = Color(0xFFFFDF8A),
                secondaryDark = Color(0xFF5C2C14),
                scrimTint = Color(0xFF361A0E),
                particlePrimary = Color(0xFFFFB24D),
                particleSecondary = Color(0xFFFF6E4A),
            ),
        ),
        IranianEventDef(
            id = "teacher_day",
            title = "روز بزرگداشت معلم",
            greeting = "روز معلم و پاسداشت دانایی گرامی باد!",
            description = "به‌مناسبت روز معلم با درخشش فیروزه‌ای و طلای دانایی.",
            dateLabel = "۱۲ اردیبهشت",
            calendarType = HolidayCalendarType.JALALI,
            month = 2,
            startDay = 12,
            endDay = 12,
            rewardCoins = 60,
            iconKey = "book",
            backgroundId = "bg_nowruz",
            particleStyle = HolidayParticleStyle.SPARKS,
            musicTheme = HolidayMusicTheme.CLASSIC,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF8BE2DF),
                accentPrimary = Color(0xFF4FB8B4),
                accentDeep = Color(0xFF22706E),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF214E4C),
                scrimTint = Color(0xFF153435),
                particlePrimary = Color(0xFF8CEBE8),
                particleSecondary = Color(0xFFFFDF8A),
            ),
        ),
        IranianEventDef(
            id = "mehregan",
            title = "جشن مهرگان",
            greeting = "جشن مهر و دوستی بر شما خجسته باد!",
            description = "برگ‌های طلایی پاییزی و شکوه مهر در قله‌های مه‌آلود واژه‌چین.",
            dateLabel = "۱۰ تا ۱۲ مهر",
            calendarType = HolidayCalendarType.JALALI,
            month = 7,
            startDay = 10,
            endDay = 12,
            rewardCoins = 75,
            iconKey = "sun",
            backgroundId = "bg_mountains",
            particleStyle = HolidayParticleStyle.LEAVES,
            musicTheme = HolidayMusicTheme.CLASSIC,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFFCB77),
                accentPrimary = Color(0xFFE09132),
                accentDeep = Color(0xFF995610),
                secondaryBright = Color(0xFFDF926D),
                secondaryDark = Color(0xFF5C391B),
                scrimTint = Color(0xFF382212),
                particlePrimary = Color(0xFFF5A642),
                particleSecondary = Color(0xFFD96B43),
            ),
        ),
        IranianEventDef(
            id = "yalda",
            title = "جشن شب یلدا",
            greeting = "شب یلدا، بلندترین شب پرمهر مبارک!",
            description = "آسمان یاقوتی و فانوس‌های گرم طلایی ویژه بلندترین شب سال.",
            dateLabel = "۲۹ تا ۳۰ آذر",
            calendarType = HolidayCalendarType.JALALI,
            month = 9,
            startDay = 29,
            endDay = 30,
            rewardCoins = 100,
            iconKey = "moon",
            backgroundId = "bg_yalda",
            particleStyle = HolidayParticleStyle.RUBY_GLOW,
            musicTheme = HolidayMusicTheme.YALDA,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFFA3B1),
                accentPrimary = Color(0xFFD6455E),
                accentDeep = Color(0xFF8C1E34),
                secondaryBright = Color(0xFFFFDC80),
                secondaryDark = Color(0xFF5C1E2C),
                scrimTint = Color(0xFF33131B),
                particlePrimary = Color(0xFFFF7A91),
                particleSecondary = Color(0xFFFFD87A),
            ),
        ),
        IranianEventDef(
            id = "mabath",
            title = "عید سعید مبعث",
            greeting = "عید مبعث پیامبر مهربانی‌ها مبارک باد!",
            description = "آسمان فیروزه‌ای و درخشش هلال طلایی در روز بعثت پیامبر اکرم (ص).",
            dateLabel = "۲۷ رجب قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 7,
            startDay = 26,
            endDay = 28,
            rewardCoins = 95,
            iconKey = "spark",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF9EC7FF),
                accentPrimary = Color(0xFF5694E6),
                accentDeep = Color(0xFF225299),
                secondaryBright = Color(0xFFFFDF8A),
                secondaryDark = Color(0xFF1F3B63),
                scrimTint = Color(0xFF122540),
                particlePrimary = Color(0xFFFFE599),
                particleSecondary = Color(0xFF8CD6FF),
            ),
        ),
        IranianEventDef(
            id = "nimeh_shaban",
            title = "جشن نیمه شعبان",
            greeting = "میلاد پرنور نیمه شعبان مبارک باد!",
            description = "چراغانی آسمانی با طیف فیروزه‌ای درخشان و ستاره‌های طلایی.",
            dateLabel = "۱۵ شعبان قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 8,
            startDay = 14,
            endDay = 16,
            rewardCoins = 90,
            iconKey = "star",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFA8E6FF),
                accentPrimary = Color(0xFF4CB5E0),
                accentDeep = Color(0xFF1E6E91),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF1A475C),
                scrimTint = Color(0xFF102D3A),
                particlePrimary = Color(0xFFFFE699),
                particleSecondary = Color(0xFF9EE8FF),
            ),
        ),
        IranianEventDef(
            id = "eid_fitr",
            title = "عید سعید فطر",
            greeting = "عید سعید فطر و بهار معنویت مبارک!",
            description = "تم زمردی و هلال طلایی برای جشن فرخنده پایان ماه رمضان.",
            dateLabel = "۱ تا ۳ شوال قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 10,
            startDay = 1,
            endDay = 3,
            rewardCoins = 110,
            iconKey = "crescent",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF8CF0CC),
                accentPrimary = Color(0xFF3FB890),
                accentDeep = Color(0xFF1B6E53),
                secondaryBright = Color(0xFFFFDC80),
                secondaryDark = Color(0xFF1E5241),
                scrimTint = Color(0xFF123329),
                particlePrimary = Color(0xFFFFE48F),
                particleSecondary = Color(0xFF8CF0CC),
            ),
        ),
        IranianEventDef(
            id = "eid_qorban",
            title = "عید سعید قربان",
            greeting = "عید سعید قربان بر همه هموطنان مبارک!",
            description = "شکوه طلای ناب و سبز یشمی به‌مناسبت عید بزرگ قربان.",
            dateLabel = "۱۰ تا ۱۲ ذی‌الحجه",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 12,
            startDay = 10,
            endDay = 12,
            rewardCoins = 90,
            iconKey = "crescent",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFA3E89C),
                accentPrimary = Color(0xFF5FB858),
                accentDeep = Color(0xFF2D7028),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF274F24),
                scrimTint = Color(0xFF163015),
                particlePrimary = Color(0xFFFFE082),
                particleSecondary = Color(0xFFB3F0AB),
            ),
        ),
        IranianEventDef(
            id = "eid_ghadir",
            title = "عید سعید غدیر خم",
            greeting = "عید بزرگ غدیر خم بر شما مبارک باد!",
            description = "تم فیروزه‌ای سلطنتی و طلای درخشان به افتخار عید غدیر.",
            dateLabel = "۱۸ ذی‌الحجه",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 12,
            startDay = 17,
            endDay = 19,
            rewardCoins = 110,
            iconKey = "crown",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF7BE8E0),
                accentPrimary = Color(0xFF2AB5AB),
                accentDeep = Color(0xFF136B65),
                secondaryBright = Color(0xFFFFDE7A),
                secondaryDark = Color(0xFF164F4B),
                scrimTint = Color(0xFF0E3331),
                particlePrimary = Color(0xFFFFE585),
                particleSecondary = Color(0xFF7BE8E0),
            ),
        ),
        IranianEventDef(
            id = "milad_nabi",
            title = "میلاد پیامبر اکرم (ص)",
            greeting = "هفته وحدت و میلاد پیامبر رحمت مبارک!",
            description = "آرامش سبز و نور طلایی به مناسبت میلاد خجسته پیامبر مهربانی.",
            dateLabel = "۱۷ ربیع‌الاول",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 3,
            startDay = 16,
            endDay = 18,
            rewardCoins = 85,
            iconKey = "spark",
            backgroundId = "bg_eid",
            particleStyle = HolidayParticleStyle.STARS_CRESCENT,
            musicTheme = HolidayMusicTheme.EID,
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF9DE6B8),
                accentPrimary = Color(0xFF4FB076),
                accentDeep = Color(0xFF256940),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF204D33),
                scrimTint = Color(0xFF143020),
                particlePrimary = Color(0xFFFFE599),
                particleSecondary = Color(0xFF9DE6B8),
            ),
        ),
    )

    fun eventById(id: String?): IranianEventDef? = if (id == null) null else events.firstOrNull { it.id == id }

    /**
     * Returns the active official Iranian holiday for a given Gregorian date,
     * or null on ordinary days (automatic revert to classic theme!).
     */
    fun activeEventForDate(
        gy: Int,
        gm: Int,
        gd: Int,
        lunarDayOffset: Int = defaultLunarDayOffset,
    ): ActiveEventStatus? {
        val j = IranianCalendar.gregorianToJalali(gy, gm, gd)
        val i = IranianCalendar.gregorianToIslamic(gy, gm, gd, lunarDayOffset)

        // Prioritize Nowruz visually on days 1..13 Farvardin when overlapping with lunar holidays.
        for (ev in events) {
            when (ev.calendarType) {
                HolidayCalendarType.JALALI -> {
                    if (j.month == ev.month && j.day in ev.startDay..ev.endDay) {
                        val remaining = (ev.endDay - j.day + 1).coerceAtLeast(1)
                        return ActiveEventStatus(
                            event = ev,
                            eventYearKey = "${ev.id}_j${j.year}",
                            isPreview = false,
                            daysRemaining = remaining,
                        )
                    }
                }
                HolidayCalendarType.ISLAMIC -> {
                    if (i.month == ev.month && i.day in ev.startDay..ev.endDay) {
                        val remaining = (ev.endDay - i.day + 1).coerceAtLeast(1)
                        return ActiveEventStatus(
                            event = ev,
                            eventYearKey = "${ev.id}_i${i.year}",
                            isPreview = false,
                            daysRemaining = remaining,
                        )
                    }
                }
            }
        }
        return null
    }

    /**
     * Automatic-only resolver: ignores manual user overrides in production so holidays
     * appear strictly on real calendar dates and automatically revert afterward.
     */
    fun resolveAutoEvent(
        gy: Int,
        gm: Int,
        gd: Int,
        lunarDayOffset: Int = defaultLunarDayOffset,
    ): ActiveEventStatus? = activeEventForDate(gy, gm, gd, lunarDayOffset)

    /**
     * Computes upcoming countdowns across the next 365 days completely offline.
     */
    fun upcomingEvents(gy: Int, gm: Int, gd: Int): List<UpcomingEventItem> {
        val foundDays = mutableMapOf<String, Int>()
        for (offset in 0..365) {
            val (y, m, d) = IranianCalendar.addDays(gy, gm, gd, offset)
            val active = activeEventForDate(y, m, d) ?: continue
            if (active.event.id !in foundDays) {
                foundDays[active.event.id] = offset
            }
            if (foundDays.size == events.size) break
        }
        return events.map { ev ->
            val days = foundDays[ev.id] ?: 365
            UpcomingEventItem(ev, isActiveNow = days == 0, daysUntil = days)
        }.sortedBy { it.daysUntil }
    }
}
