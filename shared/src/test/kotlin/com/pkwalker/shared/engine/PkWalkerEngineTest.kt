package com.pkwalker.shared.engine

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerMood
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PkWalkerEngineTest {

    /** Deterministic RNG that always rolls 0 (< 40%) so the 40% gift trigger fires cleanly. */
    private val alwaysTriggerRng = object : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextInt(until: Int): Int = 0
    }

    @Test
    fun `applySteps awards 1 watt per 20 steps and 1 xp per step without changing mid-stroll friendship`() {
        val pikachu = NationalDexCatalog.createPokemon(dexNumber = 25, level = 5).copy(friendship = 70)
        val start = StrollSession(activePokemon = pikachu)

        val result = PkWalkerEngine.applySteps(start, deltaSteps = 200, nowEpochMs = 10_000_000L)

        assertEquals(10, result.wattsGained)
        assertEquals(10, result.session.watts)
        assertEquals(200L, result.xpGained)
        assertEquals(200L, result.session.xpEarnedThisStroll)
        assertEquals(200, result.session.stepsThisStroll)
        assertEquals(200, result.session.stepsInCurrentHour)
        assertEquals(70, result.session.activePokemon?.friendship)
    }

    @Test
    fun `completeStroll enforces classic 1 level cap unless uncappedXpMode is enabled`() {
        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 5)
        val cappedSession = StrollSession(
            activePokemon = partner,
            stepsThisStroll = 50_000,
            xpEarnedThisStroll = 50_000L,
            uncappedXpMode = false
        )
        val cappedSummary = PkWalkerEngine.completeStroll(cappedSession)
        assertEquals(1, cappedSummary.levelsGained)
        assertEquals(6, cappedSummary.updatedPartner?.level)

        val uncappedSummary = PkWalkerEngine.completeStroll(cappedSession.copy(uncappedXpMode = true))
        assertTrue(uncappedSummary.levelsGained > 1)
        assertTrue((uncappedSummary.updatedPartner?.level ?: 0) > 6)
    }

    @Test
    fun `weather affinity energizes matching partner types when enabled`() {
        val pikachu = NationalDexCatalog.createPokemon(dexNumber = 25, level = 10)
        val session = StrollSession(
            activePokemon = pikachu,
            weather = WeatherState(enabled = true, condition = WeatherCondition.RAIN)
        )

        val result = PkWalkerEngine.applySteps(session, deltaSteps = 40, nowEpochMs = 10_000_000L)
        assertEquals(WalkerMood.ENERGETIC, result.session.mood)
    }

    @Test
    fun `poke radar deducts 10 watts and battle can catch visitor with friendship 70`() {
        val partner = NationalDexCatalog.createPokemon(dexNumber = 155, level = 10)
        val session = StrollSession(activePokemon = partner, watts = 25)

        val start = PkWalkerEngine.startPokeRadar(session, rng = Random(7))
        assertTrue(start is RadarStartResult.Ready)
        val ready = start as RadarStartResult.Ready
        assertEquals(15, ready.updatedSession.watts)
        assertEquals(70, ready.battle.wildPokemon.friendship)

        var battle = ready.battle
        var safety = 0
        while (!battle.finished && safety < 15) {
            battle = PkWalkerEngine.stepRadarBattle(
                battle,
                if (battle.wildHp > 1) RadarBattleAction.ATTACK else RadarBattleAction.THROW_BALL,
                rng = Random(safety + 1)
            )
            safety++
        }
        assertTrue(battle.finished)
    }

    @Test
    fun `dowsing deducts 3 watts and gives near or far hints`() {
        val session = StrollSession(watts = 10)
        val start = PkWalkerEngine.startDowsing(session, rng = Random(3)) as DowsingStartResult.Ready
        assertEquals(7, start.updatedSession.watts)

        val hidden = start.state.hiddenPatchIndex
        val missIndex = (hidden + 3) % 6
        val afterMiss = PkWalkerEngine.probeDowsingPatch(start.state, missIndex)
        assertEquals(1, afterMiss.triesRemaining)
        assertEquals("It's far away...", afterMiss.feedback)

        val afterHit = PkWalkerEngine.probeDowsingPatch(afterMiss, hidden)
        assertTrue(afterHit.finished)
        assertTrue(afterHit.won)
    }

    @Test
    fun `wake gift awards item by hourly step index 0 to 8 ignoring dowsing thresholds and enforces 60 min cooldown`() {
        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 10).copy(friendship = 70)
        val hourBase = 100L * PkWalkerEngine.ONE_HOUR_MS
        val course = CourseCatalog.findById("refreshing_field")
        val ordered = course.itemPool.sortedByDescending { it.minSteps }

        // 500 steps in current hour -> index 8 (second from bottom; index 9 is never gifted)
        val session500 = StrollSession(
            activePokemon = partner,
            courseId = "refreshing_field",
            currentHourBucket = 100L,
            stepsInCurrentHour = 500,
            strollStartedAtEpochMs = hourBase - PkWalkerEngine.ONE_HOUR_MS
        )
        val res500 = PkWalkerEngine.evaluateWakeGift(session500, nowEpochMs = hourBase + 1_000L, rng = alwaysTriggerRng)
        assertTrue(res500 is WakeGiftResult.ItemGift)
        val gift500 = res500 as WakeGiftResult.ItemGift
        assertEquals(8, gift500.tableIndex)
        assertEquals(ordered[8].name, gift500.item.name)

        // Immediate retry within 60 minutes hits Cooldown
        val cooldown = PkWalkerEngine.evaluateWakeGift(gift500.session, nowEpochMs = hourBase + 10_000L, rng = alwaysTriggerRng)
        assertTrue(cooldown is WakeGiftResult.Cooldown)

        // 5000 steps in current hour after cooldown -> index 0 (rarest top item)
        val session5000 = gift500.session.copy(
            currentHourBucket = 101L,
            stepsInCurrentHour = 5000
        )
        val res5000 = PkWalkerEngine.evaluateWakeGift(session5000, nowEpochMs = 101L * PkWalkerEngine.ONE_HOUR_MS + 5_000L, rng = alwaysTriggerRng)
        assertTrue(res5000 is WakeGiftResult.ItemGift)
        assertEquals(0, (res5000 as WakeGiftResult.ItemGift).tableIndex)
        assertEquals(ordered[0].name, res5000.item.name)
    }

    @Test
    fun `wake gift awards 50 watts when player already holds 3 items`() {
        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 10)
        val hourBase = 200L * PkWalkerEngine.ONE_HOUR_MS
        val fullBag = listOf(
            WalkerItem(1, "Potion", "Medicine", 1),
            WalkerItem(2, "Oran Berry", "Berry", 1),
            WalkerItem(3, "Capsule", "Capsule", 1)
        )
        val session = StrollSession(
            activePokemon = partner,
            foundItems = fullBag,
            watts = 10,
            currentHourBucket = 200L,
            stepsInCurrentHour = 1200
        )

        val res = PkWalkerEngine.evaluateWakeGift(session, nowEpochMs = hourBase + 1_000L, rng = alwaysTriggerRng)
        assertTrue(res is WakeGiftResult.WattsGift)
        val wattsGift = res as WakeGiftResult.WattsGift
        assertEquals(50, wattsGift.wattsAwarded)
        assertTrue(wattsGift.fromFullBagFallback)
        assertEquals(60, wattsGift.session.watts)
    }

    @Test
    fun `wake gift checks friendship thresholds and bored comment when under 50 steps after 1 hour`() {
        val hourBase = 300L * PkWalkerEngine.ONE_HOUR_MS
        val wildMon = NationalDexCatalog.createPokemon(dexNumber = 161, level = 5).copy(friendship = 70)
        val boredSession = StrollSession(
            activePokemon = wildMon,
            strollStartedAtEpochMs = hourBase - PkWalkerEngine.ONE_HOUR_MS - 1_000L,
            currentHourBucket = 300L,
            stepsInCurrentHour = 12
        )

        val boredRes = PkWalkerEngine.evaluateWakeGift(boredSession, nowEpochMs = hourBase + 2_000L, rng = alwaysTriggerRng)
        assertTrue(boredRes is WakeGiftResult.BoredComment)
        assertEquals(WalkerMood.SLEEPY, boredRes.session.mood)

        // Cooldown prevents another gift within 60 minutes after a bored comment
        val blocked = PkWalkerEngine.evaluateWakeGift(boredRes.session, nowEpochMs = hourBase + 60_000L, rng = alwaysTriggerRng)
        assertTrue(blocked is WakeGiftResult.Cooldown)

        // High friendship partner (>= 200) receives 30 Watts when < 500 hourly steps
        val friendlyPartner = wildMon.copy(friendship = 210)
        val friendlySession = StrollSession(
            activePokemon = friendlyPartner,
            strollStartedAtEpochMs = hourBase - PkWalkerEngine.ONE_HOUR_MS,
            currentHourBucket = 300L,
            stepsInCurrentHour = 100
        )
        val wattGift = PkWalkerEngine.evaluateWakeGift(friendlySession, nowEpochMs = hourBase + 2_000L, rng = alwaysTriggerRng)
        assertTrue(wattGift is WakeGiftResult.WattsGift)
        assertEquals(30, (wattGift as WakeGiftResult.WattsGift).wattsAwarded)
    }

    @Test
    fun `course catalog contains all 32 courses including individual Gen 5 to 9 routes`() {
        assertEquals(32, CourseCatalog.allCourses.size)
        val genIds = setOf("unova_meadow", "kalos_promenade", "alola_coral_shore", "galar_wild_area", "paldea_crater")
        assertTrue(genIds.all { id -> CourseCatalog.allCourses.any { it.id == id } })
        CourseCatalog.allCourses.forEach { course ->
            assertEquals("Course ${course.name} should have 10 items", 10, course.itemPool.size)
            assertTrue("Course ${course.name} has no encounters", course.wildPool.isNotEmpty())
        }
    }

    @Test
    fun `legendary encounters exist across multiple routes and can be spawned by poke radar`() {
        val routesWithLegendaries = CourseCatalog.allCourses.filter { course ->
            course.wildPool.any { it.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS }
        }
        assertTrue("Expected at least 5 routes with legendary encounters", routesWithLegendaries.size >= 5)

        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 15)
        val session = StrollSession(
            activePokemon = partner,
            courseId = "sightseeing",
            stepsThisStroll = 10_000,
            watts = 100
        )

        val spawnedLegendary = (1..1000).any { seed ->
            val res = PkWalkerEngine.startPokeRadar(session, rng = Random(seed))
            res is RadarStartResult.Ready && res.battle.wildPokemon.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS
        }
        assertTrue("Expected PK Radar on Sightseeing to be able to spawn a legendary", spawnedLegendary)
    }

    @Test
    fun `poke radar can encounter shiny wild visitors`() {
        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 15)
        val session = StrollSession(
            activePokemon = partner,
            courseId = "refreshing_field",
            stepsThisStroll = PkWalkerEngine.SHINY_BOOST_STEP_THRESHOLD,
            watts = 50
        )

        val res = PkWalkerEngine.startPokeRadar(session, rng = alwaysTriggerRng)
        assertTrue(res is RadarStartResult.Ready)
        val ready = res as RadarStartResult.Ready
        assertTrue(ready.battle.wildPokemon.isShiny)
        assertTrue(ready.battle.message.contains("Sparkling"))
    }

    @Test
    fun `mergeSyncedSession picks newer active stroll state while preserving monotonic lifetime stats`() {
        val partnerA = NationalDexCatalog.createPokemon(dexNumber = 25, level = 12)
        val partnerB = NationalDexCatalog.createPokemon(dexNumber = 133, level = 8)

        val local = StrollSession(
            activePokemon = partnerA,
            stepsThisStroll = 400,
            watts = 20,
            lifetimeSteps = 5_000L,
            lifetimeWatts = 250L,
            totalVisitorsCaught = 4,
            totalItemsFound = 3,
            showDailyStepsOnWatchFace = false,
            updatedAtEpochMs = 1_000L
        )
        assertEquals(false, StrollSession().showDailyStepsOnWatchFace)
        val incomingNewer = StrollSession(
            activePokemon = partnerB,
            stepsThisStroll = 900,
            watts = 45,
            lifetimeSteps = 4_200L,
            lifetimeWatts = 300L,
            totalVisitorsCaught = 2,
            totalItemsFound = 5,
            showDailyStepsOnWatchFace = true,
            updatedAtEpochMs = 2_000L
        )

        val mergedNewer = PkWalkerEngine.mergeSyncedSession(local, incomingNewer)
        assertEquals("Eevee", mergedNewer.activePokemon?.speciesName)
        assertEquals(900, mergedNewer.stepsThisStroll)
        assertEquals(true, mergedNewer.showDailyStepsOnWatchFace)
        assertEquals(5_000L, mergedNewer.lifetimeSteps)
        assertEquals(300L, mergedNewer.lifetimeWatts)
        assertEquals(4, mergedNewer.totalVisitorsCaught)
        assertEquals(5, mergedNewer.totalItemsFound)
        assertEquals(2_000L, mergedNewer.updatedAtEpochMs)

        val staleIncoming = incomingNewer.copy(updatedAtEpochMs = 500L, stepsThisStroll = 100, lifetimeSteps = 8_000L)
        val mergedStale = PkWalkerEngine.mergeSyncedSession(local, staleIncoming)
        assertEquals("Pikachu", mergedStale.activePokemon?.speciesName)
        assertEquals(400, mergedStale.stepsThisStroll)
        assertEquals(8_000L, mergedStale.lifetimeSteps)
        assertEquals(1_000L, mergedStale.updatedAtEpochMs)
    }

    @Test
    fun `all 1025 national dex species have real names and are catchable via PK Radar across the 32 routes`() {
        val allSpecies = NationalDexCatalog.allSpecies()
        assertEquals(1025, allSpecies.size)
        allSpecies.forEach { meta ->
            assertTrue(
                "Species #${meta.dexNumber} fell back to placeholder name ${meta.name}",
                !meta.name.startsWith("Pokemon #")
            )
        }

        val allCatchableIds = CourseCatalog.allCourses
            .flatMap { CourseCatalog.effectiveWildPool(it) }
            .map { it.speciesId }
            .toSet()

        val missing = (1..1025).filter { it !in allCatchableIds }
        assertTrue("Missing species from route pools: $missing", missing.isEmpty())

        CourseCatalog.allCourses.forEach { course ->
            val zeroStepSpecies = CourseCatalog.effectiveWildPool(course)
                .filter { it.minSteps == 0 }
                .map { it.speciesId }
                .distinct()
            assertTrue(
                "Route ${course.name} only has ${zeroStepSpecies.size} zero-step species",
                zeroStepSpecies.size >= 8
            )
        }

        val partner = NationalDexCatalog.createPokemon(dexNumber = 25, level = 10)
        val session = StrollSession(activePokemon = partner, courseId = "refreshing_field", watts = 1000, stepsThisStroll = 0)
        val distinctZeroStep = (1..40).mapNotNull { seed ->
            (PkWalkerEngine.startPokeRadar(session, rng = Random(seed)) as? RadarStartResult.Ready)?.battle?.wildPokemon?.speciesId
        }.toSet()
        assertTrue("Expected varied zero-step radar encounters, got $distinctZeroStep", distinctZeroStep.size >= 6)
    }

    @Test
    fun `radar uses exact Pokewalker HP catch chances and Hit-Evade-Flee combat matrix`() {
        assertEquals(0.1756, PkWalkerEngine.catchChanceForHp(4), 0.0001)
        assertEquals(0.2875, PkWalkerEngine.catchChanceForHp(3), 0.0001)
        assertEquals(0.4930, PkWalkerEngine.catchChanceForHp(2), 0.0001)
        assertEquals(0.9127, PkWalkerEngine.catchChanceForHp(1), 0.0001)

        val wild = NationalDexCatalog.createPokemon(dexNumber = 150, level = 20)
        val start = PokeRadarBattleState(wildPokemon = wild, wildHp = 4, partnerHp = 4)

        // Both Attack -> mutual 1 HP (your companion hits first)
        val bothAtk = PkWalkerEngine.stepRadarBattle(start, RadarBattleAction.ATTACK, forcedWildMove = WildRadarMove.ATTACK)
        assertEquals(3, bothAtk.wildHp)
        assertEquals(3, bothAtk.partnerHp)

        // Partner hits first at 1 HP wild -> KO before wild can hit back
        val koFirst = PkWalkerEngine.stepRadarBattle(start.copy(wildHp = 1, partnerHp = 1), RadarBattleAction.ATTACK, forcedWildMove = WildRadarMove.ATTACK)
        assertTrue(koFirst.finished)
        assertEquals(0, koFirst.wildHp)
        assertEquals(1, koFirst.partnerHp)

        // You Attack, Wild Evades -> miss + 1 HP counterattack
        val atkVsEvade = PkWalkerEngine.stepRadarBattle(start, RadarBattleAction.ATTACK, forcedWildMove = WildRadarMove.EVADE)
        assertEquals(4, atkVsEvade.wildHp)
        assertEquals(3, atkVsEvade.partnerHp)

        // You Evade, Wild Attacks -> dodge + 1 HP counterattack without taking damage
        val evadeVsAtk = PkWalkerEngine.stepRadarBattle(start, RadarBattleAction.EVADE, forcedWildMove = WildRadarMove.ATTACK)
        assertEquals(3, evadeVsAtk.wildHp)
        assertEquals(4, evadeVsAtk.partnerHp)

        // You Attack, Wild Flees -> 2 HP critical chase + 1 HP wild hit
        val atkVsFlee = PkWalkerEngine.stepRadarBattle(start, RadarBattleAction.ATTACK, forcedWildMove = WildRadarMove.FLEE)
        assertEquals(2, atkVsFlee.wildHp)
        assertEquals(3, atkVsFlee.partnerHp)

        // Both Evade -> staredown, 0 damage
        val bothEvade = PkWalkerEngine.stepRadarBattle(start, RadarBattleAction.EVADE, forcedWildMove = WildRadarMove.EVADE)
        assertEquals(4, bothEvade.wildHp)
        assertEquals(4, bothEvade.partnerHp)
    }
}
