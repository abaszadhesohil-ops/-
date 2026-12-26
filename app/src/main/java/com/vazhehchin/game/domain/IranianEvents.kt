package com.vazhehchin.game.domain

import androidx.compose.ui.graphics.Color
import java.util.Calendar
import kotlin.math.floor

enum class HolidayCalendarType { JALALI, ISLAMIC }

data class JalaliDate(val year: Int, val month: Int, val day: Int)
data class IslamicDate(val year: Int, val month: Int, val day: Int)

data class IranianEventThemePalette(
    val accentBright: Color,
    val accentPrimary: Color,
    val accentDeep: Color,
    val secondaryBright: Color,
    val secondaryDark: Color,
    val scrimTint: Color,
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
    val palette: IranianEventThemePalette,
)

data class ActiveEventStatus(
    val event: IranianEventDef,
    val eventYearKey: String, // e.g., "nowruz_1405" to prevent double claim within the same year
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
     * Note: Lunar sighting can vary by ±1 day depending on official Iranian calendar announcement.
     */
    fun gregorianToIslamic(gy: Int, gm: Int, gd: Int): IslamicDate {
        val jd = gregorianToJdn(gy, gm, gd)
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

    val events: List<IranianEventDef> = listOf(
        IranianEventDef(
            id = "nowruz",
            title = "جشن نوروز باستانی",
            greeting = "نوروزتان پیروز و سال نو مبارک!",
            description = "رنگ و بوی بهار در سراسر واژه‌چین! تا پایان تعطیلات نوروز عیدی ویژه دریافت کنید.",
            dateLabel = "۱ تا ۱۳ فروردین",
            calendarType = HolidayCalendarType.JALALI,
            month = 1,
            startDay = 1,
            endDay = 13,
            rewardCoins = 120,
            iconKey = "spring",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF9BE7B8),
                accentPrimary = Color(0xFF5DC489),
                accentDeep = Color(0xFF2B7A50),
                secondaryBright = Color(0xFFFFDE82),
                secondaryDark = Color(0xFF29563F),
                scrimTint = Color(0xFF1A3A2B),
            ),
        ),
        IranianEventDef(
            id = "chaharshanbesuri",
            title = "چهارشنبه‌سوری و پیشواز بهار",
            greeting = "زردی من از تو، سرخی تو از من!",
            description = "نور و گرمای آتش‌بازی کهن در آستانه سال نو با تم کهربایی و طلایی.",
            dateLabel = "۲۳ تا ۲۹ اسفند",
            calendarType = HolidayCalendarType.JALALI,
            month = 12,
            startDay = 23,
            endDay = 30,
            rewardCoins = 80,
            iconKey = "flame",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFFC16B),
                accentPrimary = Color(0xFFF08B33),
                accentDeep = Color(0xFFA84A12),
                secondaryBright = Color(0xFFFFDF8A),
                secondaryDark = Color(0xFF5C2C14),
                scrimTint = Color(0xFF3A1E10),
            ),
        ),
        IranianEventDef(
            id = "teacher_day",
            title = "روز بزرگداشت معلم",
            greeting = "روز معلم و پاسداشت دانایی گرامی باد!",
            description = "به‌مناسبت روز معلم و استاد مطهری، با تم فیروزه‌ای و طلای دانایی.",
            dateLabel = "۱۲ اردیبهشت",
            calendarType = HolidayCalendarType.JALALI,
            month = 2,
            startDay = 12,
            endDay = 12,
            rewardCoins = 60,
            iconKey = "book",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF8BE2DF),
                accentPrimary = Color(0xFF4FB8B4),
                accentDeep = Color(0xFF22706E),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF235250),
                scrimTint = Color(0xFF163536),
            ),
        ),
        IranianEventDef(
            id = "mehregan",
            title = "جشن مهرگان",
            greeting = "جشن مهر و دوستی بر شما خجسته باد!",
            description = "رنگ‌های گرم پاییزی و شکوه مهر در ارتفاعات مه‌آلود واژه‌چین.",
            dateLabel = "۱۰ تا ۱۲ مهر",
            calendarType = HolidayCalendarType.JALALI,
            month = 7,
            startDay = 10,
            endDay = 12,
            rewardCoins = 75,
            iconKey = "sun",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFFCB77),
                accentPrimary = Color(0xFFE09132),
                accentDeep = Color(0xFF995610),
                secondaryBright = Color(0xFFD98A6C),
                secondaryDark = Color(0xFF5C391B),
                scrimTint = Color(0xFF3A2413),
            ),
        ),
        IranianEventDef(
            id = "yalda",
            title = "جشن شب یلدا",
            greeting = "شب یلدا، بلندترین شب پرمهر مبارک!",
            description = "تم یاقوتی و اناری همراه با گرمای شمع و طلای ویژه طولانی‌ترین شب سال.",
            dateLabel = "۲۹ تا ۳۰ آذر",
            calendarType = HolidayCalendarType.JALALI,
            month = 9,
            startDay = 29,
            endDay = 30,
            rewardCoins = 100,
            iconKey = "moon",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFFF98A6),
                accentPrimary = Color(0xFFD6455E),
                accentDeep = Color(0xFF8C1E34),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF632230),
                scrimTint = Color(0xFF38161E),
            ),
        ),
        IranianEventDef(
            id = "mabath",
            title = "عید سعید مبعث",
            greeting = "عید مبعث پیامبر مهربانی‌ها مبارک باد!",
            description = "نور و شکوه آسمان لاجوردی و طلای درخشان در روز بعثت پیامبر اکرم (ص).",
            dateLabel = "۲۷ رجب قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 7,
            startDay = 26,
            endDay = 28,
            rewardCoins = 95,
            iconKey = "spark",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF9EC7FF),
                accentPrimary = Color(0xFF5694E6),
                accentDeep = Color(0xFF225299),
                secondaryBright = Color(0xFFFFDF8A),
                secondaryDark = Color(0xFF24426D),
                scrimTint = Color(0xFF162945),
            ),
        ),
        IranianEventDef(
            id = "nimeh_shaban",
            title = "جشن نیمه شعبان",
            greeting = "میلاد پرنور نیمه شعبان مبارک باد!",
            description = "چراغانی آسمانی با طیف فیروزه‌ای-نقره‌ای و ستاره‌های طلایی.",
            dateLabel = "۱۵ شعبان قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 8,
            startDay = 14,
            endDay = 16,
            rewardCoins = 90,
            iconKey = "star",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFA8E6FF),
                accentPrimary = Color(0xFF4CB5E0),
                accentDeep = Color(0xFF1E6E91),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF1F5066),
                scrimTint = Color(0xFF153442),
            ),
        ),
        IranianEventDef(
            id = "eid_fitr",
            title = "عید سعید فطر",
            greeting = "عید سعید فطر و بهار معنویت مبارک!",
            description = "تم زمردی روشن و هلال طلایی برای جشن پایان ماه مبارک رمضان.",
            dateLabel = "۱ تا ۳ شوال قمری",
            calendarType = HolidayCalendarType.ISLAMIC,
            month = 10,
            startDay = 1,
            endDay = 3,
            rewardCoins = 110,
            iconKey = "crescent",
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF8CF0CC),
                accentPrimary = Color(0xFF3FB890),
                accentDeep = Color(0xFF1B6E53),
                secondaryBright = Color(0xFFFFDC80),
                secondaryDark = Color(0xFF225745),
                scrimTint = Color(0xFF163A2F),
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
            palette = IranianEventThemePalette(
                accentBright = Color(0xFFA3E89C),
                accentPrimary = Color(0xFF5FB858),
                accentDeep = Color(0xFF2D7028),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF2C5728),
                scrimTint = Color(0xFF1B3819),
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
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF7BE8E0),
                accentPrimary = Color(0xFF2AB5AB),
                accentDeep = Color(0xFF136B65),
                secondaryBright = Color(0xFFFFDE7A),
                secondaryDark = Color(0xFF1B5752),
                scrimTint = Color(0xFF133B38),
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
            palette = IranianEventThemePalette(
                accentBright = Color(0xFF9DE6B8),
                accentPrimary = Color(0xFF4FB076),
                accentDeep = Color(0xFF256940),
                secondaryBright = Color(0xFFF6D379),
                secondaryDark = Color(0xFF255439),
                scrimTint = Color(0xFF183825),
            ),
        ),
    )

    fun eventById(id: String?): IranianEventDef? = if (id == null) null else events.firstOrNull { it.id == id }

    /**
     * Returns the active holiday event for a given Gregorian date, or null on regular days.
     * Automatically returns null once the holiday window finishes so UI cleanly reverts to default!
     */
    fun activeEventForDate(gy: Int, gm: Int, gd: Int): ActiveEventStatus? {
        val j = IranianCalendar.gregorianToJalali(gy, gm, gd)
        val i = IranianCalendar.gregorianToIslamic(gy, gm, gd)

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

    fun resolveDisplayEvent(
        previewEventId: String?,
        gy: Int,
        gm: Int,
        gd: Int,
    ): ActiveEventStatus? {
        if (previewEventId != null) {
            val preview = eventById(previewEventId)
            if (preview != null) {
                return ActiveEventStatus(
                    event = preview,
                    eventYearKey = "${preview.id}_preview",
                    isPreview = true,
                    daysRemaining = 0,
                )
            }
        }
        return activeEventForDate(gy, gm, gd)
    }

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
