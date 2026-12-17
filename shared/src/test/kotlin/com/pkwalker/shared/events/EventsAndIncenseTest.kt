package com.pkwalker.shared.events

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.RouteBattleEngine
import com.pkwalker.shared.engine.RouteBattleMode
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.sync.PkWalkerJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EventsAndIncenseTest {

    @Test
    fun `route incense boosts encounter rate to 60 percent, persists on failed catch, and clears when caught or switched`() {
        val partner = NationalDexCatalog.createPokemon(25, level = 20)
        val course = CourseCatalog.findById("refreshing_field")
        val targetId = CourseCatalog.effectiveWildPool(course).last().speciesId

        val incenseSession = StrollSession(
            activePokemon = partner,
            courseId = course.id,
            watts = 1000,
            activeIncenseSpeciesId = targetId,
            activeIncenseCourseId = course.id
        )

        var targetHits = 0
        val trials = 100
        for (seed in 1..trials) {
            val res = PkWalkerEngine.startPokeRadar(incenseSession, rng = Random(seed))
            assertTrue(res is RadarStartResult.Ready)
            if ((res as RadarStartResult.Ready).battle.wildPokemon.speciesId == targetId) {
                targetHits++
            }
        }
        assertTrue("Expected significant (~60%) boost for target species, got $targetHits/$trials", targetHits >= 45)

        // Catching a DIFFERENT species leaves incense active
        val otherSpeciesId = CourseCatalog.effectiveWildPool(course).first { it.speciesId != targetId }.speciesId
        val afterOther = PkWalkerEngine.commitCaughtVisitor(
            incenseSession,
            NationalDexCatalog.createPokemon(otherSpeciesId, level = 8)
        )
        assertEquals(targetId, afterOther.activeIncenseSpeciesId)
        assertTrue(otherSpeciesId in afterOther.caughtCourseSpeciesIds)

        // Catching the TARGET species clears incense and adds target to caughtCourseSpeciesIds
        val afterTarget = PkWalkerEngine.commitCaughtVisitor(
            afterOther,
            NationalDexCatalog.createPokemon(targetId, level = 8)
        )
        assertNull(afterTarget.activeIncenseSpeciesId)
        assertNull(afterTarget.activeIncenseCourseId)
        assertTrue(targetId in afterTarget.caughtCourseSpeciesIds)

        // Switching course invalidates incense in mergeSyncedSession if courseId != activeIncenseCourseId
        val switchedIncoming = incenseSession.copy(courseId = "calm_forest", updatedAtEpochMs = 9_999L)
        val mergedSwitched = PkWalkerEngine.mergeSyncedSession(incenseSession, switchedIncoming)
        assertNull(mergedSwitched.activeIncenseSpeciesId)

        // Boosted Route Battle encounter honors active incense (60% chance -> always picks target when rng rolls < 60)
        val lowRollRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val strongPartner = NationalDexCatalog.createPokemon(25, level = 95)
        var battle = RouteBattleEngine.startBattle(
            course = course,
            playerTeam = listOf(strongPartner),
            mode = RouteBattleMode.WATT_BOOSTED,
            canReceiveVisitor = true,
            incenseSpeciesId = targetId,
            incenseCourseId = course.id,
            rng = lowRollRng
        )
        var safety = 0
        while (!battle.finished && safety < 25) {
            battle = RouteBattleEngine.executeMove(battle, strongPartner.moves.first(), rng = lowRollRng)
            safety++
        }
        assertTrue(battle.playerWon)
        assertEquals(targetId, battle.triggeredEncounter?.speciesId)
    }

    @Test
    fun `bundled events manifest validates all rewards, species, moves, and delta EP accumulation`() {
        val manifest = EventEngine.bundledManifest()
        val encoded = PkWalkerJson.encode(manifest)
        val decoded = PkWalkerJson.decode<EventCatalogManifest>(encoded)
        assertEquals(manifest, decoded)

        val winter = manifest.events.firstOrNull { it.id == "winter_solstice" }
        assertNotNull(winter)
        winter!!
        assertEquals(EventPassStatus.ACTIVE, winter.status)
        assertEquals(10, winter.tiers.size)

        // Tier 1 = 1x Route Incense, Tier 6 = 3x Route Incense, Tier 10 = Shiny Glaceon (#471)
        val tier1Reward = winter.tiers.first { it.tier == 1 }.rewards.first()
        assertEquals("Route Incense", tier1Reward.itemName)
        assertEquals(1, tier1Reward.itemQuantity)

        val tier6Reward = winter.tiers.first { it.tier == 6 }.rewards.first()
        assertEquals("Route Incense", tier6Reward.itemName)
        assertEquals(3, tier6Reward.itemQuantity)

        val tier10Companion = winter.tiers.first { it.tier == 10 }.rewards.first { it.kind == EventRewardKind.COMPANION }
        assertEquals(471, tier10Companion.speciesId)
        assertTrue(tier10Companion.isShiny)

        // Validate every single item, move, and species ID referenced across all events
        manifest.events.forEach { ev ->
            ev.tiers.forEach { tier ->
                tier.rewards.forEach { rew ->
                    if (rew.kind == EventRewardKind.ITEM) {
                        assertNotNull("Missing item ${rew.itemName}", ItemCatalog.findByName(rew.itemName))
                    }
                    if (rew.kind == EventRewardKind.COMPANION) {
                        val mon = EventEngine.materializeCompanion(rew, ev.title, "Red", 1, 2)
                        assertEquals(rew.speciesId, mon.speciesId)
                        assertEquals(rew.isShiny, mon.isShiny)
                        rew.moves.forEach { mv ->
                            assertNotNull("Missing move $mv", BattleDataCatalog.findMove(mv))
                        }
                    }
                }
            }
        }

        val upcoming = manifest.events.firstOrNull { it.id == "blossom_breeze" }
        assertNotNull(upcoming)
        assertEquals(EventPassStatus.UPCOMING, upcoming!!.status)
        assertFalse(EventEngine.isPlayable(upcoming))

        // Delta step accumulation respects fractional 100-step buckets
        var prog = EventProgressState(eventId = winter.id)
        prog = EventEngine.applyActivity(prog, deltaSteps = 60)
        assertEquals(0, prog.points)
        prog = EventEngine.applyActivity(prog, deltaSteps = 60) // cumulative 120 steps -> crosses 100!
        assertEquals(EventEngine.EP_PER_100_STEPS, prog.points)
        prog = EventEngine.applyActivity(prog, visitorsCaught = 2, giftsChecked = 1, routeBattlesWon = 1)
        assertTrue(EventEngine.unclaimedTiers(winter, prog).any { it.tier == 1 })

        // Verify live GitHub catalog.json parses cleanly and matches bundledManifest
        val repoCatalogFile = java.io.File("../events/catalog.json").takeIf { it.exists() }
            ?: java.io.File("events/catalog.json")
        if (repoCatalogFile.exists()) {
            val fromDisk = PkWalkerJson.decode<EventCatalogManifest>(repoCatalogFile.readText())
            assertEquals(manifest, fromDisk)
        }
    }
}
