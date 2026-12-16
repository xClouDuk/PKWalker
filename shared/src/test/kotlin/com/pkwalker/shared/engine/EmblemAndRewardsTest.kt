package com.pkwalker.shared.engine

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementEngine
import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementRarity
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.progression.EmblemCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EmblemAndRewardsTest {

    @Test
    fun `emblems unlock progressively across all 8 escalating tiers and scale capacity from 3 to 11`() {
        assertEquals(8, EmblemCatalog.allEmblems.size)
        assertEquals(3, EmblemCatalog.strollCapacityFor(0))
        assertEquals(6, EmblemCatalog.strollCapacityFor(3))
        assertEquals(11, EmblemCatalog.strollCapacityFor(8))
        assertEquals(11, EmblemCatalog.strollCapacityFor(99))

        // Verify Tier 1 only unlocks with 2,000 steps; later multi-requirement emblems stay locked
        val tier1Metrics = AchievementMetrics(lifetimeSteps = 2_000L)
        assertEquals(1, EmblemCatalog.countUnlocked(tier1Metrics))

        // Partial progress through Tier 3 (15 evos + 20 PKPark + 25 visitors + 30 finds + 2k steps)
        val tier3Metrics = AchievementMetrics(
            lifetimeSteps = 2_500L,
            visitorsCaughtCount = 25,
            itemsFoundCount = 20,
            giftsReceivedCount = 10,
            parkResidentsCount = 20,
            evolutionsCompleted = 15,
            routeBattlesWon = 49,
            boostedBattlesWon = 15,
            pkDexDiscoveredCount = 249,
            teamMembersLv60Plus = 3
        )
        assertEquals(3, EmblemCatalog.countUnlocked(tier3Metrics))

        // Meeting Tier 4 + 5 checks brings unlocked count to 5
        val tier5Metrics = tier3Metrics.copy(
            routeBattlesWon = 50,
            pkDexDiscoveredCount = 250
        )
        assertEquals(5, EmblemCatalog.countUnlocked(tier5Metrics))

        // Full 8/8 Apex mastery
        val all8Metrics = tier5Metrics.copy(
            lifetimeSteps = 250_000L,
            unlockedRouteIds = AchievementEngine.unlockedRouteIdsForWatts(20_000L, unlockAllCourses = false),
            totalCompanionSeconds = 25L * 3600L,
            routeBattlesWon = 500,
            teamMembersLv80Plus = 3,
            teamMembersLv100 = 3,
            pkDexDiscoveredCount = 600,
            pkDexCompletedGenerations = 1
        )
        assertEquals(8, EmblemCatalog.countUnlocked(all8Metrics))
    }

    @Test
    fun `pk walker engine uses dynamic capacity from unlocked emblems`() {
        val partner = NationalDexCatalog.createPokemon(25, level = 15)
        val threeVisitors = List(3) { NationalDexCatalog.createPokemon(16, level = 5) }
        val threeItems = List(3) { WalkerItem(1, "Potion", "Medicine", 1) }

        val baseSession = StrollSession(
            activePokemon = partner,
            watts = 50,
            caughtVisitors = threeVisitors,
            foundItems = threeItems,
            unlockedEmblemsCount = 0
        )
        assertTrue(PkWalkerEngine.startPokeRadar(baseSession) is RadarStartResult.Unavailable)
        assertTrue(PkWalkerEngine.startDowsing(baseSession) is DowsingStartResult.Unavailable)

        val boostedSession = baseSession.copy(unlockedEmblemsCount = 3)
        assertEquals(6, PkWalkerEngine.maxVisitorsFor(boostedSession))
        assertEquals(6, PkWalkerEngine.maxItemsFor(boostedSession))
        assertTrue(PkWalkerEngine.startPokeRadar(boostedSession, rng = Random(42)) is RadarStartResult.Ready)
        assertTrue(PkWalkerEngine.startDowsing(boostedSession, rng = Random(42)) is DowsingStartResult.Ready)

        val maxedSession = baseSession.copy(
            caughtVisitors = List(10) { NationalDexCatalog.createPokemon(16, level = 5) },
            unlockedEmblemsCount = 8
        )
        assertEquals(11, PkWalkerEngine.maxVisitorsFor(maxedSession))
        val after11th = PkWalkerEngine.commitCaughtVisitor(maxedSession, NationalDexCatalog.createPokemon(25, 5))
        assertEquals(11, after11th.caughtVisitors.size)
        val after12th = PkWalkerEngine.commitCaughtVisitor(after11th, NationalDexCatalog.createPokemon(25, 5))
        assertEquals(11, after12th.caughtVisitors.size)
    }

    @Test
    fun `startPokeRadar blocks battles when no active partner is strolling`() {
        val emptySession = StrollSession(activePokemon = null, watts = 100)
        val result = PkWalkerEngine.startPokeRadar(emptySession)
        assertTrue(result is RadarStartResult.Unavailable)
        assertFalse(PkWalkerEngine.isGiftCheckReady(emptySession, nowEpochMs = 10_000_000L))
    }

    @Test
    fun `isGiftCheckReady and cooldown respect 60 minute timer`() {
        val partner = NationalDexCatalog.createPokemon(25, level = 10)
        val base = StrollSession(activePokemon = partner, lastGiftOrBoredEpochMs = 0L)
        assertTrue(PkWalkerEngine.isGiftCheckReady(base, nowEpochMs = 5_000_000L))
        assertEquals(0, PkWalkerEngine.giftCooldownRemainingMinutes(base, nowEpochMs = 5_000_000L))

        val cooldownSession = base.copy(lastGiftOrBoredEpochMs = 5_000_000L)
        assertFalse(PkWalkerEngine.isGiftCheckReady(cooldownSession, nowEpochMs = 5_000_000L + 10 * 60_000L))
        assertEquals(50, PkWalkerEngine.giftCooldownRemainingMinutes(cooldownSession, nowEpochMs = 5_000_000L + 10 * 60_000L))
        assertTrue(PkWalkerEngine.isGiftCheckReady(cooldownSession, nowEpochMs = 5_000_000L + PkWalkerEngine.ONE_HOUR_MS))
    }

    @Test
    fun `achievement watt rewards calculate retroactively once and cannot be double claimed`() {
        val metrics = AchievementMetrics(
            lifetimeSteps = 5_500L, // first_steps (Common 25), trail_walker (Uncommon 50)
            visitorsCaughtCount = 1 // first_visitor (Common 25)
        )
        val eval = AchievementEngine.evaluate(emptyMap(), metrics, nowEpochMs = 1_000_000L)
        val (watts, claimedIds) = AchievementEngine.calculateUnclaimedRewards(eval.records, emptySet())
        val expected = AchievementRarity.COMMON.wattReward * 2 + AchievementRarity.UNCOMMON.wattReward
        assertEquals(expected, watts)
        assertTrue("first_steps" in claimedIds)
        assertTrue("trail_walker" in claimedIds)
        assertTrue("first_visitor" in claimedIds)

        // Marking rewardClaimed or passing claimedIds prevents double-claiming
        val marked = eval.records.mapValues { (id, rec) ->
            if (id in claimedIds) rec.copy(rewardClaimed = true) else rec
        }
        val (secondWatts, secondIds) = AchievementEngine.calculateUnclaimedRewards(marked, claimedIds)
        assertEquals(0, secondWatts)
        assertTrue(secondIds.isEmpty())
    }

    @Test
    fun `mergeSyncedSession preserves maximum unlockedEmblemsCount`() {
        val a = StrollSession(unlockedEmblemsCount = 2, updatedAtEpochMs = 100L)
        val b = StrollSession(unlockedEmblemsCount = 5, updatedAtEpochMs = 50L)
        val merged = PkWalkerEngine.mergeSyncedSession(a, b)
        assertEquals(5, merged.unlockedEmblemsCount)
    }

    @Test
    fun `mergeSyncedSession reconciles phone achievement watts without reverting after watch tick`() {
        // User starts with 200W from v1.4.2; phone grants 1,000W retroactive achievements and deducts 25W on Slots.
        val watchOlder = StrollSession(
            watts = 205,
            lifetimeWatts = 1205L,
            stepsThisStroll = 3000,
            phoneWattsEarned = 0L,
            phoneWattsSpent = 0L,
            updatedAtEpochMs = 2_000L
        )
        val phoneAfterSlots = StrollSession(
            watts = 1_175,
            lifetimeWatts = 2_200L,
            stepsThisStroll = 2900,
            phoneWattsEarned = 1_000L,
            phoneWattsSpent = 25L,
            updatedAtEpochMs = 1_500L // Newer watch step tick must NOT overwrite phone achievement Watts
        )
        val merged = PkWalkerEngine.mergeSyncedSession(watchOlder, phoneAfterSlots)
        // Base is watchOlder (205W) + deltaPhoneEarned (1000W) - deltaPhoneSpent (25W) = 1180W
        assertEquals(1_180, merged.watts)
        assertEquals(1_000L, merged.phoneWattsEarned)
        assertEquals(25L, merged.phoneWattsSpent)

        // When watch already reflects phoneWattsEarned=1000 & phoneWattsSpent=25 and earns +10W from steps,
        // merging back keeps the watch's +10W without double-adding achievement Watts.
        val watchSyncedPlusSteps = merged.copy(watts = 1_190, lifetimeWatts = 2_210L, updatedAtEpochMs = 3_000L)
        val mergedAgain = PkWalkerEngine.mergeSyncedSession(watchSyncedPlusSteps, merged)
        assertEquals(1_190, mergedAgain.watts)
    }

    @Test
    fun `startPokeRadar records seenSpeciesIds and mergeSyncedSession unions them`() {
        val partner = NationalDexCatalog.createPokemon(25, level = 15)
        val session = StrollSession(activePokemon = partner, watts = 50)
        val radar = PkWalkerEngine.startPokeRadar(session, rng = Random(42)) as RadarStartResult.Ready
        assertTrue(radar.battle.wildPokemon.speciesId in radar.updatedSession.seenSpeciesIds)

        val other = StrollSession(seenSpeciesIds = setOf(133, 150))
        val merged = PkWalkerEngine.mergeSyncedSession(radar.updatedSession, other)
        assertTrue(radar.battle.wildPokemon.speciesId in merged.seenSpeciesIds)
        assertTrue(133 in merged.seenSpeciesIds)
        assertTrue(150 in merged.seenSpeciesIds)
    }

    @Test
    fun `evaluateWakeGift sets cooldown and message on NoEvent and mergeSyncedSession preserves gift cooldown`() {
        val partner = NationalDexCatalog.createPokemon(133, level = 10).copy(friendship = 70)
        val hourBase = 500L * PkWalkerEngine.ONE_HOUR_MS

        // RNG miss (>= 40%) -> returns NoEvent, stamps cooldown, clears ready heart
        val missRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = until - 1
        }
        val sessionMiss = StrollSession(activePokemon = partner, lastGiftOrBoredEpochMs = 0L)
        val missRes = PkWalkerEngine.evaluateWakeGift(sessionMiss, nowEpochMs = hourBase + 1_000L, rng = missRng)
        assertTrue(missRes is WakeGiftResult.NoEvent)
        assertEquals(hourBase + 1_000L, missRes.session.lastGiftOrBoredEpochMs)
        assertFalse(PkWalkerEngine.isGiftCheckReady(missRes.session, nowEpochMs = hourBase + 2_000L))
        assertTrue((missRes as WakeGiftResult.NoEvent).message.isNotBlank())
        assertTrue(PkWalkerEngine.evaluateWakeGift(missRes.session, nowEpochMs = hourBase + 5_000L, rng = missRng) is WakeGiftResult.Cooldown)

        // Trigger roll succeeds (< 40%) but < 500 hourly steps, < 100 friendship, and not bored yet
        val hitRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val sessionLowActivity = StrollSession(
            activePokemon = partner,
            strollStartedAtEpochMs = hourBase - PkWalkerEngine.ONE_HOUR_MS,
            currentHourBucket = 500L,
            stepsInCurrentHour = 100,
            lastGiftOrBoredEpochMs = 0L
        )
        val noGiftRes = PkWalkerEngine.evaluateWakeGift(sessionLowActivity, nowEpochMs = hourBase + 10_000L, rng = hitRng)
        assertTrue(noGiftRes is WakeGiftResult.NoEvent)
        assertEquals(hourBase + 10_000L, noGiftRes.session.lastGiftOrBoredEpochMs)
        assertFalse(PkWalkerEngine.isGiftCheckReady(noGiftRes.session, nowEpochMs = hourBase + 12_000L))
        assertTrue((noGiftRes as WakeGiftResult.NoEvent).message.isNotBlank())

        // Newer incoming step tick with older lastGiftOrBoredEpochMs must NOT clear cooldown
        val olderWatchPayload = StrollSession(
            activePokemon = partner,
            lastGiftOrBoredEpochMs = 0L,
            updatedAtEpochMs = hourBase + 90_000L
        )
        val merged = PkWalkerEngine.mergeSyncedSession(noGiftRes.session, olderWatchPayload)
        assertEquals(hourBase + 10_000L, merged.lastGiftOrBoredEpochMs)
        assertFalse(PkWalkerEngine.isGiftCheckReady(merged, nowEpochMs = hourBase + 91_000L))
    }

    @Test
    fun `gift check requires 60 minutes after stroll start and resists watch-phone clock skew`() {
        val partner = NationalDexCatalog.createPokemon(133, level = 10).copy(friendship = 255)
        val startMs = 700L * PkWalkerEngine.ONE_HOUR_MS
        val freshSession = StrollSession(
            activePokemon = partner,
            strollStartedAtEpochMs = startMs,
            lastGiftOrBoredEpochMs = 0L
        )

        // Immediately after sending companion to walker -> must wait full 60 minutes
        assertFalse(PkWalkerEngine.isGiftCheckReady(freshSession, nowEpochMs = startMs + 1_000L))
        assertEquals(60, PkWalkerEngine.giftCooldownRemainingMinutes(freshSession, nowEpochMs = startMs + 1_000L))
        assertTrue(PkWalkerEngine.evaluateWakeGift(freshSession, nowEpochMs = startMs + 1_000L) is WakeGiftResult.Cooldown)

        // At 59 minutes -> still on cooldown
        assertFalse(PkWalkerEngine.isGiftCheckReady(freshSession, nowEpochMs = startMs + 59L * 60_000L))
        assertTrue(PkWalkerEngine.evaluateWakeGift(freshSession, nowEpochMs = startMs + 59L * 60_000L) is WakeGiftResult.Cooldown)

        // Exactly 60 minutes later -> ready
        assertTrue(PkWalkerEngine.isGiftCheckReady(freshSession, nowEpochMs = startMs + PkWalkerEngine.ONE_HOUR_MS))
        assertEquals(0, PkWalkerEngine.giftCooldownRemainingMinutes(freshSession, nowEpochMs = startMs + PkWalkerEngine.ONE_HOUR_MS))

        // Clock skew between watch and phone (anchor 5 seconds ahead of current clock -> negative elapsed)
        val skewedSession = freshSession.copy(lastGiftOrBoredEpochMs = startMs + 5_000L)
        assertFalse(PkWalkerEngine.isGiftCheckReady(skewedSession, nowEpochMs = startMs))
        assertEquals(60, PkWalkerEngine.giftCooldownRemainingMinutes(skewedSession, nowEpochMs = startMs))
        assertTrue(PkWalkerEngine.evaluateWakeGift(skewedSession, nowEpochMs = startMs) is WakeGiftResult.Cooldown)
    }
}
