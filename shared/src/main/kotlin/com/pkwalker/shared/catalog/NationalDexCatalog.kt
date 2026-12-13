package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.GrowthRate
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.SpeciesMetadata
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.random.Random

/**
 * National Dex catalog spanning Generations 1 through 9 (#1..#1025).
 * Includes rich metadata for starters, classic PKWalker encounters, and notable
 * Gen 1-9 species, with an optional JSON overlay hook and deterministic fallback
 * for any Dex ID #1..#1025.
 */
object NationalDexCatalog {
    const val MIN_DEX = 1
    const val MAX_DEX = 1025

    private val json = Json { ignoreUnknownKeys = true }

    private val curatedEntries: MutableMap<Int, SpeciesMetadata> = mutableMapOf<Int, SpeciesMetadata>().apply {
        fun add(
            dex: Int,
            name: String,
            primary: PokemonType,
            secondary: PokemonType? = null,
            growth: GrowthRate = GrowthRate.MEDIUM_FAST
        ) {
            put(
                dex,
                SpeciesMetadata(
                    dexNumber = dex,
                    name = name,
                    generation = generationForDex(dex),
                    primaryType = primary,
                    secondaryType = secondary,
                    growthRate = growth
                )
            )
        }

        // Gen 1 (#1..#151)
        add(1, "Bulbasaur", PokemonType.GRASS, PokemonType.POISON, GrowthRate.MEDIUM_SLOW)
        add(4, "Charmander", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(7, "Squirtle", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(10, "Caterpie", PokemonType.BUG)
        add(13, "Weedle", PokemonType.BUG, PokemonType.POISON)
        add(16, "Pidgey", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(19, "Rattata", PokemonType.NORMAL)
        add(21, "Spearow", PokemonType.NORMAL, PokemonType.FLYING)
        add(25, "Pikachu", PokemonType.ELECTRIC)
        add(27, "Sandshrew", PokemonType.GROUND)
        add(29, "Nidoran♀", PokemonType.POISON)
        add(32, "Nidoran♂", PokemonType.POISON)
        add(35, "Clefairy", PokemonType.FAIRY, null, GrowthRate.FAST)
        add(37, "Vulpix", PokemonType.FIRE)
        add(39, "Jigglypuff", PokemonType.NORMAL, PokemonType.FAIRY, GrowthRate.FAST)
        add(41, "Zubat", PokemonType.POISON, PokemonType.FLYING)
        add(43, "Oddish", PokemonType.GRASS, PokemonType.POISON, GrowthRate.MEDIUM_SLOW)
        add(48, "Venonat", PokemonType.BUG, PokemonType.POISON)
        add(52, "Meowth", PokemonType.NORMAL)
        add(54, "Psyduck", PokemonType.WATER)
        add(58, "Growlithe", PokemonType.FIRE, null, GrowthRate.SLOW)
        add(60, "Poliwag", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(63, "Abra", PokemonType.PSYCHIC, null, GrowthRate.MEDIUM_SLOW)
        add(66, "Machop", PokemonType.FIGHTING, null, GrowthRate.MEDIUM_SLOW)
        add(69, "Bellsprout", PokemonType.GRASS, PokemonType.POISON, GrowthRate.MEDIUM_SLOW)
        add(72, "Tentacool", PokemonType.WATER, PokemonType.POISON, GrowthRate.SLOW)
        add(74, "Geodude", PokemonType.ROCK, PokemonType.GROUND, GrowthRate.MEDIUM_SLOW)
        add(77, "Ponyta", PokemonType.FIRE)
        add(79, "Slowpoke", PokemonType.WATER, PokemonType.PSYCHIC)
        add(81, "Magnemite", PokemonType.ELECTRIC, PokemonType.STEEL)
        add(83, "Farfetch'd", PokemonType.NORMAL, PokemonType.FLYING)
        add(84, "Doduo", PokemonType.NORMAL, PokemonType.FLYING)
        add(88, "Grimer", PokemonType.POISON)
        add(90, "Shellder", PokemonType.WATER, null, GrowthRate.SLOW)
        add(92, "Gastly", PokemonType.GHOST, PokemonType.POISON, GrowthRate.MEDIUM_SLOW)
        add(95, "Onix", PokemonType.ROCK, PokemonType.GROUND)
        add(98, "Krabby", PokemonType.WATER)
        add(100, "Voltorb", PokemonType.ELECTRIC)
        add(104, "Cubone", PokemonType.GROUND)
        add(109, "Koffing", PokemonType.POISON)
        add(113, "Chansey", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(115, "Kangaskhan", PokemonType.NORMAL)
        add(116, "Horsea", PokemonType.WATER)
        add(120, "Staryu", PokemonType.WATER, null, GrowthRate.SLOW)
        add(123, "Scyther", PokemonType.BUG, PokemonType.FLYING)
        add(127, "Pinsir", PokemonType.BUG, null, GrowthRate.SLOW)
        add(129, "Magikarp", PokemonType.WATER, null, GrowthRate.SLOW)
        add(131, "Lapras", PokemonType.WATER, PokemonType.ICE, GrowthRate.SLOW)
        add(132, "Ditto", PokemonType.NORMAL)
        add(133, "Eevee", PokemonType.NORMAL)
        add(137, "Porygon", PokemonType.NORMAL)
        add(143, "Snorlax", PokemonType.NORMAL, null, GrowthRate.SLOW)
        add(147, "Dratini", PokemonType.DRAGON, null, GrowthRate.SLOW)
        add(150, "Mewtwo", PokemonType.PSYCHIC, null, GrowthRate.SLOW)
        add(151, "Mew", PokemonType.PSYCHIC, null, GrowthRate.MEDIUM_SLOW)

        // Gen 2 (#152..#251)
        add(152, "Chikorita", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(155, "Cyndaquil", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(158, "Totodile", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(161, "Sentret", PokemonType.NORMAL)
        add(163, "Hoothoot", PokemonType.NORMAL, PokemonType.FLYING)
        add(165, "Ledyba", PokemonType.BUG, PokemonType.FLYING, GrowthRate.FAST)
        add(170, "Chinchou", PokemonType.WATER, PokemonType.ELECTRIC, GrowthRate.SLOW)
        add(172, "Pichu", PokemonType.ELECTRIC)
        add(175, "Togepi", PokemonType.FAIRY, null, GrowthRate.FAST)
        add(179, "Mareep", PokemonType.ELECTRIC, null, GrowthRate.MEDIUM_SLOW)
        add(183, "Marill", PokemonType.WATER, PokemonType.FAIRY, GrowthRate.FAST)
        add(187, "Hoppip", PokemonType.GRASS, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(191, "Sunkern", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(194, "Wooper", PokemonType.WATER, PokemonType.GROUND)
        add(196, "Espeon", PokemonType.PSYCHIC)
        add(197, "Umbreon", PokemonType.DARK)
        add(198, "Murkrow", PokemonType.DARK, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(202, "Wobbuffet", PokemonType.PSYCHIC)
        add(214, "Heracross", PokemonType.BUG, PokemonType.FIGHTING, GrowthRate.SLOW)
        add(215, "Sneasel", PokemonType.DARK, PokemonType.ICE, GrowthRate.MEDIUM_SLOW)
        add(220, "Swinub", PokemonType.ICE, PokemonType.GROUND, GrowthRate.SLOW)
        add(222, "Corsola", PokemonType.WATER, PokemonType.ROCK, GrowthRate.FAST)
        add(223, "Remoraid", PokemonType.WATER)
        add(226, "Mantine", PokemonType.WATER, PokemonType.FLYING, GrowthRate.SLOW)
        add(227, "Skarmory", PokemonType.STEEL, PokemonType.FLYING, GrowthRate.SLOW)
        add(228, "Houndour", PokemonType.DARK, PokemonType.FIRE, GrowthRate.SLOW)
        add(235, "Smeargle", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(238, "Smoochum", PokemonType.ICE, PokemonType.PSYCHIC)
        add(239, "Elekid", PokemonType.ELECTRIC)
        add(240, "Magby", PokemonType.FIRE)
        add(241, "Miltank", PokemonType.NORMAL, null, GrowthRate.SLOW)
        add(246, "Larvitar", PokemonType.ROCK, PokemonType.GROUND, GrowthRate.SLOW)
        add(249, "Lugia", PokemonType.PSYCHIC, PokemonType.FLYING, GrowthRate.SLOW)
        add(250, "Ho-Oh", PokemonType.FIRE, PokemonType.FLYING, GrowthRate.SLOW)

        // Gen 3 (#252..#386)
        add(252, "Treecko", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(255, "Torchic", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(258, "Mudkip", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(263, "Zigzagoon", PokemonType.NORMAL)
        add(276, "Taillow", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(280, "Ralts", PokemonType.PSYCHIC, PokemonType.FAIRY, GrowthRate.SLOW)
        add(285, "Shroomish", PokemonType.GRASS, null, GrowthRate.FLUCTUATING)
        add(300, "Skitty", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(302, "Sableye", PokemonType.DARK, PokemonType.GHOST, GrowthRate.MEDIUM_SLOW)
        add(304, "Aron", PokemonType.STEEL, PokemonType.ROCK, GrowthRate.SLOW)
        add(311, "Plusle", PokemonType.ELECTRIC)
        add(312, "Minun", PokemonType.ELECTRIC)
        add(320, "Wailmer", PokemonType.WATER, null, GrowthRate.FLUCTUATING)
        add(324, "Torkoal", PokemonType.FIRE)
        add(327, "Spinda", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(333, "Swablu", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.ERRATIC)
        add(349, "Feebas", PokemonType.WATER, null, GrowthRate.ERRATIC)
        add(351, "Castform", PokemonType.NORMAL)
        add(352, "Kecleon", PokemonType.NORMAL, null, GrowthRate.MEDIUM_SLOW)
        add(355, "Duskull", PokemonType.GHOST, null, GrowthRate.FAST)
        add(357, "Tropius", PokemonType.GRASS, PokemonType.FLYING, GrowthRate.SLOW)
        add(359, "Absol", PokemonType.DARK, null, GrowthRate.MEDIUM_SLOW)
        add(361, "Snorunt", PokemonType.ICE)
        add(371, "Bagon", PokemonType.DRAGON, null, GrowthRate.SLOW)
        add(374, "Beldum", PokemonType.STEEL, PokemonType.PSYCHIC, GrowthRate.SLOW)
        add(384, "Rayquaza", PokemonType.DRAGON, PokemonType.FLYING, GrowthRate.SLOW)

        // Gen 4 (#387..#493)
        add(387, "Turtwig", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(390, "Chimchar", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(393, "Piplup", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(396, "Starly", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(399, "Bidoof", PokemonType.NORMAL)
        add(403, "Shinx", PokemonType.ELECTRIC, null, GrowthRate.MEDIUM_SLOW)
        add(415, "Combee", PokemonType.BUG, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(417, "Pachirisu", PokemonType.ELECTRIC)
        add(418, "Buizel", PokemonType.WATER)
        add(425, "Drifloon", PokemonType.GHOST, PokemonType.FLYING, GrowthRate.FLUCTUATING)
        add(427, "Buneary", PokemonType.NORMAL)
        add(436, "Bronzor", PokemonType.STEEL, PokemonType.PSYCHIC)
        add(441, "Chatot", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(442, "Spiritomb", PokemonType.GHOST, PokemonType.DARK)
        add(443, "Gible", PokemonType.DRAGON, PokemonType.GROUND, GrowthRate.SLOW)
        add(446, "Munchlax", PokemonType.NORMAL, null, GrowthRate.SLOW)
        add(447, "Riolu", PokemonType.FIGHTING, null, GrowthRate.MEDIUM_SLOW)
        add(448, "Lucario", PokemonType.FIGHTING, PokemonType.STEEL, GrowthRate.MEDIUM_SLOW)
        add(453, "Croagunk", PokemonType.POISON, PokemonType.FIGHTING)
        add(456, "Finneon", PokemonType.WATER, null, GrowthRate.ERRATIC)
        add(459, "Snover", PokemonType.GRASS, PokemonType.ICE, GrowthRate.SLOW)
        add(470, "Leafeon", PokemonType.GRASS)
        add(471, "Glaceon", PokemonType.ICE)
        add(479, "Rotom", PokemonType.ELECTRIC, PokemonType.GHOST)
        add(493, "Arceus", PokemonType.NORMAL, null, GrowthRate.SLOW)

        // Gen 5 (#494..#649)
        add(495, "Snivy", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(498, "Tepig", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(501, "Oshawott", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(506, "Lillipup", PokemonType.NORMAL, null, GrowthRate.MEDIUM_SLOW)
        add(531, "Audino", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(546, "Cottonee", PokemonType.GRASS, PokemonType.FAIRY)
        add(551, "Sandile", PokemonType.GROUND, PokemonType.DARK, GrowthRate.MEDIUM_SLOW)
        add(570, "Zorua", PokemonType.DARK, null, GrowthRate.MEDIUM_SLOW)
        add(572, "Minccino", PokemonType.NORMAL, null, GrowthRate.FAST)
        add(587, "Emolga", PokemonType.ELECTRIC, PokemonType.FLYING)
        add(607, "Litwick", PokemonType.GHOST, PokemonType.FIRE, GrowthRate.MEDIUM_SLOW)
        add(610, "Axew", PokemonType.DRAGON, null, GrowthRate.SLOW)
        add(633, "Deino", PokemonType.DARK, PokemonType.DRAGON, GrowthRate.SLOW)
        add(636, "Larvesta", PokemonType.BUG, PokemonType.FIRE, GrowthRate.SLOW)

        // Gen 6 (#650..#721)
        add(650, "Chespin", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(653, "Fennekin", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(656, "Froakie", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(661, "Fletchling", PokemonType.NORMAL, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(677, "Espurr", PokemonType.PSYCHIC)
        add(679, "Honedge", PokemonType.STEEL, PokemonType.GHOST)
        add(700, "Sylveon", PokemonType.FAIRY)
        add(702, "Dedenne", PokemonType.ELECTRIC, PokemonType.FAIRY)
        add(704, "Goomy", PokemonType.DRAGON, null, GrowthRate.SLOW)

        // Gen 7 (#722..#809)
        add(722, "Rowlet", PokemonType.GRASS, PokemonType.FLYING, GrowthRate.MEDIUM_SLOW)
        add(725, "Litten", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(728, "Popplio", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(742, "Cutiefly", PokemonType.BUG, PokemonType.FAIRY)
        add(744, "Rockruff", PokemonType.ROCK)
        add(777, "Togedemaru", PokemonType.ELECTRIC, PokemonType.STEEL)
        add(778, "Mimikyu", PokemonType.GHOST, PokemonType.FAIRY)
        add(782, "Jangmo-o", PokemonType.DRAGON, null, GrowthRate.SLOW)

        // Gen 8 (#810..#905)
        add(810, "Grookey", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(813, "Scorbunny", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(816, "Sobble", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(821, "Rookidee", PokemonType.FLYING, null, GrowthRate.MEDIUM_SLOW)
        add(831, "Wooloo", PokemonType.NORMAL)
        add(835, "Yamper", PokemonType.ELECTRIC, null, GrowthRate.FAST)
        add(848, "Toxel", PokemonType.ELECTRIC, PokemonType.POISON, GrowthRate.MEDIUM_SLOW)
        add(868, "Milcery", PokemonType.FAIRY)
        add(877, "Morpeko", PokemonType.ELECTRIC, PokemonType.DARK)
        add(885, "Dreepy", PokemonType.DRAGON, PokemonType.GHOST, GrowthRate.SLOW)

        // Gen 9 (#906..#1025)
        add(906, "Sprigatito", PokemonType.GRASS, null, GrowthRate.MEDIUM_SLOW)
        add(909, "Fuecoco", PokemonType.FIRE, null, GrowthRate.MEDIUM_SLOW)
        add(912, "Quaxly", PokemonType.WATER, null, GrowthRate.MEDIUM_SLOW)
        add(915, "Lechonk", PokemonType.NORMAL)
        add(921, "Pawmi", PokemonType.ELECTRIC)
        add(926, "Fidough", PokemonType.FAIRY, null, GrowthRate.MEDIUM_SLOW)
        add(935, "Charcadet", PokemonType.FIRE, null, GrowthRate.SLOW)
        add(957, "Tinkatink", PokemonType.FAIRY, PokemonType.STEEL, GrowthRate.MEDIUM_SLOW)
        add(979, "Annihilape", PokemonType.FIGHTING, PokemonType.GHOST, GrowthRate.MEDIUM_FAST)
        add(996, "Frigibax", PokemonType.DRAGON, PokemonType.ICE, GrowthRate.SLOW)
        add(1000, "Gholdengo", PokemonType.STEEL, PokemonType.GHOST, GrowthRate.SLOW)
        add(1024, "Terapagos", PokemonType.NORMAL, null, GrowthRate.SLOW)

        loadEmbeddedNationalDex()
    }

    private fun MutableMap<Int, SpeciesMetadata>.loadEmbeddedNationalDex() {
        val stream = NationalDexCatalog::class.java.getResourceAsStream("/national_dex_1025.tsv") ?: return
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty()) return@forEach
                val parts = line.split('|')
                if (parts.size < 8) return@forEach
                val dex = parts[0].toIntOrNull() ?: return@forEach
                val name = parts[1]
                val gen = parts[2].toIntOrNull() ?: generationForDex(dex)
                val primary = runCatching { PokemonType.valueOf(parts[3]) }.getOrNull() ?: return@forEach
                val secondary = parts[4].takeIf { it.isNotEmpty() }?.let {
                    runCatching { PokemonType.valueOf(it) }.getOrNull()
                }
                val growth = runCatching { GrowthRate.valueOf(parts[5]) }.getOrDefault(GrowthRate.MEDIUM_FAST)
                val stage = parts[6].toIntOrNull() ?: 0
                val isLegendary = parts[7] == "1"
                put(
                    dex,
                    SpeciesMetadata(
                        dexNumber = dex,
                        name = name,
                        generation = gen,
                        primaryType = primary,
                        secondaryType = secondary,
                        growthRate = growth,
                        evolutionStage = stage,
                        isLegendaryOrMythical = isLegendary
                    )
                )
            }
        }
    }

    fun generationForDex(dexNumber: Int): Int = when (dexNumber) {
        in 1..151 -> 1
        in 152..251 -> 2
        in 252..386 -> 3
        in 387..493 -> 4
        in 494..649 -> 5
        in 650..721 -> 6
        in 722..809 -> 7
        in 810..905 -> 8
        else -> 9
    }

    fun lookup(dexNumber: Int): SpeciesMetadata {
        val safeDex = dexNumber.coerceIn(MIN_DEX, MAX_DEX)
        return curatedEntries[safeDex] ?: SpeciesMetadata(
            dexNumber = safeDex,
            name = "Companion #$safeDex",
            generation = generationForDex(safeDex),
            primaryType = fallbackTypeForDex(safeDex),
            secondaryType = null,
            growthRate = GrowthRate.MEDIUM_FAST
        )
    }

    fun findByName(name: String): SpeciesMetadata? {
        val normalized = name.trim().lowercase()
        return curatedEntries.values.firstOrNull { it.name.lowercase() == normalized }
    }

    fun allCurated(): List<SpeciesMetadata> = curatedEntries.values.sortedBy { it.dexNumber }

    fun allSpecies(): List<SpeciesMetadata> =
        (MIN_DEX..MAX_DEX).map { lookup(it) }

    /**
     * Allows loading an external JSON array of SpeciesMetadata (e.g. full 1..1025 dump)
     * at runtime without bloating the APK.
     */
    fun loadSupplementalCatalog(jsonPayload: String): Int {
        val entries = json.decodeFromString<List<SpeciesMetadata>>(jsonPayload)
        entries.forEach { curatedEntries[it.dexNumber] = it }
        return entries.size
    }

    fun expForLevel(level: Int, growthRate: GrowthRate = GrowthRate.MEDIUM_FAST): Long {
        val n = level.coerceIn(1, 100).toLong()
        if (n <= 1L) return 0L
        return when (growthRate) {
            GrowthRate.FAST -> (4L * n * n * n) / 5L
            GrowthRate.MEDIUM_FAST -> n * n * n
            GrowthRate.MEDIUM_SLOW -> ((6L * n * n * n) / 5L - 15L * n * n + 100L * n - 140L).coerceAtLeast(0L)
            GrowthRate.SLOW -> (5L * n * n * n) / 4L
            GrowthRate.ERRATIC -> when {
                n < 50 -> (n * n * n * (100L - n)) / 50L
                n < 68 -> (n * n * n * (150L - n)) / 100L
                n < 98 -> (n * n * n * ((1911L - 10L * n) / 3L)) / 500L
                else -> (n * n * n * (160L - n)) / 100L
            }
            GrowthRate.FLUCTUATING -> when {
                n < 15 -> n * n * n * (((n + 1L) / 3L) + 24L) / 50L
                n < 36 -> n * n * n * (n + 14L) / 50L
                else -> n * n * n * ((n / 2L) + 32L) / 50L
            }
        }
    }

    fun createPokemon(
        dexNumber: Int,
        level: Int = 5,
        nickname: String? = null,
        isShiny: Boolean = false,
        format: PokemonFormat = PokemonFormat.SIMULATED,
        source: String = "PKWalker",
        rawPayloadBase64: String? = null,
        otName: String = "",
        otId: Int = 0,
        otSecretId: Int = 0,
        formId: Int? = null,
        formName: String? = null,
        gender: CompanionGender? = null,
        rng: Random = Random.Default
    ): WalkerPokemon {
        val meta = lookup(dexNumber)
        val safeLevel = level.coerceIn(1, 100)
        val pid = generatePid(isShiny = isShiny, tid = otId, sid = otSecretId, rng = rng)
        val nature = BattleDataCatalog.natureById((pid % 25L).toInt()).name
        val ability = BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        val ivs = StatSpread(
            hp = rng.nextInt(32),
            atk = rng.nextInt(32),
            def = rng.nextInt(32),
            spAtk = rng.nextInt(32),
            spDef = rng.nextInt(32),
            speed = rng.nextInt(32)
        )
        val moves = BattleDataCatalog.defaultMovesFor(meta.dexNumber, safeLevel)
        val resolvedGender = gender?.takeIf { it != CompanionGender.UNKNOWN }
            ?: FormAndGenderCatalog.genderForSpecies(meta.dexNumber, rng)
        val (resolvedFormId, catalogFormName) = if (formId != null) {
            formId to (formName ?: FormAndGenderCatalog.formNameFor(meta.dexNumber, formId))
        } else {
            val (rolledId, rolledName) = FormAndGenderCatalog.randomFormFor(meta.dexNumber, rng)
            rolledId to (formName ?: rolledName)
        }
        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            formId = resolvedFormId,
            nickname = nickname?.takeIf { it.isNotBlank() } ?: meta.name,
            speciesName = meta.name,
            level = safeLevel,
            experience = expForLevel(safeLevel, meta.growthRate),
            friendship = 70,
            isShiny = isShiny,
            types = meta.types,
            generation = meta.generation,
            originFormat = format,
            originSource = source,
            rawPayloadBase64 = rawPayloadBase64,
            otName = otName,
            otId = otId,
            otSecretId = otSecretId,
            pid = pid,
            nature = nature,
            ability = ability,
            ivs = ivs,
            evs = StatSpread(),
            moves = moves,
            gender = resolvedGender,
            formName = catalogFormName
        )
    }

    /**
     * Populates missing moves, ability, nature, PID, gender, form label, and OT on companions migrated
     * from earlier PKWalker releases without overwriting existing customized values.
     */
    fun hydrateCompanion(
        pokemon: WalkerPokemon,
        defaultOt: String = "",
        defaultTid: Int = 0,
        defaultSid: Int = 0
    ): WalkerPokemon {
        val meta = lookup(pokemon.speciesId)
        val seed = kotlin.math.abs(pokemon.id.hashCode()).toLong() + pokemon.speciesId.toLong()
        val seededRng = Random(seed)
        val pid = if (pokemon.pid != 0L) pokemon.pid else generatePid(
            isShiny = pokemon.isShiny,
            tid = defaultTid,
            sid = defaultSid,
            rng = seededRng
        )
        val nature = pokemon.nature.takeIf { it.isNotBlank() }
            ?: BattleDataCatalog.natureById((pid % 25L).toInt()).name
        val ability = pokemon.ability.takeIf { it.isNotBlank() }
            ?: BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        val moves = pokemon.moves.ifEmpty {
            BattleDataCatalog.defaultMovesFor(meta.dexNumber, pokemon.level)
        }
        val ot = pokemon.otName.ifBlank { defaultOt }
        val tid = if (pokemon.otName.isBlank() && defaultTid != 0) defaultTid else pokemon.otId
        val sid = if (pokemon.otName.isBlank() && defaultSid != 0) defaultSid else pokemon.otSecretId
        val resolvedGender = if (pokemon.gender != CompanionGender.UNKNOWN) {
            pokemon.gender
        } else {
            FormAndGenderCatalog.genderForSpecies(meta.dexNumber, seededRng)
        }
        val resolvedFormName = pokemon.formName
            ?: FormAndGenderCatalog.formNameFor(meta.dexNumber, pokemon.formId)
        return pokemon.copy(
            pid = pid,
            nature = nature,
            ability = ability,
            moves = moves,
            otName = ot,
            otId = tid,
            otSecretId = sid,
            gender = resolvedGender,
            formName = resolvedFormName
        )
    }

    fun generatePid(
        isShiny: Boolean,
        tid: Int,
        sid: Int,
        rng: Random = Random.Default
    ): Long {
        val high = rng.nextInt(0x10000).toLong()
        val low = if (isShiny) {
            (tid.toLong() and 0xFFFFL) xor (sid.toLong() and 0xFFFFL) xor high
        } else {
            var candidate = rng.nextInt(0x10000).toLong()
            if ((((high xor candidate) xor ((tid.toLong() and 0xFFFFL) xor (sid.toLong() and 0xFFFFL))) < 16L)) {
                candidate = candidate xor 0x0020L
            }
            candidate
        }
        return ((high shl 16) or (low and 0xFFFFL)) and 0xFFFFFFFFL
    }

    fun defaultStarterBox(): List<WalkerPokemon> = listOf(
        createPokemon(dexNumber = 25, level = 10, nickname = "Sparky", source = "Starter Box", rng = Random(25)),
        createPokemon(dexNumber = 155, level = 5, source = "Starter Box", rng = Random(155)),
        createPokemon(dexNumber = 133, level = 8, source = "Starter Box", rng = Random(133)),
        createPokemon(dexNumber = 906, level = 5, source = "Starter Box", rng = Random(906))
    )

    private fun fallbackTypeForDex(dexNumber: Int): PokemonType {
        val values = PokemonType.entries
        return values[dexNumber % values.size]
    }
}
