package com.pkwalker.shared.catalog

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.CourseCategory
import com.pkwalker.shared.model.CourseEncounter
import com.pkwalker.shared.model.CourseItemDrop
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.SpeciesMetadata

data class SpeciesRouteSpot(
    val courseId: String,
    val courseName: String,
    val regionTag: String,
    val minSteps: Int,
    val level: Int,
    val minWattsToUnlock: Int
)

object CourseCatalog {

    private fun enc(speciesId: Int, minSteps: Int, level: Int, weight: Int = 15) =
        CourseEncounter(speciesId = speciesId, minSteps = minSteps, level = level, weight = weight)

    private fun item(itemId: Int, name: String, category: String, minSteps: Int, weight: Int = 10) =
        CourseItemDrop(itemId = itemId, name = name, category = category, minSteps = minSteps, weight = weight)

    /**
     * Builds a 10-item route drop table ordered descending by step requirement
     * (index 0 = rarest highest-step item, index 9 = 0-step common item) so both
     * Dowsing and the hourly Gift index 0..8 table align identically.
     */
    private fun tenItems(
        top0: Pair<String, String>,
        r1: Pair<String, String>,
        r2: Pair<String, String>,
        r3: Pair<String, String>,
        r4: Pair<String, String>,
        r5: Pair<String, String>,
        r6: Pair<String, String>,
        r7: Pair<String, String>,
        r8: Pair<String, String>,
        common9: Pair<String, String>
    ): List<CourseItemDrop> = listOf(
        item(100, top0.first, top0.second, 5000, weight = 4),
        item(101, r1.first, r1.second, 4000, weight = 6),
        item(102, r2.first, r2.second, 3000, weight = 8),
        item(103, r3.first, r3.second, 2500, weight = 10),
        item(104, r4.first, r4.second, 2000, weight = 11),
        item(105, r5.first, r5.second, 1500, weight = 12),
        item(106, r6.first, r6.second, 1000, weight = 14),
        item(107, r7.first, r7.second, 750, weight = 15),
        item(108, r8.first, r8.second, 500, weight = 18),
        item(109, common9.first, common9.second, 0, weight = 22)
    )

    val allCourses: List<Course> = listOf(
        // =====================================================================
        // PRE-NATIONAL (8 routes)
        // =====================================================================
        Course(
            id = "refreshing_field",
            name = "Breezy Meadow",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.GRASS,
            wildPool = listOf(
                enc(16, 0, 5, 25),     // Pidgey
                enc(161, 0, 5, 25),    // Sentret
                enc(191, 500, 6, 20),  // Sunkern
                enc(83, 2000, 12, 12), // Farfetch'd
                enc(25, 3000, 10, 12), // Pikachu
                enc(115, 5000, 15, 6)  // Kangaskhan
            ),
            itemPool = tenItems(
                "Rare Candy" to "Medicine",
                "Big Mushroom" to "Treasure",
                "Max Potion" to "Medicine",
                "Hyper Potion" to "Medicine",
                "Super Potion" to "Medicine",
                "Great Capsule" to "Capsule",
                "Oran Berry" to "Berry",
                "Cheri Berry" to "Berry",
                "Capsule" to "Capsule",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "noisy_forest",
            name = "Rustling Woods",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.BUG,
            wildPool = listOf(
                enc(10, 0, 5, 25),
                enc(163, 0, 6, 20),
                enc(43, 500, 7, 20),
                enc(39, 2000, 10, 15),
                enc(214, 4000, 14, 10),
                enc(123, 5000, 15, 10)
            ),
            itemPool = tenItems(
                "Leaf Stone" to "Evolution",
                "Tiny Mushroom" to "Treasure",
                "Nest Capsule" to "Capsule",
                "Ether" to "Medicine",
                "Great Capsule" to "Capsule",
                "Full Heal" to "Medicine",
                "Pecha Berry" to "Berry",
                "Chesto Berry" to "Berry",
                "Antidote" to "Medicine",
                "Paralyze Heal" to "Medicine"
            )
        ),
        Course(
            id = "rugged_road",
            name = "Craggy Trail",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 50,
            weatherBonusType = PokemonType.ROCK,
            wildPool = listOf(
                enc(74, 0, 6, 25),
                enc(66, 500, 8, 20),
                enc(95, 2000, 12, 18),
                enc(77, 2500, 12, 17),
                enc(227, 4500, 16, 10),
                enc(246, 5500, 18, 10)
            ),
            itemPool = tenItems(
                "Nugget" to "Treasure",
                "Fire Stone" to "Evolution",
                "Stardust" to "Treasure",
                "Hyper Potion" to "Medicine",
                "Ultra Capsule" to "Capsule",
                "Revive" to "Medicine",
                "Rawst Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Escape Rope" to "Field",
                "Burn Heal" to "Medicine"
            )
        ),
        Course(
            id = "beautiful_beach",
            name = "Sunlit Cove",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 100,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(54, 0, 7, 22),
                enc(60, 0, 7, 22),
                enc(98, 1500, 10, 18),
                enc(116, 2500, 12, 15),
                enc(120, 4000, 15, 13),
                enc(131, 6000, 20, 10)
            ),
            itemPool = tenItems(
                "Heart Scale" to "Treasure",
                "Water Stone" to "Evolution",
                "Big Pearl" to "Treasure",
                "Pearl" to "Treasure",
                "Net Capsule" to "Capsule",
                "Dive Capsule" to "Capsule",
                "Sitrus Berry" to "Berry",
                "Soda Pop" to "Medicine",
                "Fresh Water" to "Medicine",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "suburban_area",
            name = "Quiet Suburbs",
            regionTag = "Region I",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 200,
            weatherBonusType = PokemonType.ELECTRIC,
            wildPool = listOf(
                enc(19, 0, 6, 20),
                enc(52, 500, 8, 20),
                enc(81, 1500, 11, 20),
                enc(198, 2500, 13, 15),
                enc(133, 4000, 15, 15),
                enc(137, 5500, 18, 10)
            ),
            itemPool = tenItems(
                "Up-Grade" to "Evolution",
                "Soothe Bell" to "Held Item",
                "Thunder Stone" to "Evolution",
                "Ultra Capsule" to "Capsule",
                "Max Repel" to "Field",
                "Lemonade" to "Medicine",
                "Soda Pop" to "Medicine",
                "Leppa Berry" to "Berry",
                "Great Capsule" to "Capsule",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "dim_cave",
            name = "Shadow Cavern",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 350,
            weatherBonusType = PokemonType.GHOST,
            wildPool = listOf(
                enc(41, 0, 8, 25),
                enc(92, 500, 10, 20),
                enc(104, 1500, 12, 18),
                enc(215, 3000, 16, 15),
                enc(302, 4500, 18, 12),
                enc(447, 6500, 20, 10)
            ),
            itemPool = tenItems(
                "Rare Candy" to "Medicine",
                "Dusk Stone" to "Evolution",
                "Moon Stone" to "Evolution",
                "Dusk Capsule" to "Capsule",
                "Max Potion" to "Medicine",
                "Revive" to "Medicine",
                "Lum Berry" to "Berry",
                "Escape Rope" to "Field",
                "Super Repel" to "Field",
                "Antidote" to "Medicine"
            )
        ),
        Course(
            id = "blue_lake",
            name = "Azure Basin",
            regionTag = "Region I–II",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 500,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(194, 0, 8, 24),
                enc(60, 0, 8, 22),
                enc(129, 1000, 10, 18),
                enc(183, 2500, 13, 15),
                enc(170, 4000, 16, 11),
                enc(147, 6000, 20, 10)
            ),
            itemPool = tenItems(
                "Dragon Scale" to "Evolution",
                "Water Stone" to "Evolution",
                "Mystic Water" to "Held Item",
                "Star Piece" to "Treasure",
                "Net Capsule" to "Capsule",
                "Hyper Potion" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Oran Berry" to "Berry",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "town_outskirts",
            name = "Village Edge",
            regionTag = "Region I",
            category = CourseCategory.PRE_NATIONAL,
            minWattsToUnlock = 750,
            weatherBonusType = PokemonType.PSYCHIC,
            wildPool = listOf(
                enc(21, 0, 8, 22),
                enc(29, 500, 9, 20),
                enc(32, 500, 9, 20),
                enc(63, 2000, 13, 15),
                enc(88, 3500, 16, 13),
                enc(109, 5000, 18, 10)
            ),
            itemPool = tenItems(
                "Quick Claw" to "Held Item",
                "Twisted Spoon" to "Held Item",
                "Hyper Potion" to "Medicine",
                "Timer Capsule" to "Capsule",
                "Repeat Capsule" to "Capsule",
                "Full Heal" to "Medicine",
                "Persim Berry" to "Berry",
                "Great Capsule" to "Capsule",
                "Super Potion" to "Medicine",
                "Potion" to "Medicine"
            )
        ),

        // =====================================================================
        // POST-NATIONAL (12 routes)
        // =====================================================================
        Course(
            id = "hoenn_field",
            name = "Emerald Plains",
            regionTag = "Gen 3",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 1000,
            weatherBonusType = PokemonType.NORMAL,
            wildPool = listOf(
                enc(263, 0, 10, 24),
                enc(276, 500, 11, 20),
                enc(285, 1500, 14, 18),
                enc(300, 3000, 16, 15),
                enc(311, 4500, 18, 12),
                enc(312, 4500, 18, 11)
            ),
            itemPool = tenItems(
                "Silk Scarf" to "Held Item",
                "Rare Candy" to "Medicine",
                "Sun Stone" to "Evolution",
                "Hyper Potion" to "Medicine",
                "Premier Capsule" to "Capsule",
                "Nest Capsule" to "Capsule",
                "Lum Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "warm_beach",
            name = "Tropic Sands",
            regionTag = "Gen 3",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 1500,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(72, 0, 10, 22),
                enc(222, 500, 12, 20),
                enc(223, 1500, 14, 18),
                enc(320, 3000, 18, 15),
                enc(349, 5000, 20, 13),
                enc(258, 6500, 22, 12)
            ),
            itemPool = tenItems(
                "Prism Scale" to "Evolution",
                "Big Pearl" to "Treasure",
                "Water Stone" to "Evolution",
                "Heart Scale" to "Treasure",
                "Dive Capsule" to "Capsule",
                "Fresh Water" to "Medicine",
                "Aspear Berry" to "Berry",
                "Soda Pop" to "Medicine",
                "Pearl" to "Treasure",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "volcano_path",
            name = "Ember Ridge",
            regionTag = "Gen 3",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 2000,
            weatherBonusType = PokemonType.FIRE,
            wildPool = listOf(
                enc(37, 0, 12, 22),
                enc(58, 500, 13, 20),
                enc(228, 1500, 16, 18),
                enc(240, 3000, 18, 15),
                enc(324, 4500, 20, 14),
                enc(255, 6500, 22, 11)
            ),
            itemPool = tenItems(
                "Magmarizer" to "Evolution",
                "Fire Stone" to "Evolution",
                "Charcoal" to "Held Item",
                "Hyper Potion" to "Medicine",
                "Ultra Capsule" to "Capsule",
                "Lava Cookie" to "Medicine",
                "Rawst Berry" to "Berry",
                "Burn Heal" to "Medicine",
                "Super Potion" to "Medicine",
                "Capsule" to "Capsule"
            )
        ),
        Course(
            id = "treehouse",
            name = "Canopy Walk",
            regionTag = "Gen 3",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 2500,
            weatherBonusType = PokemonType.GRASS,
            wildPool = listOf(
                enc(187, 0, 12, 22),
                enc(327, 500, 14, 20),
                enc(352, 2000, 16, 18),
                enc(357, 3500, 19, 15),
                enc(252, 5000, 21, 13),
                enc(280, 6500, 22, 12)
            ),
            itemPool = tenItems(
                "Miracle Seed" to "Held Item",
                "Leaf Stone" to "Evolution",
                "Rare Candy" to "Medicine",
                "Max Potion" to "Medicine",
                "Nest Capsule" to "Capsule",
                "Sitrus Berry" to "Berry",
                "Lum Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Oran Berry" to "Berry",
                "Antidote" to "Medicine"
            )
        ),
        Course(
            id = "scary_cave",
            name = "Echo Hollow",
            regionTag = "Gen 3",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 3000,
            weatherBonusType = PokemonType.GHOST,
            wildPool = listOf(
                enc(41, 0, 14, 22),
                enc(304, 500, 15, 20),
                enc(355, 1500, 17, 18),
                enc(302, 3000, 19, 15),
                enc(359, 5000, 22, 13),
                enc(371, 6500, 24, 12)
            ),
            itemPool = tenItems(
                "Reaper Cloth" to "Evolution",
                "Spell Tag" to "Held Item",
                "Dusk Stone" to "Evolution",
                "Dusk Capsule" to "Capsule",
                "Revive" to "Medicine",
                "Hyper Potion" to "Medicine",
                "Kasib Berry" to "Berry",
                "Escape Rope" to "Field",
                "Super Repel" to "Field",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "sinnoh_field",
            name = "Northern Steppe",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 3500,
            weatherBonusType = PokemonType.ELECTRIC,
            wildPool = listOf(
                enc(396, 0, 12, 22),
                enc(399, 0, 12, 22),
                enc(403, 1000, 14, 20),
                enc(415, 2500, 16, 15),
                enc(417, 4000, 18, 11),
                enc(387, 6000, 21, 10)
            ),
            itemPool = tenItems(
                "Shiny Stone" to "Evolution",
                "Honey" to "Treasure",
                "Hyper Potion" to "Medicine",
                "Ultra Capsule" to "Capsule",
                "Sitrus Berry" to "Berry",
                "Great Capsule" to "Capsule",
                "Cherish Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "icy_mountain_rd",
            name = "Frostpeak Pass",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 4000,
            weatherBonusType = PokemonType.ICE,
            wildPool = listOf(
                enc(220, 0, 15, 24),
                enc(238, 500, 16, 20),
                enc(361, 2000, 18, 18),
                enc(459, 3500, 20, 15),
                enc(215, 5000, 23, 13),
                enc(471, 6500, 25, 10)
            ),
            itemPool = tenItems(
                "NeverMeltIce" to "Held Item",
                "Dawn Stone" to "Evolution",
                "Ice Heal" to "Medicine",
                "Max Potion" to "Medicine",
                "Ultra Capsule" to "Capsule",
                "Aspear Berry" to "Berry",
                "Hyper Potion" to "Medicine",
                "Revive" to "Medicine",
                "Super Potion" to "Medicine",
                "Capsule" to "Capsule"
            )
        ),
        Course(
            id = "big_forest",
            name = "Timberland Wilds",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 4500,
            weatherBonusType = PokemonType.BUG,
            wildPool = listOf(
                enc(427, 0, 14, 22),
                enc(441, 500, 16, 20),
                enc(453, 1500, 18, 18),
                enc(415, 3000, 19, 15),
                enc(470, 5000, 23, 13),
                enc(390, 6500, 25, 12)
            ),
            itemPool = tenItems(
                "Big Mushroom" to "Treasure",
                "Leaf Stone" to "Evolution",
                "SilverPowder" to "Held Item",
                "Nest Capsule" to "Capsule",
                "Max Potion" to "Medicine",
                "Full Heal" to "Medicine",
                "Lum Berry" to "Berry",
                "Great Capsule" to "Capsule",
                "Tiny Mushroom" to "Treasure",
                "Antidote" to "Medicine"
            )
        ),
        Course(
            id = "white_lake",
            name = "Mistveil Lake",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 5000,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(418, 0, 15, 24),
                enc(456, 500, 16, 22),
                enc(183, 1500, 18, 18),
                enc(226, 3000, 20, 15),
                enc(393, 5000, 23, 11),
                enc(131, 6500, 25, 10)
            ),
            itemPool = tenItems(
                "Star Piece" to "Treasure",
                "Water Stone" to "Evolution",
                "Mystic Water" to "Held Item",
                "Dive Capsule" to "Capsule",
                "Hyper Potion" to "Medicine",
                "Fresh Water" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Pearl" to "Treasure",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "stormy_beach",
            name = "Tempest Shore",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 6000,
            weatherBonusType = PokemonType.ELECTRIC,
            wildPool = listOf(
                enc(170, 0, 15, 22),
                enc(239, 500, 17, 20),
                enc(425, 1500, 19, 18),
                enc(351, 3000, 20, 15),
                enc(479, 5000, 23, 13),
                enc(131, 6500, 25, 12)
            ),
            itemPool = tenItems(
                "Electirizer" to "Evolution",
                "Thunder Stone" to "Evolution",
                "Magnet" to "Held Item",
                "Ultra Capsule" to "Capsule",
                "Max Potion" to "Medicine",
                "Net Capsule" to "Capsule",
                "Cheri Berry" to "Berry",
                "Paralyze Heal" to "Medicine",
                "Super Potion" to "Medicine",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "resort",
            name = "Lakeside Retreat",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 7500,
            weatherBonusType = PokemonType.FAIRY,
            wildPool = listOf(
                enc(175, 0, 15, 22),
                enc(113, 1000, 18, 20),
                enc(133, 2000, 19, 18),
                enc(235, 3500, 21, 15),
                enc(446, 5500, 24, 13),
                enc(448, 7000, 26, 12)
            ),
            itemPool = tenItems(
                "Rare Candy" to "Medicine",
                "Luxury Capsule" to "Capsule",
                "Soothe Bell" to "Held Item",
                "Max Restore" to "Medicine",
                "Lemonade" to "Medicine",
                "Soda Pop" to "Medicine",
                "Lum Berry" to "Berry",
                "Hyper Potion" to "Medicine",
                "Fresh Water" to "Medicine",
                "Sweet Heart" to "Medicine"
            )
        ),
        Course(
            id = "quiet_cave",
            name = "Stillstone Grotto",
            regionTag = "Gen 4",
            category = CourseCategory.POST_NATIONAL,
            minWattsToUnlock = 10000,
            weatherBonusType = PokemonType.STEEL,
            wildPool = listOf(
                enc(436, 0, 18, 22),
                enc(374, 1000, 20, 20),
                enc(443, 2500, 22, 18),
                enc(442, 4000, 24, 15),
                enc(446, 5500, 25, 13),
                enc(447, 7000, 27, 12),
                enc(493, 9000, 35, 2)   // Arceus
            ),
            itemPool = tenItems(
                "Metal Coat" to "Evolution",
                "Nugget" to "Treasure",
                "Dusk Stone" to "Evolution",
                "Dusk Capsule" to "Capsule",
                "Max Elixir" to "Medicine",
                "Max Potion" to "Medicine",
                "Revive" to "Medicine",
                "Hyper Potion" to "Medicine",
                "Escape Rope" to "Field",
                "Super Repel" to "Field"
            )
        ),

        // =====================================================================
        // SPECIAL COURSES (7 routes)
        // =====================================================================
        Course(
            id = "beyond_the_sea",
            name = "Horizon Crossing",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(54, 0, 10, 22),
                enc(116, 1000, 12, 20),
                enc(120, 2000, 15, 18),
                enc(222, 3500, 17, 15),
                enc(226, 5000, 20, 13),
                enc(131, 6500, 22, 12),
                enc(250, 8000, 30, 3)   // Ho-Oh
            ),
            itemPool = tenItems(
                "Heart Scale" to "Treasure",
                "Big Pearl" to "Treasure",
                "Water Stone" to "Evolution",
                "Dive Capsule" to "Capsule",
                "Net Capsule" to "Capsule",
                "Hyper Potion" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Fresh Water" to "Medicine",
                "Pearl" to "Treasure",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "nights_skys_edge",
            name = "Starfall Rim",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.FAIRY,
            wildPool = listOf(
                enc(35, 0, 10, 24),
                enc(39, 500, 12, 22),
                enc(41, 1500, 13, 18),
                enc(163, 2500, 15, 15),
                enc(175, 4500, 18, 11),
                enc(197, 6500, 20, 10),
                enc(249, 8000, 30, 3)   // Lugia
            ),
            itemPool = tenItems(
                "Comet Shard" to "Treasure",
                "Moon Stone" to "Evolution",
                "Star Piece" to "Treasure",
                "Stardust" to "Treasure",
                "Dusk Capsule" to "Capsule",
                "Max Potion" to "Medicine",
                "Lum Berry" to "Berry",
                "Revive" to "Medicine",
                "Super Potion" to "Medicine",
                "Capsule" to "Capsule"
            )
        ),
        Course(
            id = "yellow_forest",
            name = "Sparkleaf Grove",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.ELECTRIC,
            wildPool = listOf(
                enc(172, 0, 8, 25),
                enc(25, 1000, 12, 35),
                enc(417, 3000, 14, 15),
                enc(587, 4500, 15, 15),
                enc(702, 6000, 18, 10)
            ),
            itemPool = tenItems(
                "Light Ball" to "Held Item",
                "Thunder Stone" to "Evolution",
                "Rare Candy" to "Medicine",
                "Big Mushroom" to "Treasure",
                "Sitrus Berry" to "Berry",
                "Ultra Capsule" to "Capsule",
                "Tiny Mushroom" to "Treasure",
                "Cheri Berry" to "Berry",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "rally",
            name = "Sprint Circuit",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.FIGHTING,
            wildPool = listOf(
                enc(311, 0, 12, 22),
                enc(312, 0, 12, 22),
                enc(441, 1500, 15, 18),
                enc(418, 2500, 17, 15),
                enc(453, 4000, 19, 13),
                enc(447, 6000, 22, 10)
            ),
            itemPool = tenItems(
                "Protein" to "Vitamin",
                "Carbos" to "Vitamin",
                "Rare Candy" to "Medicine",
                "Hyper Potion" to "Medicine",
                "Timer Capsule" to "Capsule",
                "Quick Capsule" to "Capsule",
                "Sitrus Berry" to "Berry",
                "Soda Pop" to "Medicine",
                "Super Potion" to "Medicine",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "sightseeing",
            name = "Vista Promenade",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.PSYCHIC,
            wildPool = listOf(
                enc(161, 0, 10, 22),
                enc(52, 500, 12, 20),
                enc(196, 2000, 15, 18),
                enc(235, 3500, 17, 15),
                enc(333, 5000, 20, 13),
                enc(151, 7500, 25, 4)
            ),
            itemPool = tenItems(
                "Nugget" to "Treasure",
                "Luxury Capsule" to "Capsule",
                "Shiny Stone" to "Evolution",
                "Soothe Bell" to "Held Item",
                "Max Potion" to "Medicine",
                "Lemonade" to "Medicine",
                "Lum Berry" to "Berry",
                "Premier Capsule" to "Capsule",
                "Soda Pop" to "Medicine",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "winners_path",
            name = "Champion's Ascent",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.DRAGON,
            wildPool = listOf(
                enc(446, 0, 15, 22),
                enc(374, 1000, 18, 20),
                enc(371, 2500, 20, 18),
                enc(443, 4000, 22, 15),
                enc(147, 5500, 24, 13),
                enc(448, 7000, 28, 12),
                enc(150, 8000, 30, 3),  // Mewtwo
                enc(384, 9000, 32, 2)   // Rayquaza
            ),
            itemPool = tenItems(
                "Choice Band" to "Held Item",
                "Choice Scarf" to "Held Item",
                "Focus Sash" to "Held Item",
                "Life Orb" to "Held Item",
                "Rare Candy" to "Medicine",
                "Max Restore" to "Medicine",
                "Ultra Capsule" to "Capsule",
                "Full Restore" to "Medicine",
                "Hyper Potion" to "Medicine",
                "Super Potion" to "Medicine"
            )
        ),
        Course(
            id = "amity_meadow",
            name = "Harmony Glade",
            regionTag = "Special",
            category = CourseCategory.SPECIAL,
            minWattsToUnlock = 0,
            weatherBonusType = PokemonType.FAIRY,
            wildPool = listOf(
                enc(172, 0, 10, 22),
                enc(175, 500, 12, 20),
                enc(35, 1500, 14, 18),
                enc(133, 2500, 16, 15),
                enc(113, 4500, 19, 13),
                enc(700, 6500, 22, 12)
            ),
            itemPool = tenItems(
                "Heart Scale" to "Treasure",
                "Soothe Bell" to "Held Item",
                "Shiny Stone" to "Evolution",
                "Heal Capsule" to "Capsule",
                "Luxury Capsule" to "Capsule",
                "Lum Berry" to "Berry",
                "Sitrus Berry" to "Berry",
                "Sweet Heart" to "Medicine",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),

        // =====================================================================
        // GEN 5-9 REGIONAL ROUTES (5 individual routes, 1 per generation)
        // =====================================================================
        Course(
            id = "unova_meadow",
            name = "Skyline Prairie",
            regionTag = "Prairie • Gen 5",
            category = CourseCategory.BONUS_GEN5_9,
            minWattsToUnlock = 150,
            weatherBonusType = PokemonType.GRASS,
            wildPool = listOf(
                enc(506, 0, 8, 22),
                enc(546, 500, 10, 20),
                enc(572, 1500, 12, 18),
                enc(587, 3000, 15, 15),
                enc(570, 4500, 17, 13),
                enc(636, 6500, 22, 12)
            ),
            itemPool = tenItems(
                "Rare Candy" to "Medicine",
                "Sun Stone" to "Evolution",
                "Shiny Stone" to "Evolution",
                "Nugget" to "Treasure",
                "Heal Capsule" to "Capsule",
                "Hyper Potion" to "Medicine",
                "Lum Berry" to "Berry",
                "Super Potion" to "Medicine",
                "Oran Berry" to "Berry",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "kalos_promenade",
            name = "Lumiere Avenue",
            regionTag = "Promenade • Gen 6",
            category = CourseCategory.BONUS_GEN5_9,
            minWattsToUnlock = 250,
            weatherBonusType = PokemonType.FAIRY,
            wildPool = listOf(
                enc(661, 0, 9, 22),
                enc(677, 500, 11, 20),
                enc(702, 1500, 14, 18),
                enc(679, 3000, 16, 15),
                enc(704, 4500, 19, 13),
                enc(700, 6000, 22, 12)
            ),
            itemPool = tenItems(
                "Shiny Stone" to "Evolution",
                "Dusk Stone" to "Evolution",
                "Luxury Capsule" to "Capsule",
                "Star Piece" to "Treasure",
                "Lemonade" to "Medicine",
                "Max Potion" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Great Capsule" to "Capsule",
                "Fresh Water" to "Medicine",
                "Oran Berry" to "Berry"
            )
        ),
        Course(
            id = "alola_coral_shore",
            name = "Coral Reef Bay",
            regionTag = "Islands • Gen 7",
            category = CourseCategory.BONUS_GEN5_9,
            minWattsToUnlock = 350,
            weatherBonusType = PokemonType.WATER,
            wildPool = listOf(
                enc(742, 0, 10, 22),    // Cutiefly
                enc(744, 500, 12, 20),  // Rockruff
                enc(728, 1500, 14, 18), // Popplio
                enc(777, 3000, 16, 16), // Togedemaru
                enc(778, 4500, 20, 14), // Mimikyu
                enc(782, 6500, 24, 10)  // Jangmo-o
            ),
            itemPool = tenItems(
                "Bottle Cap" to "Treasure",
                "Prism Scale" to "Evolution",
                "Heart Scale" to "Treasure",
                "Dive Capsule" to "Capsule",
                "Net Capsule" to "Capsule",
                "Hyper Potion" to "Medicine",
                "Lum Berry" to "Berry",
                "Fresh Water" to "Medicine",
                "Pearl" to "Treasure",
                "Potion" to "Medicine"
            )
        ),
        Course(
            id = "galar_wild_area",
            name = "Highland Expanse",
            regionTag = "Highlands • Gen 8",
            category = CourseCategory.BONUS_GEN5_9,
            minWattsToUnlock = 450,
            weatherBonusType = PokemonType.ELECTRIC,
            wildPool = listOf(
                enc(821, 0, 10, 22),    // Rookidee
                enc(831, 500, 12, 20),  // Wooloo
                enc(835, 1500, 14, 18), // Yamper
                enc(848, 3000, 17, 16), // Toxel
                enc(877, 4500, 20, 14), // Morpeko
                enc(885, 6500, 24, 10)  // Dreepy
            ),
            itemPool = tenItems(
                "Rare Candy" to "Medicine",
                "Nugget" to "Treasure",
                "Quick Capsule" to "Capsule",
                "Dusk Capsule" to "Capsule",
                "Max Potion" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Soda Pop" to "Medicine",
                "Great Capsule" to "Capsule",
                "Super Potion" to "Medicine",
                "Fresh Water" to "Medicine"
            )
        ),
        Course(
            id = "paldea_crater",
            name = "Crystalline Basin",
            regionTag = "Crater • Gen 9",
            category = CourseCategory.BONUS_GEN5_9,
            minWattsToUnlock = 600,
            weatherBonusType = PokemonType.DRAGON,
            wildPool = listOf(
                enc(915, 0, 10, 20),
                enc(921, 500, 12, 20),
                enc(926, 1500, 14, 18),
                enc(935, 3000, 18, 16),
                enc(957, 4500, 20, 14),
                enc(996, 6500, 24, 12),
                enc(1024, 8500, 30, 3)  // Terapagos
            ),
            itemPool = tenItems(
                "Ability Patch" to "Battle",
                "Rare Candy" to "Medicine",
                "Ability Capsule" to "Battle",
                "Luxury Capsule" to "Capsule",
                "Star Piece" to "Treasure",
                "Max Potion" to "Medicine",
                "Sitrus Berry" to "Berry",
                "Lemonade" to "Medicine",
                "Great Capsule" to "Capsule",
                "Potion" to "Medicine"
            )
        )
    )

    fun findById(id: String): Course =
        allCourses.firstOrNull { it.id == id } ?: allCourses.first()

    private val expandedPoolsByCourseId: Map<String, List<CourseEncounter>> by lazy {
        buildExpandedPools()
    }

    /**
     * Returns the full regional/biome encounter pool for [course], combining curated signature
     * encounters with complete 1..1025 National Dex coverage so every species is catchable
     * via PK Radar across its appropriate region and habitat.
     */
    fun effectiveWildPool(course: Course): List<CourseEncounter> =
        expandedPoolsByCourseId[course.id] ?: course.wildPool

    private val habitatsByDex: Map<Int, List<SpeciesRouteSpot>> by lazy {
        val map = LinkedHashMap<Int, MutableList<SpeciesRouteSpot>>()
        allCourses.forEach { course ->
            effectiveWildPool(course).forEach { enc ->
                val list = map.getOrPut(enc.speciesId) { mutableListOf() }
                list += SpeciesRouteSpot(
                    courseId = course.id,
                    courseName = course.name,
                    regionTag = course.regionTag,
                    minSteps = enc.minSteps,
                    level = enc.level,
                    minWattsToUnlock = course.minWattsToUnlock
                )
            }
        }
        map.mapValues { (_, spots) ->
            spots.sortedWith(compareBy<SpeciesRouteSpot> { it.minWattsToUnlock }.thenBy { it.minSteps }.thenBy { it.courseName })
        }
    }

    fun habitatsForSpecies(dexNumber: Int): List<SpeciesRouteSpot> =
        habitatsByDex[dexNumber].orEmpty()

    private fun buildExpandedPools(): Map<String, List<CourseEncounter>> {
        val byRoute = allCourses.associate { course ->
            val seeded = LinkedHashMap<Int, CourseEncounter>()
            course.wildPool.forEach { enc ->
                seeded[enc.speciesId] = enc.copy(weight = enc.weight.coerceAtMost(14))
            }
            course.id to seeded
        }

        NationalDexCatalog.allSpecies().forEach { meta ->
            val encounter = encounterForSpecies(meta)
            routesForSpecies(meta).forEach { routeId ->
                val map = byRoute[routeId]
                if (map != null && meta.dexNumber !in map) {
                    map[meta.dexNumber] = encounter
                }
            }
        }

        // Ensure every single route offers at least 10 zero-step species matching its biome/type
        val stageZeroNonLegendaries = NationalDexCatalog.allSpecies()
            .filter { !it.isLegendaryOrMythical && it.dexNumber !in AchievementCatalog.LEGENDARY_DEX_IDS && it.evolutionStage == 0 }
        allCourses.forEach { course ->
            val map = byRoute[course.id] ?: return@forEach
            var zeroCount = map.values.count { it.minSteps == 0 }
            if (zeroCount < 10) {
                val candidates = stageZeroNonLegendaries
                    .filter { it.dexNumber !in map }
                    .sortedByDescending { if (course.weatherBonusType in it.types) 1 else 0 }
                for (meta in candidates) {
                    if (zeroCount >= 10) break
                    map[meta.dexNumber] = encounterForSpecies(meta)
                    zeroCount++
                }
            }
        }

        return byRoute.mapValues { (_, map) -> map.values.toList() }
    }

    private fun encounterForSpecies(meta: SpeciesMetadata): CourseEncounter {
        val legendary = meta.isLegendaryOrMythical || meta.dexNumber in AchievementCatalog.LEGENDARY_DEX_IDS
        return when {
            legendary -> CourseEncounter(
                speciesId = meta.dexNumber,
                minSteps = 7500,
                level = 30,
                weight = 2
            )
            meta.evolutionStage == 0 -> CourseEncounter(
                speciesId = meta.dexNumber,
                minSteps = 0,
                level = 5 + (meta.dexNumber % 6),
                weight = 12
            )
            meta.evolutionStage == 1 -> CourseEncounter(
                speciesId = meta.dexNumber,
                minSteps = 1000,
                level = 14 + (meta.dexNumber % 6),
                weight = 8
            )
            else -> CourseEncounter(
                speciesId = meta.dexNumber,
                minSteps = 3500,
                level = 22 + (meta.dexNumber % 7),
                weight = 5
            )
        }
    }

    private fun routesForSpecies(meta: SpeciesMetadata): List<String> {
        val routes = LinkedHashSet<String>()
        val types = meta.types
        val primary = meta.primaryType
        val isGen1 = meta.generation == 1

        when (meta.generation) {
            1, 2 -> {
                val biome = when {
                    primary == PokemonType.WATER || primary == PokemonType.ICE ->
                        if (isGen1) "beautiful_beach" else "blue_lake"
                    primary == PokemonType.GRASS || primary == PokemonType.BUG ->
                        if (isGen1) "refreshing_field" else "noisy_forest"
                    primary == PokemonType.FIRE || primary == PokemonType.ROCK ||
                        primary == PokemonType.GROUND || primary == PokemonType.FIGHTING -> "rugged_road"
                    primary == PokemonType.GHOST || primary == PokemonType.DARK ||
                        primary == PokemonType.DRAGON || primary == PokemonType.STEEL -> "dim_cave"
                    primary == PokemonType.ELECTRIC || primary == PokemonType.NORMAL ->
                        if (meta.dexNumber % 2 == 0) "suburban_area" else "refreshing_field"
                    else -> if (isGen1) "town_outskirts" else "noisy_forest"
                }
                routes += biome
            }
            3 -> {
                val biome = when {
                    primary == PokemonType.WATER || primary == PokemonType.ICE -> "warm_beach"
                    primary == PokemonType.FIRE || primary == PokemonType.ROCK ||
                        primary == PokemonType.GROUND || primary == PokemonType.FIGHTING -> "volcano_path"
                    primary == PokemonType.GRASS || primary == PokemonType.BUG ||
                        primary == PokemonType.FLYING || primary == PokemonType.FAIRY -> "treehouse"
                    primary == PokemonType.GHOST || primary == PokemonType.DARK ||
                        primary == PokemonType.DRAGON || primary == PokemonType.STEEL ||
                        primary == PokemonType.PSYCHIC || primary == PokemonType.POISON -> "scary_cave"
                    else -> "hoenn_field"
                }
                routes += biome
            }
            4 -> {
                val biome = when {
                    primary == PokemonType.ICE -> "icy_mountain_rd"
                    primary == PokemonType.GRASS || primary == PokemonType.BUG ||
                        primary == PokemonType.POISON -> "big_forest"
                    primary == PokemonType.WATER -> "white_lake"
                    primary == PokemonType.ELECTRIC || primary == PokemonType.FLYING -> "stormy_beach"
                    primary == PokemonType.FAIRY || primary == PokemonType.PSYCHIC -> "resort"
                    primary == PokemonType.STEEL || primary == PokemonType.ROCK ||
                        primary == PokemonType.GROUND || primary == PokemonType.GHOST ||
                        primary == PokemonType.DARK || primary == PokemonType.DRAGON ||
                        primary == PokemonType.FIRE -> "quiet_cave"
                    else -> "sinnoh_field"
                }
                routes += biome
            }
            5 -> routes += "unova_meadow"
            6 -> routes += "kalos_promenade"
            7 -> routes += "alola_coral_shore"
            8 -> routes += "galar_wild_area"
            else -> routes += "paldea_crater"
        }

        // Thematic cross-listings on Special routes so every Special trail also has rich variety
        if (PokemonType.ELECTRIC in types && (meta.evolutionStage == 0 || meta.dexNumber % 2 == 0)) {
            routes += "yellow_forest"
        }
        if (PokemonType.WATER in types && meta.dexNumber % 3 == 0) {
            routes += "beyond_the_sea"
        }
        if (types.any { it == PokemonType.GHOST || it == PokemonType.DARK || it == PokemonType.FAIRY } && meta.dexNumber % 2 == 0) {
            routes += "nights_skys_edge"
        }
        if (types.any { it == PokemonType.FIGHTING || it == PokemonType.NORMAL || it == PokemonType.FLYING } && meta.dexNumber % 4 == 0) {
            routes += "rally"
        }
        if (types.any { it == PokemonType.PSYCHIC || it == PokemonType.NORMAL || it == PokemonType.FLYING } && meta.dexNumber % 4 == 1) {
            routes += "sightseeing"
        }
        if (types.any { it == PokemonType.DRAGON || it == PokemonType.STEEL || it == PokemonType.FIGHTING } && meta.dexNumber % 3 == 0) {
            routes += "winners_path"
        }
        if (types.any { it == PokemonType.FAIRY || it == PokemonType.GRASS || it == PokemonType.NORMAL } && meta.dexNumber % 4 == 2) {
            routes += "amity_meadow"
        }

        return routes.toList()
    }
}
