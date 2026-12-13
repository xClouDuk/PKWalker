package com.pkwalker.shared.engine

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.TypeChart
import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.transfer.PkFileParser
import com.pkwalker.shared.transfer.ShowdownCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RouteBattleAndLearnsetTest {

    @Test
    fun `pikachu level 8 can learn Double Team but not Electro Ball until level 12`() {
        val lv8Moves = BattleDataCatalog.legalMovesFor(25, 8).map { it.moveName }
        assertTrue("Double Team" in lv8Moves)
        assertFalse("Electro Ball" in lv8Moves)

        val lv12Moves = BattleDataCatalog.legalMovesFor(25, 12).map { it.moveName }
        assertTrue("Electro Ball" in lv12Moves)
    }

    @Test
    fun `synthesized pk9 binary preserves IVs EVs nature ability OT and moves on round-trip`() {
        val companion = NationalDexCatalog.createPokemon(
            dexNumber = 25,
            level = 12,
            nickname = "Volt",
            isShiny = true,
            otName = "Cloud",
            otId = 41234,
            otSecretId = 19876,
            rng = Random(99)
        ).copy(
            nature = "Jolly",
            evs = StatSpread(hp = 4, atk = 252, speed = 252),
            moves = listOf("Thunder Shock", "Quick Attack", "Double Team", "Electro Ball")
        )

        val exportedBytes = PkFileParser.export(companion)
        assertEquals(344, exportedBytes.size)

        val reparsed = PkFileParser.parse(exportedBytes, "volt.pk9")
        assertEquals(25, reparsed.speciesId)
        assertEquals("Volt", reparsed.nickname)
        assertEquals("Cloud", reparsed.otName)
        assertEquals(41234, reparsed.otId)
        assertEquals(19876, reparsed.otSecretId)
        assertEquals("Jolly", reparsed.nature)
        assertEquals("Static", reparsed.ability)
        assertTrue(reparsed.isShiny)
        assertEquals(companion.ivs, reparsed.ivs)
        assertEquals(252, reparsed.evs.atk)
        assertEquals(252, reparsed.evs.speed)
        assertEquals(companion.moves, reparsed.moves)
    }

    @Test
    fun `type chart calculates immunities resistances and super effective hits`() {
        assertEquals(2.0, TypeChart.multiplier(PokemonType.WATER, listOf(PokemonType.FIRE)), 0.001)
        assertEquals(0.0, TypeChart.multiplier(PokemonType.ELECTRIC, listOf(PokemonType.GROUND)), 0.001)
        assertEquals(4.0, TypeChart.multiplier(PokemonType.GRASS, listOf(PokemonType.WATER, PokemonType.GROUND)), 0.001)
    }

    @Test
    fun `3v3 route battle supports moves switching and rewards scaled XP and boosted shiny encounter`() {
        val course = CourseCatalog.findById("refreshing_field")
        val team = listOf(
            NationalDexCatalog.createPokemon(25, level = 22, otName = "Cloud", otId = 1234, otSecretId = 5678, rng = Random(1)),
            NationalDexCatalog.createPokemon(155, level = 22, otName = "Cloud", otId = 1234, otSecretId = 5678, rng = Random(2)),
            NationalDexCatalog.createPokemon(133, level = 22, otName = "Cloud", otId = 1234, otSecretId = 5678, rng = Random(3))
        )

        var state = RouteBattleEngine.startBattle(
            course = course,
            playerTeam = team,
            mode = RouteBattleMode.WATT_BOOSTED,
            trainerOtName = "Cloud",
            trainerTid = 1234,
            trainerSid = 5678,
            rng = Random(42)
        )
        assertEquals(3, state.enemyTeam.size)

        // Verify switch works and advances combat
        state = RouteBattleEngine.switchActiveCompanion(state, 1, rng = Random(43))
        assertEquals(1, state.activePlayerIndex)

        // Drive battle to completion using damaging moves + RNG returning 0 so boosted encounter + 1% shiny triggers cleanly
        val alwaysZeroRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        var guard = 0
        while (!state.finished && guard < 40) {
            if (state.mustSwitch) {
                val nextIdx = state.playerTeam.indexOfFirst { !it.isFainted }
                state = RouteBattleEngine.switchActiveCompanion(state, nextIdx, rng = alwaysZeroRng)
            } else {
                val move = state.activePlayer.pokemon.moves.lastOrNull { (BattleDataCatalog.findMove(it)?.power ?: 0) > 0 }
                    ?: state.activePlayer.pokemon.moves.first()
                state = RouteBattleEngine.executeMove(state, move, rng = alwaysZeroRng)
            }
            guard++
        }

        assertTrue(state.finished)
        assertTrue(state.playerWon)
        assertTrue(state.wattsBonusEarned in 3..8)
        assertTrue(state.xpGainedById.values.sum() > 0L)
        assertNotNull(state.triggeredEncounter)
        assertTrue(state.triggeredEncounter!!.isShiny)
        assertEquals("Cloud", state.triggeredEncounter!!.otName)

        // When visitor bag is 3/3 full, boosted battle suppresses bonus wild encounter
        val fullBagBattle = RouteBattleEngine.startBattle(
            course = course,
            playerTeam = team,
            mode = RouteBattleMode.WATT_BOOSTED,
            canReceiveVisitor = false,
            rng = Random(42)
        )
        var fullState = fullBagBattle
        var g2 = 0
        while (!fullState.finished && g2 < 40) {
            if (fullState.mustSwitch) {
                val nextIdx = fullState.playerTeam.indexOfFirst { !it.isFainted }
                fullState = RouteBattleEngine.switchActiveCompanion(fullState, nextIdx, rng = alwaysZeroRng)
            } else {
                val move = fullState.activePlayer.pokemon.moves.lastOrNull { (BattleDataCatalog.findMove(it)?.power ?: 0) > 0 }
                    ?: fullState.activePlayer.pokemon.moves.first()
                fullState = RouteBattleEngine.executeMove(fullState, move, rng = alwaysZeroRng)
            }
            g2++
        }
        assertNull(fullState.triggeredEncounter)
    }

    @Test
    fun `forms and gender variations parse format and round-trip in pk9`() {
        val vivillon = NationalDexCatalog.createPokemon(
            dexNumber = 666,
            level = 15,
            formId = 8,
            gender = CompanionGender.FEMALE,
            otName = "Cloud",
            otId = 1234,
            otSecretId = 5678,
            rng = Random(5)
        )
        assertEquals("Marine Pattern", vivillon.formName)
        assertEquals(CompanionGender.FEMALE, vivillon.gender)

        val bytes = PkFileParser.export(vivillon)
        val parsed = PkFileParser.parse(bytes, "vivillon.pk9")
        assertEquals(8, parsed.formId)
        assertEquals("Marine Pattern", parsed.formName)
        assertEquals(CompanionGender.FEMALE, parsed.gender)

        val paste = """
            Vivillon-Marine (F)
            Level: 18
        """.trimIndent()
        val parsedShowdown = ShowdownCodec.parseSet(paste).first()
        assertEquals(666, parsedShowdown.speciesId)
        assertEquals("Marine Pattern", parsedShowdown.formName)
        assertEquals(CompanionGender.FEMALE, parsedShowdown.gender)

        val note = FormAndGenderCatalog.genderDifferenceNote(25, CompanionGender.FEMALE)
        assertTrue(note?.contains("heart-shaped tail", ignoreCase = true) == true)
        assertTrue(FormAndGenderCatalog.formsForSpecies(869).contains("Vanilla Cream"))
        assertTrue(FormAndGenderCatalog.formsForSpecies(669).contains("Blue Flower"))
    }
}
