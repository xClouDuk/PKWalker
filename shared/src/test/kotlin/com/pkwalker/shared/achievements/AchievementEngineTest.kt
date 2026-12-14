package com.pkwalker.shared.achievements

import com.pkwalker.shared.catalog.CourseCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementEngineTest {

    @Test
    fun `evaluate unlocks steps, rare, legendary, bond hours, transfer, and watt-gated routes`() {
        val metrics = AchievementMetrics(
            lifetimeSteps = 5_200L,
            lifetimeWatts = 260L,
            totalCompanionSeconds = 10L * 3600L,
            visitorsCaughtCount = 2,
            rareVisitorsCaughtCount = 1,
            legendaryCount = 1,
            shinyCount = 1,
            itemsFoundCount = 1,
            giftsReceivedCount = 1,
            transfersCompletedCount = 1,
            parkResidentsCount = 5,
            unlockedRouteIds = AchievementEngine.unlockedRouteIdsForWatts(260L, unlockAllCourses = false)
        )

        val result = AchievementEngine.evaluate(emptyMap(), metrics, nowEpochMs = 1_000_000L)
        val unlockedIds = result.newlyUnlocked.map { it.id }.toSet()

        assertTrue("first_steps" in unlockedIds)
        assertTrue("trail_walker" in unlockedIds)
        assertFalse("marathon_stride" in unlockedIds)
        assertTrue("caught_rare" in unlockedIds)
        assertTrue("caught_legendary" in unlockedIds)
        assertTrue("sparkling_find" in unlockedIds)
        assertTrue("bond_5h" in unlockedIds)
        assertTrue("bond_10h" in unlockedIds)
        assertFalse("bond_50h" in unlockedIds)
        assertTrue("first_transfer" in unlockedIds)
        assertTrue("park_curator" in unlockedIds)
        assertTrue("route_unlock_rugged_road" in unlockedIds) // 50W
        assertTrue("route_unlock_suburban_area" in unlockedIds) // 200W
        assertFalse("route_unlock_dim_cave" in unlockedIds) // 350W
    }

    @Test
    fun `mergeHubRecords keeps earliest unlock, max progress, and play games sync flag`() {
        val phone = mapOf(
            "first_steps" to AchievementProgressRecord("first_steps", 100L, unlockedAtEpochMs = 5000L, syncedToPlayGames = true),
            "trail_walker" to AchievementProgressRecord("trail_walker", 1200L, unlockedAtEpochMs = null, syncedToPlayGames = false)
        )
        val watch = mapOf(
            "first_steps" to AchievementProgressRecord("first_steps", 100L, unlockedAtEpochMs = 9000L, syncedToPlayGames = false),
            "trail_walker" to AchievementProgressRecord("trail_walker", 5000L, unlockedAtEpochMs = 8000L, syncedToPlayGames = false)
        )

        val merged = AchievementEngine.mergeHubRecords(phone, watch)

        assertEquals(5000L, merged["first_steps"]?.unlockedAtEpochMs)
        assertTrue(merged["first_steps"]?.syncedToPlayGames == true)
        assertEquals(5000L, merged["trail_walker"]?.currentProgress)
        assertEquals(8000L, merged["trail_walker"]?.unlockedAtEpochMs)
    }

    @Test
    fun `every watt-gated course has a corresponding route unlock achievement`() {
        val gated = CourseCatalog.allCourses.filter { it.minWattsToUnlock > 0 }
        gated.forEach { course ->
            val def = AchievementCatalog.findById(AchievementCatalog.routeAchievementId(course.id))
            assertTrue("Missing achievement for ${course.name}", def != null)
            assertEquals(course.minWattsToUnlock.toLong(), def?.targetProgress)
        }
    }

    @Test
    fun `battle, level 60-80-100, and full 3v3 squad achievements unlock at exact thresholds`() {
        val partialMetrics = AchievementMetrics(
            routeBattlesWon = 10,
            boostedBattlesWon = 5,
            battleEncountersTriggered = 1,
            highestCompanionLevel = 80,
            teamMembersLv60Plus = 3,
            teamMembersLv80Plus = 2,
            teamMembersLv100 = 0
        )

        val partialResult = AchievementEngine.evaluate(emptyMap(), partialMetrics, nowEpochMs = 2_000L)
        val partialIds = partialResult.newlyUnlocked.map { it.id }.toSet()

        assertTrue("battle_win_1" in partialIds)
        assertTrue("battle_win_10" in partialIds)
        assertFalse("battle_win_25" in partialIds)
        assertTrue("boosted_win_5" in partialIds)
        assertTrue("battle_scout" in partialIds)
        assertTrue("companion_lv_60" in partialIds)
        assertTrue("companion_lv_80" in partialIds)
        assertFalse("companion_lv_100" in partialIds)
        assertTrue("full_team_lv_60" in partialIds)
        assertFalse("full_team_lv_80" in partialIds) // 2/3 does NOT unlock full squad

        val apexMetrics = partialMetrics.copy(
            routeBattlesWon = 50,
            boostedBattlesWon = 25,
            highestCompanionLevel = 100,
            teamMembersLv60Plus = 3,
            teamMembersLv80Plus = 3,
            teamMembersLv100 = 3
        )
        val apexResult = AchievementEngine.evaluate(partialResult.records, apexMetrics, nowEpochMs = 3_000L)
        val apexIds = apexResult.newlyUnlocked.map { it.id }.toSet()
        assertTrue("battle_win_50" in apexIds)
        assertTrue("boosted_win_25" in apexIds)
        assertTrue("companion_lv_100" in apexIds)
        assertTrue("full_team_lv_80" in apexIds)
        assertTrue("full_team_lv_100" in apexIds)
    }

    @Test
    fun `evolution and pkdex achievements unlock across all milestones`() {
        val mid = AchievementMetrics(
            evolutionsCompleted = 1,
            finalStageEvolutionsCompleted = 1,
            friendshipEvolutionsCompleted = 1,
            itemEvolutionsCompleted = 0,
            pkDexDiscoveredCount = 55,
            pkDexCompletedGenerations = 0
        )
        val midRes = AchievementEngine.evaluate(emptyMap(), mid, nowEpochMs = 4_000L)
        val midIds = midRes.newlyUnlocked.map { it.id }.toSet()
        assertTrue("first_evolution" in midIds)
        assertFalse("evolution_adept" in midIds)
        assertTrue("final_form_evolution" in midIds)
        assertTrue("friendship_evolution" in midIds)
        assertFalse("item_evolution" in midIds)
        assertTrue("pkdex_10" in midIds)
        assertTrue("pkdex_50" in midIds)
        assertFalse("pkdex_150" in midIds)
        assertFalse("pkdex_gen_complete" in midIds)

        val full = mid.copy(
            evolutionsCompleted = 5,
            itemEvolutionsCompleted = 1,
            pkDexDiscoveredCount = 1025,
            pkDexCompletedGenerations = 1
        )
        val fullRes = AchievementEngine.evaluate(midRes.records, full, nowEpochMs = 5_000L)
        val fullIds = fullRes.newlyUnlocked.map { it.id }.toSet()
        assertTrue("evolution_adept" in fullIds)
        assertTrue("item_evolution" in fullIds)
        assertTrue("pkdex_150" in fullIds)
        assertTrue("pkdex_500" in fullIds)
        assertTrue("pkdex_1025" in fullIds)
        assertTrue("pkdex_gen_complete" in fullIds)
    }
}
