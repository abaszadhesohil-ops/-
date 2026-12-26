package com.vazhehchin.game.data

/**
 * Curated treasury of authentic classical Persian verses & proverbs
 * (Hafez, Saadi, Ferdowsi, Rumi, Khayyam, Attar, Nezami) for the
 * signature «فانوس حکمت» (Persian Literary Oracle) feature.
 * 100% offline, culturally rich, zero network required.
 */
data class PersianWisdomEntry(
    val id: Int,
    val keyword: String,
    val poet: String,
    val verseLine1: String,
    val verseLine2: String,
    val reflection: String,
)

object PersianWisdomCatalog {

    val entries: List<PersianWisdomEntry> = listOf(
        PersianWisdomEntry(
            id = 1,
            keyword = "دانش",
            poet = "فردوسی",
            verseLine1 = "توانا بود هر که دانا بود",
            verseLine2 = "ز دانش دل پیر برنا بود",
            reflection = "جست‌وجوی واژه‌ها، ذهن را جوان و اندیشه را روشن نگاه می‌دارد.",
        ),
        PersianWisdomEntry(
            id = 2,
            keyword = "امید",
            poet = "حافظ",
            verseLine1 = "یوسف گمگشته باز آید به کنعان غم مخور",
            verseLine2 = "کلبه احزان شود روزی گلستان غم مخور",
            reflection = "هر دشواری و گره‌ای در راه، گشایشی نزدیک در پیش دارد.",
        ),
        PersianWisdomEntry(
            id = 3,
            keyword = "عشق",
            poet = "حافظ",
            verseLine1 = "هرگز نمرد آن که دلش زنده شد به عشق",
            verseLine2 = "ثبت است بر جریده عالم دوام ما",
            reflection = "آنچه از سر مهر و اشتیاق ساخته شود، ماندگار و روشن است.",
        ),
        PersianWisdomEntry(
            id = 4,
            keyword = "سخن",
            poet = "سعدی",
            verseLine1 = "تا مرد سخن نگفته باشد",
            verseLine2 = "عیب و هنرش نهفته باشد",
            reflection = "کلمات آیینه اندیشه‌اند؛ هر واژه زیبا نوری تازه می‌افروزد.",
        ),
        PersianWisdomEntry(
            id = 5,
            keyword = "راه",
            poet = "مولانا",
            verseLine1 = "چو بر گشتی ز خود، گشتی رهرو",
            verseLine2 = "که هر گام تو صد گنج است از نو",
            reflection = "در مسیر یادگیری، صبر و گام‌های پیوسته گنج‌های پنهان را آشکار می‌کند.",
        ),
        PersianWisdomEntry(
            id = 6,
            keyword = "آب",
            poet = "سهراب سپهری",
            verseLine1 = "آب را گل نکنیم",
            verseLine2 = "در فرودست انگار، کفتری می‌خورد آب",
            reflection = "زلالی نگاه و سادگی، زیباترین هدیه‌ای است که به جهان می‌دهیم.",
        ),
        PersianWisdomEntry(
            id = 7,
            keyword = "صبر",
            poet = "حافظ",
            verseLine1 = "صبر و ظفر هر دو دوستان قدیم‌اند",
            verseLine2 = "بر اثر صبر نوبت ظفر آید",
            reflection = "آرامش در فکر کردن، کلید حل سخت‌ترین معماهای زندگی و واژه‌هاست.",
        ),
        PersianWisdomEntry(
            id = 8,
            keyword = "مهر",
            poet = "سعدی",
            verseLine1 = "بنی‌آدم اعضای یکدیگرند",
            verseLine2 = "که در آفرینش ز یک گوهرند",
            reflection = "مهربانی و همدلی، زیباترین پیوند میان دل‌های انسان‌هاست.",
        ),
        PersianWisdomEntry(
            id = 9,
            keyword = "نور",
            poet = "مولانا",
            verseLine1 = "شب است و شاهد و شمع و شراب و شیرینی",
            verseLine2 = "غنیمت است چنین شب که دوستان بینی",
            reflection = "لحظه‌های آرامش و روشنایی در کنار خانواده و دوستان، بی‌بدیل‌اند.",
        ),
        PersianWisdomEntry(
            id = 10,
            keyword = "بخت",
            poet = "خیام",
            verseLine1 = "این قافله عمر عجب می‌گذرد",
            verseLine2 = "دریاب دمی که با طرب می‌گذرد",
            reflection = "امروز را با لبخند، نشاط و آرامش زندگی کن.",
        ),
        PersianWisdomEntry(
            id = 11,
            keyword = "خرد",
            poet = "فردوسی",
            verseLine1 = "به نام خداوند جان و خرد",
            verseLine2 = "کزین برتر اندیشه برنگذرد",
            reflection = "خردمندی چراغی است که در تاریک‌ترین جاده‌ها راه را می‌نمایاند.",
        ),
        PersianWisdomEntry(
            id = 12,
            keyword = "گل",
            poet = "حافظ",
            verseLine1 = "صبا به لطف بگو آن غزال رعنا را",
            verseLine2 = "که سر به کوه و بیابان تو داده‌ای ما را",
            reflection = "لطافت طبیعت و شعر فارسی، جان خسته را دوباره سرزنده می‌کند.",
        ),
        PersianWisdomEntry(
            id = 13,
            keyword = "دل",
            poet = "مولانا",
            verseLine1 = "ما را به جز تو در همه عالم عزیز نیست",
            verseLine2 = "بر ما گذر که بی‌تو جهان بی‌صفا بود",
            reflection = "دل آرام و پرمهر، خانه اصلی شادی‌های راستین است.",
        ),
        PersianWisdomEntry(
            id = 14,
            keyword = "ستاره",
            poet = "نظامی",
            verseLine1 = "در نومیدی بسی امید است",
            verseLine2 = "پایان شب سیه سپید است",
            reflection = "پشت هر ابر تیره، آسمان آبی و ستاره‌های درخشان منتظرند.",
        ),
        PersianWisdomEntry(
            id = 15,
            keyword = "بهار",
            poet = "سعدی",
            verseLine1 = "بهار آمد که هر ساعت رود خاطر به بستانی",
            verseLine2 = "به شب در بوستان خفتن، به روز اندر گلستانی",
            reflection = "هر آغاز تازه، فرصتی برای شکوفایی و ساختن رؤیاهای نو است.",
        ),
        PersianWisdomEntry(
            id = 16,
            keyword = "سفر",
            poet = "مولانا",
            verseLine1 = "دلا نزد کسی بنشین که او از دل خبر دارد",
            verseLine2 = "به زیر آن درختی رو که او گل‌های تر دارد",
            reflection = "هم‌نشینی با اندیشه‌های نیک و کتاب‌های ارزشمند، روح را می‌بالاند.",
        ),
        PersianWisdomEntry(
            id = 17,
            keyword = "هنر",
            poet = "فردوسی",
            verseLine1 = "ز نیرو بود مرد را راستی",
            verseLine2 = "ز سستی کژی زاید و کاستی",
            reflection = "پشتکار و استواری، استعداد نهفته را به هنر درخشان بدل می‌کند.",
        ),
        PersianWisdomEntry(
            id = 18,
            keyword = "جان",
            poet = "عطار",
            verseLine1 = "هفت شهر عشق را عطار گشت",
            verseLine2 = "ما هنوز اندر خم یک کوچه‌ایم",
            reflection = "جهان واژه‌ها و معانی، بی‌پایان و شگفت‌انگیز است.",
        ),
        PersianWisdomEntry(
            id = 19,
            keyword = "باد",
            poet = "حافظ",
            verseLine1 = "صبحدم مرغ چمن با گل نوخاسته گفت",
            verseLine2 = "ناز کم کن که در این باغ بسی چون تو شکفت",
            reflection = "فروتنی و آرامش، شکوه واقعی دانایی است.",
        ),
        PersianWisdomEntry(
            id = 20,
            keyword = "شب",
            poet = "پروین اعتصامی",
            verseLine1 = "به‌کار بند نصیحت که گرچه تلخ بود",
            verseLine2 = "همیشه میوه شیرین ز شاخسار دهد",
            reflection = "تلاش امروز، شیرینی و موفقیت فردا را در پی خواهد داشت.",
        ),
        PersianWisdomEntry(
            id = 21,
            keyword = "دوست",
            poet = "سعدی",
            verseLine1 = "همه عیبی که در من می‌پسندی",
            verseLine2 = "به مهر دوستان سازم پسندی",
            reflection = "قدر همراهان خوب را بدان؛ آنان سرمایه بی‌همتای زندگی‌اند.",
        ),
        PersianWisdomEntry(
            id = 22,
            keyword = "ماه",
            poet = "مولانا",
            verseLine1 = "از صداى سخن عشق ندیدم خوشتر",
            verseLine2 = "یادگاری که در این گنبد دوار بماند",
            reflection = "آواز خوش و سخن مهرآمیز، زیباترین یادگار ماندگار آدمی است.",
        ),
        PersianWisdomEntry(
            id = 23,
            keyword = "قله",
            poet = "اقبال لاهوری",
            verseLine1 = "تو مپندار که این راه به پایان نرسد",
            verseLine2 = "همت آن است که از سنگ نشان بردارد",
            reflection = "با اراده استوار، هیچ قله‌ای دور از دسترس نیست.",
        ),
        PersianWisdomEntry(
            id = 24,
            keyword = "پارس",
            poet = "فردوسی",
            verseLine1 = "بسی رنج بردم در این سال سی",
            verseLine2 = "عجم زنده کردم بدین پارسی",
            reflection = "زبان شیرین فارسی، میراث گران‌بهای اندیشه، ادب و فرهنگ ماست.",
        ),
    )

    /** Picks a classical couplet matching a level's word if possible, else deterministic by seed. */
    fun pickForWords(words: List<String>, seed: Int = 0): PersianWisdomEntry {
        for (w in words) {
            val hit = entries.firstOrNull { w.contains(it.keyword) || it.keyword.contains(w) }
            if (hit != null) return hit
        }
        val idx = ((seed.coerceAtLeast(0)) % entries.size)
        return entries[idx]
    }

    fun pickRandom(excludeId: Int = -1): PersianWisdomEntry {
        val pool = entries.filter { it.id != excludeId }.ifEmpty { entries }
        val idx = ((System.nanoTime() / 97L) % pool.size).toInt().let { if (it < 0) -it else it }
        return pool[idx]
    }
}
