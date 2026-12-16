package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.CourseItemDrop
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerItem
import kotlin.random.Random

data class TmHmDefinition(
    val itemId: Int,
    val code: String,
    val moveName: String,
    val isHm: Boolean,
    val moveType: PokemonType,
    val shopPriceWatts: Int,
    val dowsingMinSteps: Int,
    val dowsingWeight: Int
) {
    val itemName: String get() = "$code $moveName"
    val category: String get() = if (isHm) "HM" else "TM"
}

/**
 * Complete catalog of Generation VII TMs (TM01–TM100) and Generation VI HMs (HM01–HM07).
 * Every move resolves in [BattleDataCatalog.findMove] for 3v3 Route Battles.
 */
object TmHmCatalog {

    private fun tm(num: Int, moveName: String): TmHmDefinition {
        val def = BattleDataCatalog.findMove(moveName)
            ?: error("Missing move definition in BattleDataCatalog for TM$num: $moveName")
        val price = when {
            def.power >= 100 -> 200
            def.power >= 80 -> 150
            def.power >= 55 -> 100
            else -> 60
        }
        val minSteps = when {
            def.power >= 100 -> 2500
            def.power >= 80 -> 1500
            def.power >= 55 -> 800
            else -> 400
        }
        val weight = when {
            def.power >= 100 -> 3
            def.power >= 80 -> 5
            def.power >= 55 -> 7
            else -> 9
        }
        return TmHmDefinition(
            itemId = 600 + num,
            code = "TM${num.toString().padStart(2, '0')}",
            moveName = def.name,
            isHm = false,
            moveType = def.type,
            shopPriceWatts = price,
            dowsingMinSteps = minSteps,
            dowsingWeight = weight
        )
    }

    private fun hm(num: Int, moveName: String): TmHmDefinition {
        val def = BattleDataCatalog.findMove(moveName)
            ?: error("Missing move definition in BattleDataCatalog for HM$num: $moveName")
        return TmHmDefinition(
            itemId = 700 + num,
            code = "HM${num.toString().padStart(2, '0')}",
            moveName = def.name,
            isHm = true,
            moveType = def.type,
            shopPriceWatts = 120,
            dowsingMinSteps = 1000,
            dowsingWeight = 5
        )
    }

    val allTms: List<TmHmDefinition> = listOf(
        tm(1, "Work Up"),
        tm(2, "Dragon Claw"),
        tm(3, "Psyshock"),
        tm(4, "Calm Mind"),
        tm(5, "Roar"),
        tm(6, "Toxic"),
        tm(7, "Hail"),
        tm(8, "Bulk Up"),
        tm(9, "Venoshock"),
        tm(10, "Hidden Power"),
        tm(11, "Sunny Day"),
        tm(12, "Taunt"),
        tm(13, "Ice Beam"),
        tm(14, "Blizzard"),
        tm(15, "Hyper Beam"),
        tm(16, "Light Screen"),
        tm(17, "Protect"),
        tm(18, "Rain Dance"),
        tm(19, "Roost"),
        tm(20, "Safeguard"),
        tm(21, "Frustration"),
        tm(22, "Solar Beam"),
        tm(23, "Smack Down"),
        tm(24, "Thunderbolt"),
        tm(25, "Thunder"),
        tm(26, "Earthquake"),
        tm(27, "Return"),
        tm(28, "Leech Life"),
        tm(29, "Psychic"),
        tm(30, "Shadow Ball"),
        tm(31, "Brick Break"),
        tm(32, "Double Team"),
        tm(33, "Reflect"),
        tm(34, "Sludge Wave"),
        tm(35, "Flamethrower"),
        tm(36, "Sludge Bomb"),
        tm(37, "Sandstorm"),
        tm(38, "Fire Blast"),
        tm(39, "Rock Tomb"),
        tm(40, "Aerial Ace"),
        tm(41, "Torment"),
        tm(42, "Facade"),
        tm(43, "Flame Charge"),
        tm(44, "Rest"),
        tm(45, "Attract"),
        tm(46, "Thief"),
        tm(47, "Low Sweep"),
        tm(48, "Round"),
        tm(49, "Echoed Voice"),
        tm(50, "Overheat"),
        tm(51, "Steel Wing"),
        tm(52, "Focus Blast"),
        tm(53, "Energy Ball"),
        tm(54, "False Swipe"),
        tm(55, "Scald"),
        tm(56, "Fling"),
        tm(57, "Charge Beam"),
        tm(58, "Sky Drop"),
        tm(59, "Brutal Swing"),
        tm(60, "Quash"),
        tm(61, "Will-O-Wisp"),
        tm(62, "Acrobatics"),
        tm(63, "Embargo"),
        tm(64, "Explosion"),
        tm(65, "Shadow Claw"),
        tm(66, "Payback"),
        tm(67, "Smart Strike"),
        tm(68, "Giga Impact"),
        tm(69, "Rock Polish"),
        tm(70, "Aurora Veil"),
        tm(71, "Stone Edge"),
        tm(72, "Volt Switch"),
        tm(73, "Thunder Wave"),
        tm(74, "Gyro Ball"),
        tm(75, "Swords Dance"),
        tm(76, "Fly"),
        tm(77, "Psych Up"),
        tm(78, "Bulldoze"),
        tm(79, "Frost Breath"),
        tm(80, "Rock Slide"),
        tm(81, "X-Scissor"),
        tm(82, "Dragon Tail"),
        tm(83, "Infestation"),
        tm(84, "Poison Jab"),
        tm(85, "Dream Eater"),
        tm(86, "Grass Knot"),
        tm(87, "Swagger"),
        tm(88, "Sleep Talk"),
        tm(89, "U-turn"),
        tm(90, "Substitute"),
        tm(91, "Flash Cannon"),
        tm(92, "Trick Room"),
        tm(93, "Wild Charge"),
        tm(94, "Surf"),
        tm(95, "Snarl"),
        tm(96, "Nature Power"),
        tm(97, "Dark Pulse"),
        tm(98, "Waterfall"),
        tm(99, "Dazzling Gleam"),
        tm(100, "Confide")
    )

    val allHms: List<TmHmDefinition> = listOf(
        hm(1, "Cut"),
        hm(2, "Fly"),
        hm(3, "Surf"),
        hm(4, "Strength"),
        hm(5, "Waterfall"),
        hm(6, "Rock Smash"),
        hm(7, "Dive")
    )

    val allTmHms: List<TmHmDefinition> = allTms + allHms

    private val byItemName: Map<String, TmHmDefinition> = allTmHms.associateBy { it.itemName.lowercase() }
    private val byCode: Map<String, TmHmDefinition> = allTmHms.associateBy { it.code.lowercase() }

    fun findByItemName(name: String): TmHmDefinition? {
        val clean = name.trim().lowercase()
        return byItemName[clean] ?: byCode[clean.substringBefore(' ')]
    }

    fun findByCode(code: String): TmHmDefinition? = byCode[code.trim().lowercase()]

    fun isTmOrHm(name: String): Boolean = findByItemName(name) != null

    fun dowsingDrops(course: Course, steps: Int): List<CourseItemDrop> {
        val affinity = course.weatherBonusType
        val pool = allTmHms.filter { steps >= it.dowsingMinSteps }
            .ifEmpty { allTmHms.filter { it.dowsingMinSteps <= 800 } }
        return pool.map { def ->
            val bonusWeight = if (def.moveType == affinity) def.dowsingWeight * 3 else def.dowsingWeight
            CourseItemDrop(
                itemId = def.itemId,
                name = def.itemName,
                category = def.category,
                minSteps = def.dowsingMinSteps,
                weight = bonusWeight
            )
        }
    }

    fun pickGiftTmHm(
        course: Course,
        stepsInCurrentHour: Int,
        rng: Random = Random.Default
    ): WalkerItem {
        val drops = dowsingDrops(course, stepsInCurrentHour)
        val total = drops.sumOf { it.weight }.coerceAtLeast(1)
        var roll = rng.nextInt(total)
        val picked = drops.firstOrNull { drop ->
            roll -= drop.weight
            roll < 0
        } ?: drops.first()
        return WalkerItem(
            itemId = picked.itemId,
            name = picked.name,
            category = picked.category,
            quantity = 1
        )
    }
}
