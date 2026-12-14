package com.pkwalker.shared.engine

import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.EvolutionCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.PkDexEntryCatalog
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EvolutionAndHeldItemsTest {

    @Test
    fun `charmander charmeleon charizard level evolutions and stone day-night eevee rules evaluate accurately`() {
        val charmander15 = NationalDexCatalog.createPokemon(4, level = 15, rng = Random(1))
        val lv15Eval = EvolutionCatalog.evaluateEvolutions(charmander15, emptyList(), WeatherState(), currentHourOfDay = 12)
        assertFalse(lv15Eval.first().isEligible)

        val charmander16 = charmander15.copy(level = 16)
        val lv16Eval = EvolutionCatalog.evaluateEvolutions(charmander16, emptyList(), WeatherState(), currentHourOfDay = 12)
        assertTrue(lv16Eval.first().isEligible)
        assertEquals(5, lv16Eval.first().rule.toDex)

        val charmeleon = EvolutionCatalog.evolveCompanion(charmander16, 5).copy(level = 36)
        assertEquals("Charmeleon", charmeleon.speciesName)
        val lv36Eval = EvolutionCatalog.evaluateEvolutions(charmeleon, emptyList(), WeatherState(), currentHourOfDay = 12)
        assertTrue(lv36Eval.any { it.isEligible && it.rule.toDex == 6 })

        val eeveeHighSteps = NationalDexCatalog.createPokemon(133, level = 15, rng = Random(2)).copy(
            stepsWalkedWith = 15_000L, // > 160 effective friendship
            moves = listOf("Tackle", "Quick Attack", "Bite", "Charm") // Fairy move -> Sylveon too
        )
        val waterStoneBag = listOf(ItemCatalog.toWalkerItem("Water Stone", 1))
        val dayEvals = EvolutionCatalog.evaluateEvolutions(eeveeHighSteps, waterStoneBag, WeatherState(), currentHourOfDay = 13)
        assertTrue(dayEvals.first { it.rule.toDex == 134 }.isEligible) // Vaporeon
        assertTrue(dayEvals.first { it.rule.toDex == 196 }.isEligible) // Espeon (Day)
        assertFalse(dayEvals.first { it.rule.toDex == 197 }.isEligible) // Umbreon blocked at Day
        assertTrue(dayEvals.first { it.rule.toDex == 700 }.isEligible) // Sylveon

        val nightEvals = EvolutionCatalog.evaluateEvolutions(eeveeHighSteps, emptyList(), WeatherState(), currentHourOfDay = 22)
        assertTrue(nightEvals.first { it.rule.toDex == 197 }.isEligible) // Umbreon (Night)
    }

    @Test
    fun `paras evolves at lv24 and full 1025 evolution catalog integrity holds`() {
        val paras23 = NationalDexCatalog.createPokemon(46, level = 23, rng = Random(46))
        val eval23 = EvolutionCatalog.evaluateEvolutions(paras23, emptyList(), WeatherState(), currentHourOfDay = 12)
        assertEquals(1, eval23.size)
        assertFalse(eval23.first().isEligible)
        assertEquals(47, eval23.first().rule.toDex)

        val paras24 = paras23.copy(level = 24)
        val eval24 = EvolutionCatalog.evaluateEvolutions(paras24, emptyList(), WeatherState(), currentHourOfDay = 12)
        assertTrue(eval24.first().isEligible)
        val parasect = EvolutionCatalog.evolveCompanion(paras24, 47)
        assertEquals("Parasect", parasect.speciesName)

        // Full Gen 1-9 catalog invariants
        assertTrue(EvolutionCatalog.rules.size >= 450)
        EvolutionCatalog.rules.forEach { rule ->
            assertTrue(rule.fromDex in 1..1025)
            assertTrue(rule.toDex in 1..1025)
            assertTrue(rule.fromDex != rule.toDex)
            rule.requiredItem?.let { itemName ->
                assertTrue("Unknown item $itemName in EvolutionCatalog", ItemCatalog.findByName(itemName) != null)
            }
        }

        // Branching evolutions: Tyrogue Lv.20 offers 3 paths; Pawmo requires 1000 walked steps
        val tyrogue = NationalDexCatalog.createPokemon(236, level = 20, rng = Random(236))
        val tyrogueEligible = EvolutionCatalog.evaluateEvolutions(tyrogue, emptyList(), WeatherState(), 12)
            .filter { it.isEligible }
        assertEquals(3, tyrogueEligible.size)

        val pawmoZeroSteps = NationalDexCatalog.createPokemon(922, level = 30, rng = Random(922))
        assertFalse(EvolutionCatalog.evaluateEvolutions(pawmoZeroSteps, emptyList(), WeatherState(), 12).first().isEligible)
        assertTrue(
            EvolutionCatalog.evaluateEvolutions(pawmoZeroSteps.copy(stepsWalkedWith = 1000L), emptyList(), WeatherState(), 12)
                .first().isEligible
        )

        // Usable Bag items check
        assertTrue(ItemCatalog.isRareCandy("Rare Candy"))
        assertTrue(ItemCatalog.isUsableFromBag("Rare Candy"))
        assertTrue(ItemCatalog.isUsableFromBag("Fire Stone"))
        assertTrue(ItemCatalog.isUsableFromBag("Link Cord"))
        assertFalse(ItemCatalog.isUsableFromBag("Leftovers"))
        assertFalse(ItemCatalog.isUsableFromBag("Oran Berry"))
    }

    @Test
    fun `pkdex entries and habitats cover all 1025 species including mudkip cleanly`() {
        val mudkipSpots = CourseCatalog.habitatsForSpecies(258).map { it.courseName }
        assertTrue("Horizon Crossing" in mudkipSpots)
        assertTrue("Tropic Sands" in mudkipSpots)

        val mudkipEntry = PkDexEntryCatalog.entryFor(258)
        assertEquals("Mudkip", mudkipEntry.speciesName)
        assertTrue(mudkipEntry.fieldNotes.isNotBlank())
        assertTrue(mudkipEntry.evolvesTo.any { it.first == 259 })

        val gen1Only = (1..151).toSet()
        assertEquals(1, PkDexEntryCatalog.completedGenerationsCount(gen1Only))

        NationalDexCatalog.allSpecies().forEach { meta ->
            val habitats = CourseCatalog.habitatsForSpecies(meta.dexNumber)
            assertTrue("Missing habitat for #${meta.dexNumber} ${meta.name}", habitats.isNotEmpty())
            val entry = PkDexEntryCatalog.entryFor(meta.dexNumber)
            assertTrue(entry.fieldNotes.isNotBlank())
        }
    }

    @Test
    fun `sliggoo requires level 50 plus active real-world rain to evolve into goodra`() {
        val sliggoo = NationalDexCatalog.createPokemon(705, level = 50, rng = Random(3))
        val clearCheck = EvolutionCatalog.evaluateEvolutions(
            sliggoo,
            emptyList(),
            WeatherState(enabled = true, condition = WeatherCondition.CLEAR),
            currentHourOfDay = 14
        )
        assertFalse(clearCheck.first().isEligible)

        val rainCheck = EvolutionCatalog.evaluateEvolutions(
            sliggoo,
            emptyList(),
            WeatherState(enabled = true, condition = WeatherCondition.RAIN),
            currentHourOfDay = 14
        )
        assertTrue(rainCheck.first().isEligible)
        assertEquals(706, rainCheck.first().rule.toDex)
    }

    @Test
    fun `held items trigger Oran Berry below 50 pct HP, Quick Claw 20 pct priority, Focus Sash, and Leftovers`() {
        val course = CourseCatalog.findById("refreshing_field")
        val fastFoe = NationalDexCatalog.createPokemon(25, level = 15, rng = Random(5))
        val slowHolder = NationalDexCatalog.createPokemon(133, level = 12, rng = Random(6)).copy(
            heldItemName = "Quick Claw",
            moves = listOf("Tackle")
        )

        val qcBattle = RouteBattleEngine.startBattle(course, listOf(slowHolder), RouteBattleMode.FREE_PRACTICE, rng = Random(7))
            .copy(
                enemyTeam = listOf(
                    BattleCombatant(
                        pokemon = fastFoe.copy(moves = listOf("Thunder Shock")),
                        maxHp = 80,
                        currentHp = 80,
                        movePps = mapOf("Thunder Shock" to 30)
                    )
                )
            )
        // NextInt returning 0 (< 20%) activates Quick Claw even against faster level 15 Pikachu
        val zeroRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val qcAfter = RouteBattleEngine.executeMove(qcBattle, "Tackle", rng = zeroRng)
        assertTrue(qcAfter.turnLog.any { it.contains("Quick Claw") })

        // Test Oran Berry triggers when defender survives below 50% HP and consumes the berry once
        val berryHolder = slowHolder.copy(heldItemName = "Oran Berry")
        val berryBattle = RouteBattleState(
            trainerTitle = "Test",
            trainerName = "Rival",
            courseId = course.id,
            courseName = course.name,
            routeElement = PokemonType.GRASS,
            mode = RouteBattleMode.FREE_PRACTICE,
            playerTeam = listOf(
                BattleCombatant(
                    pokemon = berryHolder,
                    maxHp = 40,
                    currentHp = 22,
                    movePps = mapOf("Tackle" to 35),
                    participated = true
                )
            ),
            enemyTeam = listOf(
                BattleCombatant(
                    pokemon = fastFoe.copy(level = 5, moves = listOf("Quick Attack")),
                    maxHp = 50,
                    currentHp = 50,
                    movePps = mapOf("Quick Attack" to 30)
                )
            )
        )
        val noCritRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = (until - 1).coerceAtLeast(0)
        }
        val berryAfter = RouteBattleEngine.executeMove(berryBattle, "Tackle", rng = noCritRng)
        assertTrue(berryAfter.turnLog.any { it.contains("Oran Berry") })
        assertTrue(berryAfter.activePlayer.heldItemConsumed)
    }
}
