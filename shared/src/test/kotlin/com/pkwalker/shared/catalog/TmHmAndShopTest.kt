package com.pkwalker.shared.catalog

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.shop.PkShopCatalog
import com.pkwalker.shared.shop.PkShopCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TmHmAndShopTest {

    @Test
    fun `all 100 Gen VII TMs and 7 Gen VI HMs exist and resolve valid battle moves`() {
        assertEquals(100, TmHmCatalog.allTms.size)
        assertEquals(7, TmHmCatalog.allHms.size)
        assertEquals(107, TmHmCatalog.allTmHms.size)

        TmHmCatalog.allTmHms.forEach { tm ->
            assertNotNull("Missing move ${tm.moveName} for ${tm.code}", BattleDataCatalog.findMove(tm.moveName))
            assertNotNull("Missing ItemCatalog entry for ${tm.itemName}", ItemCatalog.findByName(tm.itemName))
            assertTrue("Should be usable from bag: ${tm.itemName}", ItemCatalog.isUsableFromBag(tm.itemName))
            assertEquals(ItemGroup.TM_HM, ItemCatalog.groupFor(tm.itemName))
        }
        assertEquals("Work Up", TmHmCatalog.findByCode("TM01")?.moveName)
        assertEquals("Confide", TmHmCatalog.findByCode("TM100")?.moveName)
        assertEquals("Dive", TmHmCatalog.findByCode("HM07")?.moveName)
    }

    @Test
    fun `dowsing and wake gifts can drop TMs and HMs`() {
        val partner = NationalDexCatalog.createPokemon(25, level = 20)
        val session = StrollSession(
            activePokemon = partner,
            courseId = "refreshing_field",
            stepsThisStroll = 5000,
            watts = 1000
        )

        var sawDowsingTm = false
        for (seed in 1..200) {
            val res = PkWalkerEngine.startDowsing(session, rng = Random(seed))
            if (res is DowsingStartResult.Ready && TmHmCatalog.isTmOrHm(res.state.candidateItem.name)) {
                sawDowsingTm = true
                break
            }
        }
        assertTrue("Expected Dowsing to drop a TM/HM within 200 seeds", sawDowsingTm)

        val hourBase = 500L * PkWalkerEngine.ONE_HOUR_MS
        val giftSession = session.copy(
            currentHourBucket = 500L,
            stepsInCurrentHour = 2500
        )
        var sawGiftTm = false
        for (seed in 1..200) {
            val res = PkWalkerEngine.evaluateWakeGift(giftSession, nowEpochMs = hourBase + 2_000L, rng = Random(seed))
            if (res is WakeGiftResult.ItemGift && TmHmCatalog.isTmOrHm(res.item.name)) {
                sawGiftTm = true
                break
            }
        }
        assertTrue("Expected Wake Gift to drop a TM/HM within 200 seeds", sawGiftTm)
    }

    @Test
    fun `pk shop generates 10 distinct items per daily category and refreshes next day`() {
        val day1 = PkShopCatalog.dailyStockFor(epochDay = 20_000L, userSalt = 998877L)
        val day1Again = PkShopCatalog.dailyStockFor(epochDay = 20_000L, userSalt = 998877L)
        val day2 = PkShopCatalog.dailyStockFor(epochDay = 20_001L, userSalt = 998877L)

        assertEquals(day1, day1Again)

        listOf(
            PkShopCategory.HELD_ITEMS,
            PkShopCategory.BERRIES,
            PkShopCategory.TM_HMS,
            PkShopCategory.OTHER
        ).forEach { cat ->
            val offersDay1 = day1.getValue(cat)
            val offersDay2 = day2.getValue(cat)
            assertEquals(10, offersDay1.size)
            assertEquals(10, offersDay1.map { it.itemName }.distinct().size)
            assertEquals(10, offersDay2.size)
            assertNotEquals(offersDay1.map { it.itemName }, offersDay2.map { it.itemName })
        }

        assertEquals("Adamant", ItemCatalog.mintTargetNature("Adamant Mint"))
        assertTrue(ItemCatalog.isAbilityModifier("Ability Patch"))
        assertTrue(ItemCatalog.isUsableFromBag("Protein"))
        assertEquals("atk", ItemCatalog.powerItemStatKey("Power Bracer"))

        val evMon = NationalDexCatalog.createPokemon(25, level = 25).copy(heldItemName = "Power Bracer")
        val rewarded = com.pkwalker.shared.engine.RouteBattleEngine.applyBattleRewardsToCompanion(evMon, xpGained = 250L, defeatCount = 1)
        assertEquals(10, rewarded.evs.atk) // +8 from Power Bracer + 2 base battle EV = 10

        val special = day1.getValue(PkShopCategory.SPECIAL)
        assertEquals(1, special.size)
        assertTrue(special.first().isSpecialLegendaryLure)

        val course = CourseCatalog.findById("refreshing_field")
        val legend = PkShopCatalog.rollLegendaryForCourse(course, 25, "Red", 1, 2, Random(7))
        assertTrue(legend.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS)
    }
}
