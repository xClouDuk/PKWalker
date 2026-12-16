package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.PokemonType
import kotlin.random.Random

enum class MoveCategory {
    PHYSICAL,
    SPECIAL,
    STATUS
}

data class MoveDefinition(
    val id: Int,
    val name: String,
    val type: PokemonType,
    val category: MoveCategory,
    val power: Int,
    val accuracy: Int = 100,
    val maxPp: Int = 20,
    val priority: Int = 0
)

data class LearnsetEntry(
    val learnLevel: Int,
    val moveName: String
)

data class NatureDefinition(
    val id: Int,
    val name: String,
    val boostedStat: String? = null,
    val loweredStat: String? = null
) {
    fun multiplierFor(statKey: String): Double = when (statKey) {
        boostedStat -> 1.1
        loweredStat -> 0.9
        else -> 1.0
    }
}

data class AbilityEntry(
    val id: Int,
    val name: String
)

/**
 * Provides Gen IX / latest-available moves, level-up learnsets, natures, abilities,
 * and complete 18-type effectiveness calculations across Dex #1..#1025.
 */
object BattleDataCatalog {

    val allMoves: List<MoveDefinition> = listOf(
        // Normal
        MoveDefinition(1, "Pound", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40, 100, 35),
        MoveDefinition(10, "Scratch", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40, 100, 35),
        MoveDefinition(33, "Tackle", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40, 100, 35),
        MoveDefinition(34, "Body Slam", PokemonType.NORMAL, MoveCategory.PHYSICAL, 85, 100, 15),
        MoveDefinition(36, "Take Down", PokemonType.NORMAL, MoveCategory.PHYSICAL, 90, 85, 20),
        MoveDefinition(38, "Double-Edge", PokemonType.NORMAL, MoveCategory.PHYSICAL, 120, 100, 15),
        MoveDefinition(39, "Tail Whip", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 30),
        MoveDefinition(45, "Growl", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 40),
        MoveDefinition(98, "Quick Attack", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40, 100, 30, priority = 1),
        MoveDefinition(104, "Double Team", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 15),
        MoveDefinition(129, "Swift", PokemonType.NORMAL, MoveCategory.SPECIAL, 60, 100, 20),
        MoveDefinition(150, "Splash", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 40),
        MoveDefinition(163, "Slash", PokemonType.NORMAL, MoveCategory.PHYSICAL, 70, 100, 20),
        MoveDefinition(175, "Flail", PokemonType.NORMAL, MoveCategory.PHYSICAL, 45, 100, 15),
        MoveDefinition(216, "Return", PokemonType.NORMAL, MoveCategory.PHYSICAL, 75, 100, 20),
        MoveDefinition(304, "Hyper Voice", PokemonType.NORMAL, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(343, "Covet", PokemonType.NORMAL, MoveCategory.PHYSICAL, 60, 100, 25),
        MoveDefinition(364, "Feint", PokemonType.NORMAL, MoveCategory.PHYSICAL, 30, 100, 10, priority = 2),
        MoveDefinition(416, "Giga Impact", PokemonType.NORMAL, MoveCategory.PHYSICAL, 150, 90, 5),
        MoveDefinition(589, "Play Nice", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(851, "Tera Blast", PokemonType.NORMAL, MoveCategory.SPECIAL, 80, 100, 10),
        MoveDefinition(14, "Swords Dance", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(15, "Cut", PokemonType.NORMAL, MoveCategory.PHYSICAL, 50, 95, 30),
        MoveDefinition(46, "Roar", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(63, "Hyper Beam", PokemonType.NORMAL, MoveCategory.SPECIAL, 150, 90, 5),
        MoveDefinition(70, "Strength", PokemonType.NORMAL, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(153, "Explosion", PokemonType.NORMAL, MoveCategory.PHYSICAL, 250, 100, 5),
        MoveDefinition(164, "Substitute", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(182, "Protect", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 10, priority = 4),
        MoveDefinition(206, "False Swipe", PokemonType.NORMAL, MoveCategory.PHYSICAL, 40, 100, 40),
        MoveDefinition(207, "Swagger", PokemonType.NORMAL, MoveCategory.STATUS, 0, 85, 15),
        MoveDefinition(213, "Attract", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 15),
        MoveDefinition(214, "Sleep Talk", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(218, "Frustration", PokemonType.NORMAL, MoveCategory.PHYSICAL, 75, 100, 20),
        MoveDefinition(219, "Safeguard", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 25),
        MoveDefinition(237, "Hidden Power", PokemonType.NORMAL, MoveCategory.SPECIAL, 60, 100, 15),
        MoveDefinition(244, "Psych Up", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(263, "Facade", PokemonType.NORMAL, MoveCategory.PHYSICAL, 70, 100, 20),
        MoveDefinition(267, "Nature Power", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(496, "Round", PokemonType.NORMAL, MoveCategory.SPECIAL, 60, 100, 15),
        MoveDefinition(497, "Echoed Voice", PokemonType.NORMAL, MoveCategory.SPECIAL, 40, 100, 15),
        MoveDefinition(526, "Work Up", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 30),
        MoveDefinition(590, "Confide", PokemonType.NORMAL, MoveCategory.STATUS, 0, 100, 20),

        // Electric
        MoveDefinition(84, "Thunder Shock", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 40, 100, 30),
        MoveDefinition(85, "Thunderbolt", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 90, 100, 15),
        MoveDefinition(86, "Thunder Wave", PokemonType.ELECTRIC, MoveCategory.STATUS, 0, 90, 20),
        MoveDefinition(87, "Thunder", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 110, 70, 10),
        MoveDefinition(209, "Spark", PokemonType.ELECTRIC, MoveCategory.PHYSICAL, 65, 100, 20),
        MoveDefinition(351, "Shock Wave", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 60, 100, 20),
        MoveDefinition(435, "Discharge", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 80, 100, 15),
        MoveDefinition(486, "Electro Ball", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 65, 100, 10),
        MoveDefinition(528, "Wild Charge", PokemonType.ELECTRIC, MoveCategory.PHYSICAL, 90, 100, 15),
        MoveDefinition(609, "Nuzzle", PokemonType.ELECTRIC, MoveCategory.PHYSICAL, 20, 100, 20),
        MoveDefinition(451, "Charge Beam", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 50, 90, 10),
        MoveDefinition(521, "Volt Switch", PokemonType.ELECTRIC, MoveCategory.SPECIAL, 70, 100, 20),

        // Grass
        MoveDefinition(22, "Vine Whip", PokemonType.GRASS, MoveCategory.PHYSICAL, 45, 100, 25),
        MoveDefinition(73, "Leech Seed", PokemonType.GRASS, MoveCategory.STATUS, 0, 90, 10),
        MoveDefinition(75, "Razor Leaf", PokemonType.GRASS, MoveCategory.PHYSICAL, 55, 95, 25),
        MoveDefinition(76, "Solar Beam", PokemonType.GRASS, MoveCategory.SPECIAL, 120, 100, 10),
        MoveDefinition(79, "Sleep Powder", PokemonType.GRASS, MoveCategory.STATUS, 0, 75, 15),
        MoveDefinition(202, "Giga Drain", PokemonType.GRASS, MoveCategory.SPECIAL, 75, 100, 10),
        MoveDefinition(345, "Magical Leaf", PokemonType.GRASS, MoveCategory.SPECIAL, 60, 100, 20),
        MoveDefinition(402, "Seed Bomb", PokemonType.GRASS, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(412, "Energy Ball", PokemonType.GRASS, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(438, "Power Whip", PokemonType.GRASS, MoveCategory.PHYSICAL, 120, 85, 10),
        MoveDefinition(670, "Leafage", PokemonType.GRASS, MoveCategory.PHYSICAL, 40, 100, 40),
        MoveDefinition(885, "Trailblaze", PokemonType.GRASS, MoveCategory.PHYSICAL, 50, 100, 20),
        MoveDefinition(447, "Grass Knot", PokemonType.GRASS, MoveCategory.SPECIAL, 80, 100, 20),

        // Fire
        MoveDefinition(52, "Ember", PokemonType.FIRE, MoveCategory.SPECIAL, 40, 100, 25),
        MoveDefinition(53, "Flamethrower", PokemonType.FIRE, MoveCategory.SPECIAL, 90, 100, 15),
        MoveDefinition(126, "Fire Blast", PokemonType.FIRE, MoveCategory.SPECIAL, 110, 85, 5),
        MoveDefinition(172, "Flame Wheel", PokemonType.FIRE, MoveCategory.PHYSICAL, 60, 100, 25),
        MoveDefinition(257, "Heat Wave", PokemonType.FIRE, MoveCategory.SPECIAL, 95, 90, 10),
        MoveDefinition(394, "Flare Blitz", PokemonType.FIRE, MoveCategory.PHYSICAL, 120, 100, 15),
        MoveDefinition(424, "Fire Fang", PokemonType.FIRE, MoveCategory.PHYSICAL, 65, 95, 15),
        MoveDefinition(481, "Flame Burst", PokemonType.FIRE, MoveCategory.SPECIAL, 70, 100, 15),
        MoveDefinition(488, "Flame Charge", PokemonType.FIRE, MoveCategory.PHYSICAL, 50, 100, 20),
        MoveDefinition(241, "Sunny Day", PokemonType.FIRE, MoveCategory.STATUS, 0, 100, 5),
        MoveDefinition(261, "Will-O-Wisp", PokemonType.FIRE, MoveCategory.STATUS, 0, 85, 15),
        MoveDefinition(315, "Overheat", PokemonType.FIRE, MoveCategory.SPECIAL, 130, 90, 5),

        // Water
        MoveDefinition(55, "Water Gun", PokemonType.WATER, MoveCategory.SPECIAL, 40, 100, 25),
        MoveDefinition(56, "Hydro Pump", PokemonType.WATER, MoveCategory.SPECIAL, 110, 80, 5),
        MoveDefinition(57, "Surf", PokemonType.WATER, MoveCategory.SPECIAL, 90, 100, 15),
        MoveDefinition(61, "Bubble Beam", PokemonType.WATER, MoveCategory.SPECIAL, 65, 100, 20),
        MoveDefinition(352, "Water Pulse", PokemonType.WATER, MoveCategory.SPECIAL, 60, 100, 20),
        MoveDefinition(401, "Aqua Tail", PokemonType.WATER, MoveCategory.PHYSICAL, 90, 90, 10),
        MoveDefinition(453, "Aqua Jet", PokemonType.WATER, MoveCategory.PHYSICAL, 40, 100, 20, priority = 1),
        MoveDefinition(503, "Scald", PokemonType.WATER, MoveCategory.SPECIAL, 80, 100, 15),
        MoveDefinition(710, "Liquidation", PokemonType.WATER, MoveCategory.PHYSICAL, 85, 100, 10),
        MoveDefinition(127, "Waterfall", PokemonType.WATER, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(240, "Rain Dance", PokemonType.WATER, MoveCategory.STATUS, 0, 100, 5),
        MoveDefinition(291, "Dive", PokemonType.WATER, MoveCategory.PHYSICAL, 80, 100, 10),

        // Flying
        MoveDefinition(16, "Gust", PokemonType.FLYING, MoveCategory.SPECIAL, 40, 100, 35),
        MoveDefinition(17, "Wing Attack", PokemonType.FLYING, MoveCategory.PHYSICAL, 60, 100, 35),
        MoveDefinition(19, "Fly", PokemonType.FLYING, MoveCategory.PHYSICAL, 90, 95, 15),
        MoveDefinition(64, "Peck", PokemonType.FLYING, MoveCategory.PHYSICAL, 35, 100, 35),
        MoveDefinition(332, "Aerial Ace", PokemonType.FLYING, MoveCategory.PHYSICAL, 60, 100, 20),
        MoveDefinition(403, "Air Slash", PokemonType.FLYING, MoveCategory.SPECIAL, 75, 95, 15),
        MoveDefinition(413, "Brave Bird", PokemonType.FLYING, MoveCategory.PHYSICAL, 120, 100, 15),
        MoveDefinition(542, "Hurricane", PokemonType.FLYING, MoveCategory.SPECIAL, 110, 70, 10),
        MoveDefinition(355, "Roost", PokemonType.FLYING, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(507, "Sky Drop", PokemonType.FLYING, MoveCategory.PHYSICAL, 60, 100, 10),
        MoveDefinition(512, "Acrobatics", PokemonType.FLYING, MoveCategory.PHYSICAL, 55, 100, 15),

        // Bug
        MoveDefinition(81, "String Shot", PokemonType.BUG, MoveCategory.STATUS, 0, 95, 40),
        MoveDefinition(324, "Signal Beam", PokemonType.BUG, MoveCategory.SPECIAL, 75, 100, 15),
        MoveDefinition(404, "X-Scissor", PokemonType.BUG, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(405, "Bug Buzz", PokemonType.BUG, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(450, "Bug Bite", PokemonType.BUG, MoveCategory.PHYSICAL, 60, 100, 20),
        MoveDefinition(522, "Struggle Bug", PokemonType.BUG, MoveCategory.SPECIAL, 50, 100, 20),
        MoveDefinition(141, "Leech Life", PokemonType.BUG, MoveCategory.PHYSICAL, 80, 100, 10),
        MoveDefinition(369, "U-turn", PokemonType.BUG, MoveCategory.PHYSICAL, 70, 100, 20),
        MoveDefinition(611, "Infestation", PokemonType.BUG, MoveCategory.SPECIAL, 20, 100, 20),

        // Poison
        MoveDefinition(40, "Poison Sting", PokemonType.POISON, MoveCategory.PHYSICAL, 15, 100, 35),
        MoveDefinition(188, "Sludge Bomb", PokemonType.POISON, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(398, "Poison Jab", PokemonType.POISON, MoveCategory.PHYSICAL, 80, 100, 20),
        MoveDefinition(440, "Cross Poison", PokemonType.POISON, MoveCategory.PHYSICAL, 70, 100, 20),
        MoveDefinition(474, "Venoshock", PokemonType.POISON, MoveCategory.SPECIAL, 65, 100, 10),
        MoveDefinition(92, "Toxic", PokemonType.POISON, MoveCategory.STATUS, 0, 90, 10),
        MoveDefinition(482, "Sludge Wave", PokemonType.POISON, MoveCategory.SPECIAL, 95, 100, 10),

        // Ground
        MoveDefinition(89, "Earthquake", PokemonType.GROUND, MoveCategory.PHYSICAL, 100, 100, 10),
        MoveDefinition(189, "Mud-Slap", PokemonType.GROUND, MoveCategory.SPECIAL, 20, 100, 10),
        MoveDefinition(341, "Mud Shot", PokemonType.GROUND, MoveCategory.SPECIAL, 55, 95, 15),
        MoveDefinition(414, "Earth Power", PokemonType.GROUND, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(523, "Bulldoze", PokemonType.GROUND, MoveCategory.PHYSICAL, 60, 100, 20),
        MoveDefinition(667, "High Horsepower", PokemonType.GROUND, MoveCategory.PHYSICAL, 95, 95, 10),

        // Rock
        MoveDefinition(88, "Rock Throw", PokemonType.ROCK, MoveCategory.PHYSICAL, 50, 90, 15),
        MoveDefinition(157, "Rock Slide", PokemonType.ROCK, MoveCategory.PHYSICAL, 75, 90, 10),
        MoveDefinition(317, "Rock Tomb", PokemonType.ROCK, MoveCategory.PHYSICAL, 60, 95, 15),
        MoveDefinition(408, "Power Gem", PokemonType.ROCK, MoveCategory.SPECIAL, 80, 100, 20),
        MoveDefinition(444, "Stone Edge", PokemonType.ROCK, MoveCategory.PHYSICAL, 100, 80, 5),
        MoveDefinition(201, "Sandstorm", PokemonType.ROCK, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(397, "Rock Polish", PokemonType.ROCK, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(479, "Smack Down", PokemonType.ROCK, MoveCategory.PHYSICAL, 50, 100, 15),

        // Fighting
        MoveDefinition(2, "Karate Chop", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 50, 100, 25),
        MoveDefinition(183, "Mach Punch", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 40, 100, 30, priority = 1),
        MoveDefinition(249, "Rock Smash", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 40, 100, 15),
        MoveDefinition(280, "Brick Break", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 75, 100, 15),
        MoveDefinition(370, "Close Combat", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 120, 100, 5),
        MoveDefinition(396, "Aura Sphere", PokemonType.FIGHTING, MoveCategory.SPECIAL, 80, 100, 20),
        MoveDefinition(409, "Drain Punch", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 75, 100, 10),
        MoveDefinition(339, "Bulk Up", PokemonType.FIGHTING, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(411, "Focus Blast", PokemonType.FIGHTING, MoveCategory.SPECIAL, 120, 70, 5),
        MoveDefinition(490, "Low Sweep", PokemonType.FIGHTING, MoveCategory.PHYSICAL, 65, 100, 20),

        // Psychic
        MoveDefinition(93, "Confusion", PokemonType.PSYCHIC, MoveCategory.SPECIAL, 50, 100, 25),
        MoveDefinition(94, "Psychic", PokemonType.PSYCHIC, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(97, "Agility", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 30),
        MoveDefinition(113, "Light Screen", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 30),
        MoveDefinition(149, "Psywave", PokemonType.PSYCHIC, MoveCategory.SPECIAL, 55, 100, 15),
        MoveDefinition(428, "Zen Headbutt", PokemonType.PSYCHIC, MoveCategory.PHYSICAL, 80, 90, 15),
        MoveDefinition(473, "Psyshock", PokemonType.PSYCHIC, MoveCategory.SPECIAL, 80, 100, 10),
        MoveDefinition(115, "Reflect", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(138, "Dream Eater", PokemonType.PSYCHIC, MoveCategory.SPECIAL, 100, 100, 15),
        MoveDefinition(156, "Rest", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(347, "Calm Mind", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(433, "Trick Room", PokemonType.PSYCHIC, MoveCategory.STATUS, 0, 100, 5, priority = -7),

        // Ghost
        MoveDefinition(122, "Lick", PokemonType.GHOST, MoveCategory.PHYSICAL, 30, 100, 30),
        MoveDefinition(247, "Shadow Ball", PokemonType.GHOST, MoveCategory.SPECIAL, 80, 100, 15),
        MoveDefinition(421, "Shadow Claw", PokemonType.GHOST, MoveCategory.PHYSICAL, 70, 100, 15),
        MoveDefinition(425, "Shadow Sneak", PokemonType.GHOST, MoveCategory.PHYSICAL, 40, 100, 30, priority = 1),
        MoveDefinition(506, "Hex", PokemonType.GHOST, MoveCategory.SPECIAL, 65, 100, 10),

        // Ice
        MoveDefinition(58, "Ice Beam", PokemonType.ICE, MoveCategory.SPECIAL, 90, 100, 10),
        MoveDefinition(59, "Blizzard", PokemonType.ICE, MoveCategory.SPECIAL, 110, 70, 5),
        MoveDefinition(181, "Powder Snow", PokemonType.ICE, MoveCategory.SPECIAL, 40, 100, 25),
        MoveDefinition(196, "Icy Wind", PokemonType.ICE, MoveCategory.SPECIAL, 55, 95, 15),
        MoveDefinition(420, "Ice Shard", PokemonType.ICE, MoveCategory.PHYSICAL, 40, 100, 30, priority = 1),
        MoveDefinition(556, "Icicle Crash", PokemonType.ICE, MoveCategory.PHYSICAL, 85, 90, 10),
        MoveDefinition(258, "Hail", PokemonType.ICE, MoveCategory.STATUS, 0, 100, 10),
        MoveDefinition(524, "Frost Breath", PokemonType.ICE, MoveCategory.SPECIAL, 60, 90, 10),
        MoveDefinition(694, "Aurora Veil", PokemonType.ICE, MoveCategory.STATUS, 0, 100, 20),

        // Dragon
        MoveDefinition(225, "Dragon Breath", PokemonType.DRAGON, MoveCategory.SPECIAL, 60, 100, 20),
        MoveDefinition(337, "Dragon Claw", PokemonType.DRAGON, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(406, "Dragon Pulse", PokemonType.DRAGON, MoveCategory.SPECIAL, 85, 100, 10),
        MoveDefinition(434, "Draco Meteor", PokemonType.DRAGON, MoveCategory.SPECIAL, 130, 90, 5),
        MoveDefinition(530, "Dual Chop", PokemonType.DRAGON, MoveCategory.PHYSICAL, 80, 90, 15),
        MoveDefinition(525, "Dragon Tail", PokemonType.DRAGON, MoveCategory.PHYSICAL, 60, 90, 10, priority = -6),

        // Dark
        MoveDefinition(44, "Bite", PokemonType.DARK, MoveCategory.PHYSICAL, 60, 100, 25),
        MoveDefinition(242, "Crunch", PokemonType.DARK, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(371, "Payback", PokemonType.DARK, MoveCategory.PHYSICAL, 50, 100, 10),
        MoveDefinition(399, "Dark Pulse", PokemonType.DARK, MoveCategory.SPECIAL, 80, 100, 15),
        MoveDefinition(400, "Night Slash", PokemonType.DARK, MoveCategory.PHYSICAL, 70, 100, 15),
        MoveDefinition(555, "Snarl", PokemonType.DARK, MoveCategory.SPECIAL, 55, 95, 15),
        MoveDefinition(168, "Thief", PokemonType.DARK, MoveCategory.PHYSICAL, 60, 100, 25),
        MoveDefinition(259, "Torment", PokemonType.DARK, MoveCategory.STATUS, 0, 100, 15),
        MoveDefinition(269, "Taunt", PokemonType.DARK, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(373, "Embargo", PokemonType.DARK, MoveCategory.STATUS, 0, 100, 15),
        MoveDefinition(374, "Fling", PokemonType.DARK, MoveCategory.PHYSICAL, 50, 100, 10),
        MoveDefinition(511, "Quash", PokemonType.DARK, MoveCategory.STATUS, 0, 100, 15),
        MoveDefinition(693, "Brutal Swing", PokemonType.DARK, MoveCategory.PHYSICAL, 60, 100, 20),

        // Steel
        MoveDefinition(231, "Iron Tail", PokemonType.STEEL, MoveCategory.PHYSICAL, 100, 75, 15),
        MoveDefinition(232, "Metal Claw", PokemonType.STEEL, MoveCategory.PHYSICAL, 50, 95, 35),
        MoveDefinition(418, "Bullet Punch", PokemonType.STEEL, MoveCategory.PHYSICAL, 40, 100, 30, priority = 1),
        MoveDefinition(430, "Flash Cannon", PokemonType.STEEL, MoveCategory.SPECIAL, 80, 100, 10),
        MoveDefinition(442, "Iron Head", PokemonType.STEEL, MoveCategory.PHYSICAL, 80, 100, 15),
        MoveDefinition(211, "Steel Wing", PokemonType.STEEL, MoveCategory.PHYSICAL, 70, 90, 25),
        MoveDefinition(360, "Gyro Ball", PokemonType.STEEL, MoveCategory.PHYSICAL, 75, 100, 5),
        MoveDefinition(684, "Smart Strike", PokemonType.STEEL, MoveCategory.PHYSICAL, 70, 100, 10),

        // Fairy
        MoveDefinition(186, "Sweet Kiss", PokemonType.FAIRY, MoveCategory.STATUS, 0, 75, 10),
        MoveDefinition(204, "Charm", PokemonType.FAIRY, MoveCategory.STATUS, 0, 100, 20),
        MoveDefinition(574, "Disarming Voice", PokemonType.FAIRY, MoveCategory.SPECIAL, 40, 100, 15),
        MoveDefinition(577, "Draining Kiss", PokemonType.FAIRY, MoveCategory.SPECIAL, 50, 100, 10),
        MoveDefinition(583, "Play Rough", PokemonType.FAIRY, MoveCategory.PHYSICAL, 90, 90, 10),
        MoveDefinition(585, "Moonblast", PokemonType.FAIRY, MoveCategory.SPECIAL, 95, 100, 15),
        MoveDefinition(605, "Dazzling Gleam", PokemonType.FAIRY, MoveCategory.SPECIAL, 80, 100, 10)
    )

    private val movesByName: Map<String, MoveDefinition> = allMoves.associateBy { it.name.lowercase() }
    private val movesById: Map<Int, MoveDefinition> = allMoves.associateBy { it.id }

    fun findMove(name: String): MoveDefinition? = movesByName[name.trim().lowercase()]

    fun findMoveById(id: Int): MoveDefinition? = movesById[id]

    fun defaultFallbackMove(type: PokemonType): MoveDefinition = when (type) {
        PokemonType.NORMAL -> findMove("Tackle")!!
        PokemonType.FIRE -> findMove("Ember")!!
        PokemonType.WATER -> findMove("Water Gun")!!
        PokemonType.ELECTRIC -> findMove("Thunder Shock")!!
        PokemonType.GRASS -> findMove("Leafage")!!
        PokemonType.ICE -> findMove("Powder Snow")!!
        PokemonType.FIGHTING -> findMove("Rock Smash")!!
        PokemonType.POISON -> findMove("Poison Sting")!!
        PokemonType.GROUND -> findMove("Bulldoze")!!
        PokemonType.FLYING -> findMove("Gust")!!
        PokemonType.PSYCHIC -> findMove("Confusion")!!
        PokemonType.BUG -> findMove("Struggle Bug")!!
        PokemonType.ROCK -> findMove("Rock Throw")!!
        PokemonType.GHOST -> findMove("Shadow Sneak")!!
        PokemonType.DRAGON -> findMove("Dragon Breath")!!
        PokemonType.DARK -> findMove("Bite")!!
        PokemonType.STEEL -> findMove("Metal Claw")!!
        PokemonType.FAIRY -> findMove("Disarming Voice")!!
    }

    val allNatures: List<NatureDefinition> = listOf(
        NatureDefinition(0, "Hardy"),
        NatureDefinition(1, "Lonely", "atk", "def"),
        NatureDefinition(2, "Brave", "atk", "speed"),
        NatureDefinition(3, "Adamant", "atk", "spAtk"),
        NatureDefinition(4, "Naughty", "atk", "spDef"),
        NatureDefinition(5, "Bold", "def", "atk"),
        NatureDefinition(6, "Docile"),
        NatureDefinition(7, "Relaxed", "def", "speed"),
        NatureDefinition(8, "Impish", "def", "spAtk"),
        NatureDefinition(9, "Lax", "def", "spDef"),
        NatureDefinition(10, "Timid", "speed", "atk"),
        NatureDefinition(11, "Hasty", "speed", "def"),
        NatureDefinition(12, "Serious"),
        NatureDefinition(13, "Jolly", "speed", "spAtk"),
        NatureDefinition(14, "Naive", "speed", "spDef"),
        NatureDefinition(15, "Modest", "spAtk", "atk"),
        NatureDefinition(16, "Mild", "spAtk", "def"),
        NatureDefinition(17, "Quiet", "spAtk", "speed"),
        NatureDefinition(18, "Bashful"),
        NatureDefinition(19, "Rash", "spAtk", "spDef"),
        NatureDefinition(20, "Calm", "spDef", "atk"),
        NatureDefinition(21, "Gentle", "spDef", "def"),
        NatureDefinition(22, "Sassy", "spDef", "speed"),
        NatureDefinition(23, "Careful", "spDef", "spAtk"),
        NatureDefinition(24, "Quirky")
    )

    fun natureById(id: Int): NatureDefinition = allNatures[id.mod(25)]

    fun findNature(name: String): NatureDefinition =
        allNatures.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) } ?: allNatures.first()

    val curatedAbilities: Map<Int, AbilityEntry> = mapOf(
        1 to AbilityEntry(65, "Overgrow"),
        4 to AbilityEntry(66, "Blaze"),
        7 to AbilityEntry(67, "Torrent"),
        10 to AbilityEntry(19, "Shield Dust"),
        16 to AbilityEntry(51, "Keen Eye"),
        25 to AbilityEntry(9, "Static"),
        58 to AbilityEntry(22, "Intimidate"),
        92 to AbilityEntry(26, "Levitate"),
        129 to AbilityEntry(33, "Swift Swim"),
        133 to AbilityEntry(50, "Run Away"),
        143 to AbilityEntry(47, "Thick Fat"),
        147 to AbilityEntry(61, "Shed Skin"),
        150 to AbilityEntry(46, "Pressure"),
        151 to AbilityEntry(28, "Synchronize"),
        152 to AbilityEntry(65, "Overgrow"),
        155 to AbilityEntry(66, "Blaze"),
        158 to AbilityEntry(67, "Torrent"),
        161 to AbilityEntry(50, "Run Away"),
        172 to AbilityEntry(9, "Static"),
        249 to AbilityEntry(46, "Pressure"),
        250 to AbilityEntry(46, "Pressure"),
        252 to AbilityEntry(65, "Overgrow"),
        255 to AbilityEntry(66, "Blaze"),
        258 to AbilityEntry(67, "Torrent"),
        280 to AbilityEntry(28, "Synchronize"),
        447 to AbilityEntry(80, "Steadfast"),
        448 to AbilityEntry(80, "Steadfast"),
        906 to AbilityEntry(65, "Overgrow"),
        909 to AbilityEntry(66, "Blaze"),
        912 to AbilityEntry(67, "Torrent")
    )

    private val typeFallbackAbilities: Map<PokemonType, AbilityEntry> = mapOf(
        PokemonType.NORMAL to AbilityEntry(53, "Pickup"),
        PokemonType.FIRE to AbilityEntry(49, "Flame Body"),
        PokemonType.WATER to AbilityEntry(11, "Water Absorb"),
        PokemonType.ELECTRIC to AbilityEntry(9, "Static"),
        PokemonType.GRASS to AbilityEntry(34, "Chlorophyll"),
        PokemonType.ICE to AbilityEntry(79, "Ice Body"),
        PokemonType.FIGHTING to AbilityEntry(62, "Guts"),
        PokemonType.POISON to AbilityEntry(143, "Poison Touch"),
        PokemonType.GROUND to AbilityEntry(8, "Sand Veil"),
        PokemonType.FLYING to AbilityEntry(51, "Keen Eye"),
        PokemonType.PSYCHIC to AbilityEntry(28, "Synchronize"),
        PokemonType.BUG to AbilityEntry(68, "Swarm"),
        PokemonType.ROCK to AbilityEntry(5, "Sturdy"),
        PokemonType.GHOST to AbilityEntry(130, "Cursed Body"),
        PokemonType.DRAGON to AbilityEntry(104, "Mold Breaker"),
        PokemonType.DARK to AbilityEntry(22, "Intimidate"),
        PokemonType.STEEL to AbilityEntry(29, "Clear Body"),
        PokemonType.FAIRY to AbilityEntry(56, "Cute Charm")
    )

    private val extraHiddenAbilities: List<AbilityEntry> = listOf(
        AbilityEntry(102, "Leaf Guard"),
        AbilityEntry(94, "Solar Power"),
        AbilityEntry(44, "Rain Dish"),
        AbilityEntry(95, "Quick Feet"),
        AbilityEntry(26, "Levitate"),
        AbilityEntry(148, "Analytic"),
        AbilityEntry(158, "Prankster"),
        AbilityEntry(156, "Magic Bounce"),
        AbilityEntry(153, "Moxie"),
        AbilityEntry(154, "Justified"),
        AbilityEntry(168, "Protean"),
        AbilityEntry(120, "Reckless"),
        AbilityEntry(35, "Illuminate"),
        AbilityEntry(132, "Friend Guard")
    )

    private val allAbilitiesList: List<AbilityEntry> =
        (curatedAbilities.values + typeFallbackAbilities.values + extraHiddenAbilities)
            .distinctBy { it.name.lowercase() }

    private val allAbilitiesByName: Map<String, AbilityEntry> =
        allAbilitiesList.associateBy { it.name.lowercase() }

    fun abilityForSpecies(speciesId: Int, primaryType: PokemonType): AbilityEntry =
        curatedAbilities[speciesId] ?: typeFallbackAbilities[primaryType] ?: AbilityEntry(51, "Keen Eye")

    fun selectableAbilitiesFor(
        speciesId: Int,
        primaryType: PokemonType,
        secondaryType: PokemonType? = null,
        includeHidden: Boolean = false
    ): List<AbilityEntry> {
        val standardPool = buildList {
            curatedAbilities[speciesId]?.let { add(it) }
            typeFallbackAbilities[primaryType]?.let { add(it) }
            secondaryType?.let { typeFallbackAbilities[it]?.let { ab -> add(ab) } }
            add(AbilityEntry(51, "Keen Eye"))
            add(AbilityEntry(62, "Guts"))
            add(AbilityEntry(5, "Sturdy"))
            add(AbilityEntry(22, "Intimidate"))
            add(AbilityEntry(12, "Compound Eyes"))
        }.distinctBy { it.name.lowercase() }

        return if (!includeHidden) {
            standardPool
        } else {
            (standardPool + extraHiddenAbilities).distinctBy { it.name.lowercase() }
        }
    }

    fun findAbilityByName(name: String): AbilityEntry? = allAbilitiesByName[name.trim().lowercase()]

    fun findAbilityNameById(id: Int): String? =
        allAbilitiesList.firstOrNull { it.id == id }?.name

    private val curatedLearnsets: Map<Int, List<LearnsetEntry>> = mapOf(
        1 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(3, "Vine Whip"),
            LearnsetEntry(9, "Leech Seed"),
            LearnsetEntry(12, "Razor Leaf"),
            LearnsetEntry(15, "Sleep Powder"),
            LearnsetEntry(21, "Seed Bomb"),
            LearnsetEntry(24, "Take Down"),
            LearnsetEntry(30, "Power Whip"),
            LearnsetEntry(33, "Solar Beam")
        ),
        4 to listOf(
            LearnsetEntry(1, "Scratch"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(4, "Ember"),
            LearnsetEntry(12, "Dragon Breath"),
            LearnsetEntry(17, "Fire Fang"),
            LearnsetEntry(20, "Slash"),
            LearnsetEntry(24, "Flamethrower"),
            LearnsetEntry(32, "Flare Blitz")
        ),
        7 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Tail Whip"),
            LearnsetEntry(3, "Water Gun"),
            LearnsetEntry(9, "Bite"),
            LearnsetEntry(12, "Water Pulse"),
            LearnsetEntry(21, "Aqua Tail"),
            LearnsetEntry(27, "Surf"),
            LearnsetEntry(33, "Hydro Pump")
        ),
        16 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(5, "Gust"),
            LearnsetEntry(9, "Quick Attack"),
            LearnsetEntry(17, "Wing Attack"),
            LearnsetEntry(25, "Aerial Ace"),
            LearnsetEntry(33, "Air Slash"),
            LearnsetEntry(41, "Hurricane")
        ),
        25 to listOf(
            LearnsetEntry(1, "Play Nice"),
            LearnsetEntry(1, "Sweet Kiss"),
            LearnsetEntry(1, "Nuzzle"),
            LearnsetEntry(1, "Charm"),
            LearnsetEntry(1, "Thunder Shock"),
            LearnsetEntry(1, "Tail Whip"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(1, "Quick Attack"),
            LearnsetEntry(4, "Thunder Wave"),
            LearnsetEntry(8, "Double Team"),
            LearnsetEntry(12, "Electro Ball"),
            LearnsetEntry(16, "Feint"),
            LearnsetEntry(20, "Spark"),
            LearnsetEntry(24, "Agility"),
            LearnsetEntry(28, "Iron Tail"),
            LearnsetEntry(32, "Discharge"),
            LearnsetEntry(36, "Thunderbolt"),
            LearnsetEntry(40, "Light Screen"),
            LearnsetEntry(44, "Thunder")
        ),
        92 to listOf(
            LearnsetEntry(1, "Lick"),
            LearnsetEntry(8, "Payback"),
            LearnsetEntry(16, "Hex"),
            LearnsetEntry(24, "Shadow Ball"),
            LearnsetEntry(32, "Dark Pulse"),
            LearnsetEntry(36, "Sludge Bomb")
        ),
        129 to listOf(
            LearnsetEntry(1, "Splash"),
            LearnsetEntry(15, "Tackle"),
            LearnsetEntry(25, "Flail")
        ),
        133 to listOf(
            LearnsetEntry(1, "Covet"),
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Tail Whip"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(5, "Quick Attack"),
            LearnsetEntry(10, "Swift"),
            LearnsetEntry(15, "Bite"),
            LearnsetEntry(20, "Charm"),
            LearnsetEntry(25, "Take Down"),
            LearnsetEntry(35, "Double-Edge"),
            LearnsetEntry(40, "Hyper Voice")
        ),
        147 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Thunder Wave"),
            LearnsetEntry(12, "Dragon Breath"),
            LearnsetEntry(16, "Agility"),
            LearnsetEntry(24, "Aqua Tail"),
            LearnsetEntry(32, "Dragon Pulse"),
            LearnsetEntry(45, "Draco Meteor")
        ),
        150 to listOf(
            LearnsetEntry(1, "Confusion"),
            LearnsetEntry(1, "Swift"),
            LearnsetEntry(16, "Psyshock"),
            LearnsetEntry(24, "Aura Sphere"),
            LearnsetEntry(32, "Psychic"),
            LearnsetEntry(40, "Shadow Ball")
        ),
        155 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(6, "Ember"),
            LearnsetEntry(10, "Quick Attack"),
            LearnsetEntry(13, "Flame Wheel"),
            LearnsetEntry(20, "Swift"),
            LearnsetEntry(24, "Flame Charge"),
            LearnsetEntry(31, "Flamethrower"),
            LearnsetEntry(40, "Double-Edge")
        ),
        161 to listOf(
            LearnsetEntry(1, "Scratch"),
            LearnsetEntry(4, "Quick Attack"),
            LearnsetEntry(13, "Slam".let { "Body Slam" }),
            LearnsetEntry(25, "Hyper Voice")
        ),
        172 to listOf(
            LearnsetEntry(1, "Thunder Shock"),
            LearnsetEntry(1, "Tail Whip"),
            LearnsetEntry(4, "Play Nice"),
            LearnsetEntry(8, "Sweet Kiss"),
            LearnsetEntry(12, "Nuzzle"),
            LearnsetEntry(16, "Charm"),
            LearnsetEntry(20, "Thunder Wave")
        ),
        906 to listOf(
            LearnsetEntry(1, "Scratch"),
            LearnsetEntry(1, "Tail Whip"),
            LearnsetEntry(1, "Leafage"),
            LearnsetEntry(7, "Bite"),
            LearnsetEntry(13, "Quick Attack"),
            LearnsetEntry(17, "Trailblaze"),
            LearnsetEntry(21, "Seed Bomb"),
            LearnsetEntry(28, "Energy Ball"),
            LearnsetEntry(32, "Play Rough")
        ),
        909 to listOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Ember"),
            LearnsetEntry(7, "Lick"),
            LearnsetEntry(12, "Bite"),
            LearnsetEntry(17, "Flame Charge"),
            LearnsetEntry(24, "Flamethrower"),
            LearnsetEntry(32, "Hyper Voice")
        ),
        912 to listOf(
            LearnsetEntry(1, "Pound"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(1, "Water Gun"),
            LearnsetEntry(10, "Wing Attack"),
            LearnsetEntry(13, "Water Pulse"),
            LearnsetEntry(21, "Liquidation"),
            LearnsetEntry(31, "Brave Bird")
        )
    )

    private fun buildTypeLearnset(primary: PokemonType, secondary: PokemonType?): List<LearnsetEntry> {
        val list = mutableListOf(
            LearnsetEntry(1, "Tackle"),
            LearnsetEntry(1, "Growl"),
            LearnsetEntry(1, defaultFallbackMove(primary).name)
        )
        if (secondary != null) {
            list += LearnsetEntry(4, defaultFallbackMove(secondary).name)
        } else {
            list += LearnsetEntry(4, "Quick Attack")
        }
        val tiers = when (primary) {
            PokemonType.FIRE -> listOf(8 to "Flame Charge", 12 to "Flame Wheel", 18 to "Fire Fang", 24 to "Flamethrower", 32 to "Heat Wave", 40 to "Flare Blitz")
            PokemonType.WATER -> listOf(8 to "Bubble Beam", 12 to "Water Pulse", 18 to "Aqua Jet", 24 to "Scald", 32 to "Surf", 40 to "Hydro Pump")
            PokemonType.GRASS -> listOf(8 to "Vine Whip", 12 to "Trailblaze", 18 to "Razor Leaf", 24 to "Seed Bomb", 32 to "Energy Ball", 40 to "Power Whip")
            PokemonType.ELECTRIC -> listOf(8 to "Thunder Wave", 12 to "Electro Ball", 18 to "Spark", 24 to "Discharge", 32 to "Thunderbolt", 40 to "Thunder")
            PokemonType.FLYING -> listOf(8 to "Quick Attack", 12 to "Wing Attack", 18 to "Aerial Ace", 24 to "Air Slash", 32 to "Fly", 40 to "Hurricane")
            PokemonType.BUG -> listOf(8 to "String Shot", 12 to "Bug Bite", 18 to "Signal Beam", 24 to "X-Scissor", 32 to "Bug Buzz", 40 to "Giga Impact")
            PokemonType.POISON -> listOf(8 to "Venoshock", 12 to "Bite", 18 to "Cross Poison", 24 to "Poison Jab", 32 to "Sludge Bomb", 40 to "Double-Edge")
            PokemonType.GROUND -> listOf(8 to "Mud-Slap", 12 to "Mud Shot", 18 to "Bulldoze", 24 to "Earth Power", 32 to "High Horsepower", 40 to "Earthquake")
            PokemonType.ROCK -> listOf(8 to "Rock Tomb", 12 to "Rock Throw", 18 to "Rock Slide", 24 to "Power Gem", 32 to "Stone Edge", 40 to "Earthquake")
            PokemonType.FIGHTING -> listOf(8 to "Mach Punch", 12 to "Karate Chop", 18 to "Brick Break", 24 to "Drain Punch", 32 to "Aura Sphere", 40 to "Close Combat")
            PokemonType.PSYCHIC -> listOf(8 to "Light Screen", 12 to "Psywave", 18 to "Psyshock", 24 to "Zen Headbutt", 32 to "Psychic", 40 to "Dazzling Gleam")
            PokemonType.GHOST -> listOf(8 to "Shadow Sneak", 12 to "Hex", 18 to "Shadow Claw", 24 to "Shadow Ball", 32 to "Dark Pulse", 40 to "Psyshock")
            PokemonType.ICE -> listOf(8 to "Icy Wind", 12 to "Ice Shard", 18 to "Body Slam", 24 to "Icicle Crash", 32 to "Ice Beam", 40 to "Blizzard")
            PokemonType.DRAGON -> listOf(8 to "Agility", 12 to "Bite", 18 to "Dragon Claw", 24 to "Dual Chop", 32 to "Dragon Pulse", 40 to "Draco Meteor")
            PokemonType.DARK -> listOf(8 to "Payback", 12 to "Snarl", 18 to "Night Slash", 24 to "Crunch", 32 to "Dark Pulse", 40 to "Double-Edge")
            PokemonType.STEEL -> listOf(8 to "Bullet Punch", 12 to "Take Down", 18 to "Iron Head", 24 to "Flash Cannon", 32 to "Iron Tail", 40 to "Giga Impact")
            PokemonType.FAIRY -> listOf(8 to "Charm", 12 to "Draining Kiss", 18 to "Swift", 24 to "Dazzling Gleam", 32 to "Play Rough", 40 to "Moonblast")
            PokemonType.NORMAL -> listOf(8 to "Double Team", 12 to "Covet", 18 to "Slash", 24 to "Body Slam", 32 to "Hyper Voice", 40 to "Double-Edge")
        }
        tiers.forEach { (lvl, moveName) ->
            list += LearnsetEntry(lvl, moveName)
        }
        list += LearnsetEntry(28, "Tera Blast")
        return list.distinctBy { it.moveName }.sortedBy { it.learnLevel }
    }

    fun fullLearnsetFor(speciesId: Int): List<LearnsetEntry> {
        val curated = curatedLearnsets[speciesId]
        if (curated != null) return curated.sortedBy { it.learnLevel }
        val meta = NationalDexCatalog.lookup(speciesId)
        return buildTypeLearnset(meta.primaryType, meta.secondaryType)
    }

    fun legalMovesFor(speciesId: Int, level: Int): List<LearnsetEntry> =
        fullLearnsetFor(speciesId).filter { it.learnLevel <= level.coerceIn(1, 100) }

    fun defaultMovesFor(speciesId: Int, level: Int): List<String> {
        val legal = legalMovesFor(speciesId, level)
        if (legal.isEmpty()) return listOf("Tackle")
        return legal.takeLast(4).map { it.moveName }
    }
}

/**
 * Full 18x18 elemental effectiveness chart.
 */
object TypeChart {
    private val chart: Map<PokemonType, Map<PokemonType, Double>> = mapOf(
        PokemonType.NORMAL to mapOf(PokemonType.ROCK to 0.5, PokemonType.STEEL to 0.5, PokemonType.GHOST to 0.0),
        PokemonType.FIRE to mapOf(
            PokemonType.GRASS to 2.0, PokemonType.ICE to 2.0, PokemonType.BUG to 2.0, PokemonType.STEEL to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.WATER to 0.5, PokemonType.ROCK to 0.5, PokemonType.DRAGON to 0.5
        ),
        PokemonType.WATER to mapOf(
            PokemonType.FIRE to 2.0, PokemonType.GROUND to 2.0, PokemonType.ROCK to 2.0,
            PokemonType.WATER to 0.5, PokemonType.GRASS to 0.5, PokemonType.DRAGON to 0.5
        ),
        PokemonType.ELECTRIC to mapOf(
            PokemonType.WATER to 2.0, PokemonType.FLYING to 2.0,
            PokemonType.GRASS to 0.5, PokemonType.ELECTRIC to 0.5, PokemonType.DRAGON to 0.5,
            PokemonType.GROUND to 0.0
        ),
        PokemonType.GRASS to mapOf(
            PokemonType.WATER to 2.0, PokemonType.GROUND to 2.0, PokemonType.ROCK to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.GRASS to 0.5, PokemonType.POISON to 0.5,
            PokemonType.FLYING to 0.5, PokemonType.BUG to 0.5, PokemonType.DRAGON to 0.5, PokemonType.STEEL to 0.5
        ),
        PokemonType.ICE to mapOf(
            PokemonType.GRASS to 2.0, PokemonType.GROUND to 2.0, PokemonType.FLYING to 2.0, PokemonType.DRAGON to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.WATER to 0.5, PokemonType.ICE to 0.5, PokemonType.STEEL to 0.5
        ),
        PokemonType.FIGHTING to mapOf(
            PokemonType.NORMAL to 2.0, PokemonType.ICE to 2.0, PokemonType.ROCK to 2.0, PokemonType.DARK to 2.0, PokemonType.STEEL to 2.0,
            PokemonType.POISON to 0.5, PokemonType.FLYING to 0.5, PokemonType.PSYCHIC to 0.5, PokemonType.BUG to 0.5, PokemonType.FAIRY to 0.5,
            PokemonType.GHOST to 0.0
        ),
        PokemonType.POISON to mapOf(
            PokemonType.GRASS to 2.0, PokemonType.FAIRY to 2.0,
            PokemonType.POISON to 0.5, PokemonType.GROUND to 0.5, PokemonType.ROCK to 0.5, PokemonType.GHOST to 0.5,
            PokemonType.STEEL to 0.0
        ),
        PokemonType.GROUND to mapOf(
            PokemonType.FIRE to 2.0, PokemonType.ELECTRIC to 2.0, PokemonType.POISON to 2.0, PokemonType.ROCK to 2.0, PokemonType.STEEL to 2.0,
            PokemonType.GRASS to 0.5, PokemonType.BUG to 0.5,
            PokemonType.FLYING to 0.0
        ),
        PokemonType.FLYING to mapOf(
            PokemonType.GRASS to 2.0, PokemonType.FIGHTING to 2.0, PokemonType.BUG to 2.0,
            PokemonType.ELECTRIC to 0.5, PokemonType.ROCK to 0.5, PokemonType.STEEL to 0.5
        ),
        PokemonType.PSYCHIC to mapOf(
            PokemonType.FIGHTING to 2.0, PokemonType.POISON to 2.0,
            PokemonType.PSYCHIC to 0.5, PokemonType.STEEL to 0.5,
            PokemonType.DARK to 0.0
        ),
        PokemonType.BUG to mapOf(
            PokemonType.GRASS to 2.0, PokemonType.PSYCHIC to 2.0, PokemonType.DARK to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.FIGHTING to 0.5, PokemonType.POISON to 0.5, PokemonType.FLYING to 0.5,
            PokemonType.GHOST to 0.5, PokemonType.STEEL to 0.5, PokemonType.FAIRY to 0.5
        ),
        PokemonType.ROCK to mapOf(
            PokemonType.FIRE to 2.0, PokemonType.ICE to 2.0, PokemonType.FLYING to 2.0, PokemonType.BUG to 2.0,
            PokemonType.FIGHTING to 0.5, PokemonType.GROUND to 0.5, PokemonType.STEEL to 0.5
        ),
        PokemonType.GHOST to mapOf(
            PokemonType.PSYCHIC to 2.0, PokemonType.GHOST to 2.0,
            PokemonType.DARK to 0.5,
            PokemonType.NORMAL to 0.0
        ),
        PokemonType.DRAGON to mapOf(
            PokemonType.DRAGON to 2.0,
            PokemonType.STEEL to 0.5,
            PokemonType.FAIRY to 0.0
        ),
        PokemonType.DARK to mapOf(
            PokemonType.PSYCHIC to 2.0, PokemonType.GHOST to 2.0,
            PokemonType.FIGHTING to 0.5, PokemonType.DARK to 0.5, PokemonType.FAIRY to 0.5
        ),
        PokemonType.STEEL to mapOf(
            PokemonType.ICE to 2.0, PokemonType.ROCK to 2.0, PokemonType.FAIRY to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.WATER to 0.5, PokemonType.ELECTRIC to 0.5, PokemonType.STEEL to 0.5
        ),
        PokemonType.FAIRY to mapOf(
            PokemonType.FIGHTING to 2.0, PokemonType.DRAGON to 2.0, PokemonType.DARK to 2.0,
            PokemonType.FIRE to 0.5, PokemonType.POISON to 0.5, PokemonType.STEEL to 0.5
        )
    )

    fun multiplier(attackType: PokemonType, defenderTypes: List<PokemonType>): Double {
        val row = chart[attackType] ?: return 1.0
        var mult = 1.0
        defenderTypes.forEach { defType ->
            mult *= row[defType] ?: 1.0
        }
        return mult
    }
}
