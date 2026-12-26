package com.vazhehchin.game.domain

/**
 * Persian text normalization and word validation utilities.
 * Handles Arabic/Persian letter variants, ZWNJ, diacritics, and multiset building.
 */
object PersianNormalizer {

    private val DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val ALLOWED_LETTERS = "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی".toSet()

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val cleaned = input
            .replace("\u200C", "") // ZWNJ (نیم‌فاصله)
            .replace("\u200F", "") // RLM
            .replace("\u200E", "") // LRM
            .replace(" ", "")
            .replace('\u0643', 'ک') // Arabic kaf ك -> Persian ک
            .replace('\u064A', 'ی') // Arabic yeh ي -> Persian ی
            .replace('\u0649', 'ی') // Alef maksura ى -> ی
            .replace('\u0626', 'ی') // Yeh with hamza ئ -> ی
            .replace('\u0623', 'ا') // Alef with hamza above أ -> ا
            .replace('\u0625', 'ا') // Alef with hamza below إ -> ا
            .replace('\u0622', 'ا') // Alef madda آ -> ا
            .replace('\u0671', 'ا') // Alef wasla ٱ -> ا
            .replace('\u0629', 'ه') // Teh marbuta ة -> ه
            .replace('\u06C0', 'ه') // Heh with yeh above ۀ -> ه
            .replace('\u0624', 'و') // Waw with hamza ؤ -> و
        return DIACRITICS_REGEX.replace(cleaned, "")
    }

    fun isValidPersianWordFormat(word: String): Boolean {
        val norm = normalize(word)
        return norm.length >= 2 && norm.all { it in ALLOWED_LETTERS }
    }

    fun canBuildFromLetters(word: String, availableLetters: List<String>): Boolean {
        val normWord = normalize(word)
        if (normWord.isEmpty()) return false
        val counts = mutableMapOf<Char, Int>()
        for (letter in availableLetters) {
            val n = normalize(letter)
            for (ch in n) {
                counts[ch] = (counts[ch] ?: 0) + 1
            }
        }
        for (ch in normWord) {
            val left = counts[ch] ?: 0
            if (left <= 0) return false
            counts[ch] = left - 1
        }
        return true
    }

    /**
     * Finds a valid sequence of wheel indices that spells [targetWord], or null if impossible.
     * Used by the "راهنمایی انتخاب حروف" (path hint) system.
     */
    fun findLetterPath(targetWord: String, wheelLetters: List<String>): List<Int>? {
        val normTarget = normalize(targetWord)
        if (normTarget.isEmpty()) return null
        val normWheel = wheelLetters.map { normalize(it) }
        val used = BooleanArray(normWheel.size)
        val path = mutableListOf<Int>()

        fun dfs(pos: Int): Boolean {
            if (pos == normTarget.length) return true
            val needed = normTarget[pos].toString()
            for (i in normWheel.indices) {
                if (!used[i] && normWheel[i] == needed) {
                    used[i] = true
                    path.add(i)
                    if (dfs(pos + 1)) return true
                    path.removeAt(path.lastIndex)
                    used[i] = false
                }
            }
            return false
        }

        return if (dfs(0)) path.toList() else null
    }

    fun toPersianDigits(value: Int): String = toPersianDigits(value.toString())

    fun toPersianDigits(value: Long): String = toPersianDigits(value.toString())

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(PERSIAN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
