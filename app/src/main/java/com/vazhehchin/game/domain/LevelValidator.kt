package com.vazhehchin.game.domain

data class PathValidationSpec(
    val zoneIndex: Int,
    val startLevel: Int,
    val endLevel: Int,
    val difficultyLabel: String,
    val minTargets: Int,
    val maxTargets: Int,
)

data class LevelValidationReport(
    val dictionarySize: Int,
    val levelCount: Int,
    val uniqueMainWords: Int,
    val maxWordRepeat: Int,
    val pathAverageComplexity: Map<Int, Double>,
    val errors: List<String>,
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Pure Kotlin automated validator for the Persian word bank and all 150 progressive levels.
 * Guarantees integrity of spelling, buildability, difficulty ordering, uniqueness, and wheel paths.
 */
object LevelValidator {

    val pathSpecs: List<PathValidationSpec> = listOf(
        PathValidationSpec(0, 1, 20, "آسان", 3, 4),
        PathValidationSpec(1, 21, 40, "متوسط", 4, 5),
        PathValidationSpec(2, 41, 60, "سخت", 5, 6),
        PathValidationSpec(3, 61, 80, "خیلی سخت", 6, 7),
        PathValidationSpec(4, 81, 100, "استاد", 6, 7),
        PathValidationSpec(5, 101, 120, "چیره‌دست", 7, 8),
        PathValidationSpec(6, 121, 150, "استاد واژه‌ها", 7, 8),
    )

    private val bannedWords: Set<String> = setOf(
        "سار", "اراب",
        // Proper names / cities / historical figures / months
        "اصفهان", "ایران", "تهران", "تبریز", "خراسان", "دماوند", "شیراز", "فارس",
        "قزوین", "کاشان", "کرمان", "گرگان", "گیلان", "مشهد", "نیشابور", "هرات",
        "همدان", "یزد", "پارس", "سیستان", "سپاهان",
        "انیس", "پروین", "حافظ", "رستم", "سعدی", "سنایی", "سهراب", "سهیل",
        "سیاوش", "سیما", "شیرین", "عطار", "فردوسی", "فرهاد", "فریدون", "کاوه",
        "کوروش", "کیان", "کیخسرو", "مریم", "مولانا", "مینا", "نظامی", "هرمز",
        "یاسمن", "رامین", "سپنتا", "فروردین", "مرداد", "شهریور", "مهرگان",
        "نوروز", "یلدا", "مهسا", "مهرداد", "میترا", "آریا",
    )

    fun specForLevel(levelId: Int): PathValidationSpec? =
        pathSpecs.firstOrNull { levelId in it.startLevel..it.endLevel }

    fun validate(
        levels: List<GameLevel>,
        dictionary: Set<String>,
        expectedCount: Int = 150,
    ): LevelValidationReport {
        val errors = mutableListOf<String>()
        if (dictionary.size < 900) {
            errors.add("Dictionary too small: ${dictionary.size}")
        }
        if (levels.size != expectedCount) {
            errors.add("Expected $expectedCount levels, found ${levels.size}")
        }

        val seenSignatures = mutableSetOf<String>()
        val mainWordCounts = mutableMapOf<String, Int>()
        val pathScores = pathSpecs.associate { it.zoneIndex to mutableListOf<Double>() }

        levels.forEachIndexed { idx, level ->
            val expectedId = idx + 1
            if (level.id != expectedId) {
                errors.add("Non-sequential level id: expected $expectedId, got ${level.id}")
                return@forEachIndexed
            }
            val spec = specForLevel(level.id)
            if (spec == null) {
                errors.add("No path spec for level ${level.id}")
                return@forEachIndexed
            }
            if (level.zoneIndex != spec.zoneIndex) {
                errors.add("L${level.id}: zoneIndex ${level.zoneIndex} != expected ${spec.zoneIndex}")
            }
            if (level.difficulty != spec.difficultyLabel) {
                errors.add("L${level.id}: difficulty '${level.difficulty}' != expected '${spec.difficultyLabel}'")
            }
            if (level.letters.size !in 4..8) {
                errors.add("L${level.id}: wheel letter count ${level.letters.size} out of 4..8")
            }

            val sig = level.letters.map { PersianNormalizer.normalize(it) }.sorted().joinToString("")
            if (!seenSignatures.add(sig)) {
                errors.add("L${level.id}: duplicate letter pool signature '$sig'")
            }

            if (level.targetWords.size !in spec.minTargets..spec.maxTargets) {
                errors.add("L${level.id}: target count ${level.targetWords.size} not in ${spec.minTargets}..${spec.maxTargets}")
            }

            val targetKeys = mutableSetOf<String>()
            for (tw in level.targetWords) {
                val norm = PersianNormalizer.normalize(tw.key)
                if (!PersianNormalizer.isValidPersianWordFormat(tw.key)) {
                    errors.add("L${level.id}: invalid Persian format '${tw.key}'")
                }
                if (!targetKeys.add(norm)) {
                    errors.add("L${level.id}: duplicate target word '$norm'")
                }
                if (norm in bannedWords || PersianNormalizer.normalize(tw.display) in bannedWords) {
                    errors.add("L${level.id}: banned/proper-name target '${tw.display}'")
                }
                if (norm !in dictionary) {
                    errors.add("L${level.id}: target '$norm' missing from dictionary")
                }
                if (!PersianNormalizer.canBuildFromLetters(norm, level.letters)) {
                    errors.add("L${level.id}: target '$norm' not buildable from ${level.letters}")
                }
                if (PersianNormalizer.findLetterPath(norm, level.letters) == null) {
                    errors.add("L${level.id}: target '$norm' has no valid wheel path")
                }
                mainWordCounts[norm] = (mainWordCounts[norm] ?: 0) + 1
            }

            val bonusKeys = mutableSetOf<String>()
            for (bw in level.bonusWords) {
                val norm = PersianNormalizer.normalize(bw.key)
                if (!bonusKeys.add(norm)) {
                    errors.add("L${level.id}: duplicate bonus word '$norm'")
                }
                if (norm in targetKeys) {
                    errors.add("L${level.id}: bonus '$norm' duplicates a target word")
                }
                if (norm in bannedWords || PersianNormalizer.normalize(bw.display) in bannedWords) {
                    errors.add("L${level.id}: banned/proper-name bonus '${bw.display}'")
                }
                if (norm !in dictionary) {
                    errors.add("L${level.id}: bonus '$norm' missing from dictionary")
                }
                if (!PersianNormalizer.canBuildFromLetters(norm, level.letters)) {
                    errors.add("L${level.id}: bonus '$norm' not buildable from ${level.letters}")
                }
            }

            val avgLen = level.targetWords.map { it.key.length }.average()
            val score = level.targetWords.size * 2.0 + avgLen * 1.2 + level.letters.size * 0.9
            pathScores[spec.zoneIndex]?.add(score)
        }

        val maxRepeat = mainWordCounts.values.maxOrNull() ?: 0
        if (maxRepeat > 6) {
            errors.add("Max target word repetition $maxRepeat exceeds 6")
        }

        val averages = mutableMapOf<Int, Double>()
        var prevAvg = 0.0
        for (spec in pathSpecs) {
            val scores = pathScores[spec.zoneIndex].orEmpty()
            val avg = if (scores.isEmpty()) 0.0 else scores.average()
            averages[spec.zoneIndex] = avg
            if (scores.isNotEmpty() && avg + 0.05 < prevAvg) {
                errors.add("Path ${spec.zoneIndex + 1} avg complexity $avg dropped below previous $prevAvg")
            }
            prevAvg = avg
        }

        return LevelValidationReport(
            dictionarySize = dictionary.size,
            levelCount = levels.size,
            uniqueMainWords = mainWordCounts.size,
            maxWordRepeat = maxRepeat,
            pathAverageComplexity = averages,
            errors = errors,
        )
    }
}
