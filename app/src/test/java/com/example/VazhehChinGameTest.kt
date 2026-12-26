package com.example

import com.vazhehchin.game.data.GameCatalogs
import com.vazhehchin.game.domain.*
import org.junit.Assert.*
import org.junit.Test

class VazhehChinGameTest {

    private val sampleLevel = GameLevel(
        id = 1,
        zoneIndex = 0,
        difficulty = "آسان",
        letters = listOf("ا", "ب", "ر", "ا"),
        targetWords = listOf(
            WordEntry("ابر", "ابر"),
            WordEntry("بار", "بار"),
            WordEntry("اب", "آب"),
        ),
        bonusWords = listOf(
            WordEntry("بر", "بر"),
            WordEntry("رب", "رب"),
        ),
    )

    private val sampleDict = setOf("ابر", "بار", "اب", "بر", "رب", "اراب", "کتاب")

    @Test
    fun `persian normalizer unifies arabic variants zwnj and diacritics`() {
        assertEquals("کیک", PersianNormalizer.normalize("ك\u200Cيک"))
        assertEquals("کتاب", PersianNormalizer.normalize("كِتابِ"))
        assertEquals("اب", PersianNormalizer.normalize("آب"))
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianNormalizer.toPersianDigits("1234567890"))
    }

    @Test
    fun `multiset builder enforces letter counts`() {
        assertTrue(PersianNormalizer.canBuildFromLetters("بار", listOf("ا", "ب", "ر")))
        assertFalse(PersianNormalizer.canBuildFromLetters("باب", listOf("ا", "ب", "ر")))
        assertTrue(PersianNormalizer.canBuildFromLetters("باب", listOf("ا", "ب", "ب")))
    }

    @Test
    fun `findLetterPath returns valid non-repeating indices`() {
        val path = PersianNormalizer.findLetterPath("بار", listOf("ا", "ب", "ر", "ا"))
        assertNotNull(path)
        assertEquals(3, path!!.size)
        assertEquals(path.size, path.toSet().size)
        val spelled = path.joinToString("") { listOf("ا", "ب", "ر", "ا")[it] }
        assertEquals("بار", PersianNormalizer.normalize(spelled))
    }

    @Test
    fun `level completion unlocks next level awards coins once and calculates stars`() {
        var state = GameSaveState(coins = 100)
        assertTrue(GameRules.isLevelUnlocked(state, 1))
        assertFalse(GameRules.isLevelUnlocked(state, 2))

        val r1 = GameRules.evaluateWord(state, sampleLevel, "ابر", sampleDict)
        state = r1.first
        assertTrue(r1.second is WordSubmitOutcome.TargetFound)

        // Duplicate submission yields AlreadyFound and zero extra coins
        val dup = GameRules.evaluateWord(state, sampleLevel, "ابر", sampleDict)
        assertTrue(dup.second is WordSubmitOutcome.AlreadyFound)
        assertEquals(100, dup.first.coins)

        val r2 = GameRules.evaluateWord(state, sampleLevel, "بار", sampleDict)
        state = r2.first

        // Final target completes level 1 with 3 stars (0 hints), matching both 'اب' and 'آب'
        val r3 = GameRules.evaluateWord(state, sampleLevel, "اب", sampleDict)
        state = r3.first
        val outcome3 = r3.second as WordSubmitOutcome.TargetFound
        assertTrue(outcome3.levelJustCompleted)
        assertEquals("آب", outcome3.word.display)
        assertEquals(3, outcome3.starsEarned)
        assertEquals(GameCatalogs.economy.levelCompleteCoins + GameCatalogs.economy.perfectThreeStarBonusCoins, outcome3.coinsAwarded)
        assertEquals(2, outcome3.unlockedLevelId)
        assertTrue(GameRules.isLevelUnlocked(state, 2))
        assertEquals(130, state.coins)
    }

    @Test
    fun `bonus word rewarded only once and invalid words rejected`() {
        val initial = GameSaveState(coins = 100)
        val invalid = GameRules.evaluateWord(initial, sampleLevel, "کتاب", sampleDict)
        assertTrue(invalid.second is WordSubmitOutcome.InvalidWord)
        assertEquals(100, invalid.first.coins)

        val bonus1 = GameRules.evaluateWord(initial, sampleLevel, "بر", sampleDict)
        assertTrue(bonus1.second is WordSubmitOutcome.BonusFound)
        assertEquals(105, bonus1.first.coins)

        val bonusDup = GameRules.evaluateWord(bonus1.first, sampleLevel, "بر", sampleDict)
        assertTrue(bonusDup.second is WordSubmitOutcome.AlreadyFound)
        assertEquals(105, bonusDup.first.coins)
    }

    @Test
    fun `coins cannot go negative and daily reward prevents double claim`() {
        val poor = GameSaveState(coins = 20)
        val spendFail = GameRules.spendCoins(poor, 30)
        assertTrue(spendFail is EconomyResult.Failure)

        val day1 = GameRules.claimDailyReward(GameSaveState(coins = 100, highestUnlockedLevel = 12), todayEpochDay = 1000L)
        assertTrue(day1 is EconomyResult.Success)
        val afterDay1 = (day1 as EconomyResult.Success).newState
        assertEquals(125, afterDay1.coins)
        assertFalse(GameRules.canClaimDaily(afterDay1, 1000L))
        assertTrue(GameRules.claimDailyReward(afterDay1, 1000L) is EconomyResult.Failure)

        // Missing days resets streak to day 1 without deleting level progress!
        assertTrue(GameRules.canClaimDaily(afterDay1, 1010L))
        assertEquals(1, GameRules.nextDailyDayNumber(afterDay1, 1010L))
        assertEquals(12, afterDay1.highestUnlockedLevel)
    }

    @Test
    fun `star calculation honors hints used`() {
        assertEquals(3, GameRules.calculateStars(0))
        assertEquals(2, GameRules.calculateStars(1))
        assertEquals(1, GameRules.calculateStars(2))
        assertEquals(1, GameRules.calculateStars(5))
    }

    @Test
    fun `shop purchase equips item and prevents repurchase`() {
        val item = GameCatalogs.shopItems.first { it.id == "wheel_emerald" }
        val rich = GameSaveState(coins = 300)
        val buy = GameRules.buyShopItem(rich, item)
        assertTrue(buy is EconomyResult.Success)
        val after = (buy as EconomyResult.Success).newState
        assertEquals(120, after.coins)
        assertTrue(item.id in after.ownedItemIds)
        assertEquals(item.id, after.equipped.wheelThemeId)
        assertTrue(GameRules.buyShopItem(after, item) is EconomyResult.Failure)
    }

    @Test
    fun `missions achievements and chests cannot be claimed twice`() {
        val stateWith10 = GameSaveState(
            coins = 100,
            levelProgress = (1..10).associateWith {
                LevelProgress(levelId = it, completed = true, stars = 3)
            },
            stats = GameStats(totalWordsFound = 30, totalCoinsEarned = 200),
        )
        val m5 = GameCatalogs.missions.first { it.id == "m_levels_5" }
        val mr = GameRules.claimMission(stateWith10, m5) as EconomyResult.Success
        assertTrue(GameRules.claimMission(mr.newState, m5) is EconomyResult.Failure)

        val a10 = GameCatalogs.achievements.first { it.id == "a_levels_10" }
        val ar = GameRules.claimAchievement(mr.newState, a10) as EconomyResult.Success
        assertTrue(GameRules.claimAchievement(ar.newState, a10) is EconomyResult.Failure)

        val c10 = GameCatalogs.chests.first { it.levelMilestone == 10 }
        val cr = GameRules.claimChest(ar.newState, c10) as EconomyResult.Success
        assertTrue(GameRules.claimChest(cr.newState, c10) is EconomyResult.Failure)
    }

    @Test
    fun `iranian holidays activate automatically on exact dates and revert afterward`() {
        // 2026-03-21 == 1405-01-01 (Nowruz Day 1)
        val nowruzStart = IranianEventsCatalog.resolveAutoEvent(2026, 3, 21)
        assertNotNull(nowruzStart)
        assertEquals("nowruz", nowruzStart!!.event.id)
        assertEquals("bg_nowruz", nowruzStart.event.backgroundId)
        assertEquals(HolidayMusicTheme.NOWRUZ, nowruzStart.event.musicTheme)
        assertFalse(nowruzStart.isPreview)

        // 2026-04-03 == 1405-01-14 (Day after Nowruz 13) -> MUST auto-revert to null!
        val afterNowruz = IranianEventsCatalog.resolveAutoEvent(2026, 4, 3)
        assertNull(afterNowruz)

        // 2026-12-21 == 1405-09-30 (Yalda Night)
        val yalda = IranianEventsCatalog.resolveAutoEvent(2026, 12, 21)
        assertNotNull(yalda)
        assertEquals("yalda", yalda!!.event.id)
        assertEquals("bg_yalda", yalda.event.backgroundId)
        assertEquals(HolidayMusicTheme.YALDA, yalda.event.musicTheme)

        // 2026-12-22 == 1405-10-01 (Day after Yalda) -> MUST auto-revert to null!
        val afterYalda = IranianEventsCatalog.resolveAutoEvent(2026, 12, 22)
        assertNull(afterYalda)

        // Claiming event eidi works strictly once per year
        val claim1 = GameRules.claimEventGift(GameSaveState(coins = 100), nowruzStart) as EconomyResult.Success
        assertEquals(220, claim1.newState.coins)
        assertTrue(GameRules.claimEventGift(claim1.newState, nowruzStart) is EconomyResult.Failure)

        // Lunar sighting offset adjusts Islamic dates cleanly without modifying code
        val mabath = IranianEventsCatalog.resolveAutoEvent(2027, 1, 6)
        assertNotNull(mabath)
        assertEquals("bg_eid", mabath!!.event.backgroundId)
        assertEquals(HolidayMusicTheme.EID, mabath.event.musicTheme)
    }

    @Test
    fun `lucky spin wheel enforces fair 4-hour cooldown and awards coins once per spin`() {
        val t0 = 1_760_000_000_000L
        val fresh = GameSaveState(coins = 100)
        assertTrue(GameRules.canSpinWheel(fresh, t0))
        assertEquals(0, GameRules.wheelRemainingMinutes(fresh, t0))

        val spun = GameRules.claimWheelReward(fresh, 40, t0) as EconomyResult.Success
        assertEquals(140, spun.newState.coins)
        assertFalse(GameRules.canSpinWheel(spun.newState, t0 + 60_000L))
        assertTrue(GameRules.wheelRemainingMinutes(spun.newState, t0 + 60_000L) > 200)
        assertTrue(GameRules.claimWheelReward(spun.newState, 40, t0 + 60_000L) is EconomyResult.Failure)

        // After 4 hours -> ready again!
        val later = t0 + GameRules.WHEEL_COOLDOWN_MS
        assertTrue(GameRules.canSpinWheel(spun.newState, later))
        assertEquals(0, GameRules.wheelRemainingMinutes(spun.newState, later))
    }

    @Test
    fun `daily challenge id stays inside 1 to 150 and glossary returns real meanings`() {
        val id = GameRules.dailyChallengeLevelId(20500L, 150)
        assertTrue(id in 1..150)
        assertEquals(id, GameRules.dailyChallengeLevelId(20500L, 150))
        assertNotNull(com.vazhehchin.game.data.PersianGlossary.meaningFor("آب"))
        assertNotNull(com.vazhehchin.game.data.PersianGlossary.meaningFor("نوروز"))
    }

    @Test
    fun `persian wisdom catalog has complete classical entries and matches level words`() {
        val entries = com.vazhehchin.game.data.PersianWisdomCatalog.entries
        assertTrue(entries.size >= 20)
        assertEquals(entries.size, entries.map { it.id }.toSet().size)
        for (entry in entries) {
            assertTrue(entry.keyword.isNotBlank())
            assertTrue(entry.poet.isNotBlank())
            assertTrue(entry.verseLine1.isNotBlank())
            assertTrue(entry.verseLine2.isNotBlank())
            assertTrue(entry.reflection.isNotBlank())
        }

        val waterMatch = com.vazhehchin.game.data.PersianWisdomCatalog.pickForWords(listOf("آب", "بار"))
        assertEquals("آب", waterMatch.keyword)

        val hopeMatch = com.vazhehchin.game.data.PersianWisdomCatalog.pickForWords(listOf("امیدوار"))
        assertEquals("امید", hopeMatch.keyword)

        val fallback = com.vazhehchin.game.data.PersianWisdomCatalog.pickForWords(listOf("zzzz"), seed = 3)
        assertEquals(entries[3].id, fallback.id)

        val random = com.vazhehchin.game.data.PersianWisdomCatalog.pickRandom(excludeId = entries.first().id)
        assertNotEquals(entries.first().id, random.id)
    }
}

