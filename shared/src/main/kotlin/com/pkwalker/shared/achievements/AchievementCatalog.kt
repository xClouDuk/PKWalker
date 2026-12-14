package com.pkwalker.shared.achievements

import com.pkwalker.shared.catalog.CourseCatalog

object AchievementCatalog {

    val LEGENDARY_DEX_IDS: Set<Int> = buildSet {
        addAll(144..146)
        add(150); add(151)
        addAll(243..245)
        addAll(249..251)
        addAll(377..386)
        addAll(480..494)
        addAll(638..649)
        addAll(716..721)
        addAll(785..809)
        addAll(888..898)
        add(905)
        addAll(1001..1025)
    }

    private val coreAchievements: List<AchievementDefinition> = listOf(
        // Steps & Watts
        AchievementDefinition(
            id = "first_steps",
            title = "First Stride",
            description = "Walk 100 steps with a companion on your watch.",
            category = AchievementCategory.STEPS,
            rarity = AchievementRarity.COMMON,
            targetProgress = 100L,
            playGamesAchievementId = "pgs_pkwalker_first_steps"
        ),
        AchievementDefinition(
            id = "trail_walker",
            title = "Trail Walker",
            description = "Reach 5,000 lifetime steps across your strolls.",
            category = AchievementCategory.STEPS,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 5_000L,
            playGamesAchievementId = "pgs_pkwalker_trail_walker"
        ),
        AchievementDefinition(
            id = "marathon_stride",
            title = "Marathon Stride",
            description = "Reach 25,000 lifetime steps on PKWalker.",
            category = AchievementCategory.STEPS,
            rarity = AchievementRarity.RARE,
            targetProgress = 25_000L,
            playGamesAchievementId = "pgs_pkwalker_marathon_stride"
        ),
        AchievementDefinition(
            id = "watt_hoarder",
            title = "Watt Collector",
            description = "Accumulate 500 lifetime Watts.",
            category = AchievementCategory.STEPS,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 500L,
            playGamesAchievementId = "pgs_pkwalker_watt_collector"
        ),

        // Discovery
        AchievementDefinition(
            id = "first_visitor",
            title = "New Trail Friend",
            description = "Befriend your first wild visitor using PK Radar.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.COMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_first_visitor"
        ),
        AchievementDefinition(
            id = "first_treasure",
            title = "Treasure Hunter",
            description = "Uncover your first item with Dowsing or a Gift.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.COMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_first_treasure"
        ),
        AchievementDefinition(
            id = "caught_rare",
            title = "Caught Something Rare",
            description = "Befriend a rare high-step or sparkling visitor.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_caught_rare"
        ),
        AchievementDefinition(
            id = "caught_legendary",
            title = "Caught Something Legendary",
            description = "Encounter or welcome a legendary/mythical companion.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.LEGENDARY,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_caught_legendary"
        ),
        AchievementDefinition(
            id = "sparkling_find",
            title = "Sparkling Find",
            description = "Welcome a shiny companion into PKWalker.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.EPIC,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_sparkling_find"
        ),
        AchievementDefinition(
            id = "thoughtful_gift",
            title = "Thoughtful Companion",
            description = "Receive a wake-up gift from your strolling partner.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_thoughtful_gift"
        ),
        AchievementDefinition(
            id = "pkdex_10",
            title = "Field Apprentice",
            description = "Discover 10 unique species in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.COMMON,
            targetProgress = 10L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_10"
        ),
        AchievementDefinition(
            id = "pkdex_50",
            title = "Field Naturalist",
            description = "Discover 50 unique species in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 50L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_50"
        ),
        AchievementDefinition(
            id = "pkdex_150",
            title = "Regional Chronicler",
            description = "Discover 150 unique species in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 150L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_150"
        ),
        AchievementDefinition(
            id = "pkdex_500",
            title = "World Explorer",
            description = "Discover 500 unique species in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.EPIC,
            targetProgress = 500L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_500"
        ),
        AchievementDefinition(
            id = "pkdex_1025",
            title = "Complete PKDex",
            description = "Discover all 1,025 species in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.LEGENDARY,
            targetProgress = 1025L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_1025"
        ),
        AchievementDefinition(
            id = "pkdex_gen_complete",
            title = "Era Archivist",
            description = "Discover every species from any complete generation (Gen 1–9) in your PKDex.",
            category = AchievementCategory.DISCOVERY,
            rarity = AchievementRarity.EPIC,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_pkdex_gen_complete"
        ),

        // Companion Bond Hours (tracked in seconds: 5h, 10h, 50h, 100h)
        AchievementDefinition(
            id = "bond_5h",
            title = "Afternoon Stroll",
            description = "Spend 5 hours strolling alongside your companion.",
            category = AchievementCategory.BOND,
            rarity = AchievementRarity.COMMON,
            targetProgress = 5L * 3600L,
            playGamesAchievementId = "pgs_pkwalker_bond_5h"
        ),
        AchievementDefinition(
            id = "bond_10h",
            title = "Steady Companions",
            description = "Spend 10 hours strolling alongside your companion.",
            category = AchievementCategory.BOND,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 10L * 3600L,
            playGamesAchievementId = "pgs_pkwalker_bond_10h"
        ),
        AchievementDefinition(
            id = "bond_50h",
            title = "Trusted Partners",
            description = "Spend 50 hours strolling alongside your companion.",
            category = AchievementCategory.BOND,
            rarity = AchievementRarity.RARE,
            targetProgress = 50L * 3600L,
            playGamesAchievementId = "pgs_pkwalker_bond_50h"
        ),
        AchievementDefinition(
            id = "bond_100h",
            title = "Inseparable Bond",
            description = "Spend 100 hours strolling alongside your companion.",
            category = AchievementCategory.BOND,
            rarity = AchievementRarity.LEGENDARY,
            targetProgress = 100L * 3600L,
            playGamesAchievementId = "pgs_pkwalker_bond_100h"
        ),

        // Transfers & PKPark
        AchievementDefinition(
            id = "first_transfer",
            title = "Bridge Builder",
            description = "Complete your first transfer via Watch, PKForge, or Console FTP.",
            category = AchievementCategory.TRANSFERS,
            rarity = AchievementRarity.COMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_first_transfer"
        ),
        AchievementDefinition(
            id = "park_curator",
            title = "PKPark Curator",
            description = "Have 5 residents roaming together in PKPark.",
            category = AchievementCategory.PARK,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 5L,
            playGamesAchievementId = "pgs_pkwalker_park_curator"
        ),

        // Route Battles
        AchievementDefinition(
            id = "battle_win_1",
            title = "First Challenger",
            description = "Win your first 3v3 Route Battle.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.COMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_battle_win_1"
        ),
        AchievementDefinition(
            id = "battle_win_10",
            title = "Route Regular",
            description = "Win 10 Route Battles.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 10L,
            playGamesAchievementId = "pgs_pkwalker_battle_win_10"
        ),
        AchievementDefinition(
            id = "battle_win_25",
            title = "Route Veteran",
            description = "Win 25 Route Battles.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.RARE,
            targetProgress = 25L,
            playGamesAchievementId = "pgs_pkwalker_battle_win_25"
        ),
        AchievementDefinition(
            id = "battle_win_50",
            title = "Route Champion",
            description = "Win 50 Route Battles.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.EPIC,
            targetProgress = 50L,
            playGamesAchievementId = "pgs_pkwalker_battle_win_50"
        ),
        AchievementDefinition(
            id = "boosted_win_5",
            title = "Watt Contender",
            description = "Win 5 Watt-Boosted (15W) Route Battles.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 5L,
            playGamesAchievementId = "pgs_pkwalker_boosted_win_5"
        ),
        AchievementDefinition(
            id = "boosted_win_25",
            title = "Watt Master",
            description = "Win 25 Watt-Boosted (15W) Route Battles.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.EPIC,
            targetProgress = 25L,
            playGamesAchievementId = "pgs_pkwalker_boosted_win_25"
        ),
        AchievementDefinition(
            id = "battle_scout",
            title = "Trail Scout",
            description = "Trigger a bonus Handheld route encounter from a Watt-Boosted Battle.",
            category = AchievementCategory.BATTLES,
            rarity = AchievementRarity.RARE,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_battle_scout"
        ),

        // Companion Level & Full Squad Mastery
        AchievementDefinition(
            id = "companion_lv_60",
            title = "Seasoned Partner",
            description = "Raise any companion to Level 60.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 60L,
            playGamesAchievementId = "pgs_pkwalker_companion_lv_60"
        ),
        AchievementDefinition(
            id = "companion_lv_80",
            title = "Elite Partner",
            description = "Raise any companion to Level 80.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 80L,
            playGamesAchievementId = "pgs_pkwalker_companion_lv_80"
        ),
        AchievementDefinition(
            id = "companion_lv_100",
            title = "Peak Mastery",
            description = "Raise any companion to Level 100.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.LEGENDARY,
            targetProgress = 100L,
            playGamesAchievementId = "pgs_pkwalker_companion_lv_100"
        ),
        AchievementDefinition(
            id = "full_team_lv_60",
            title = "Veteran Squad (Lv.60+)",
            description = "Assemble a full 3v3 battle team of Level 60+ companions.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 3L,
            playGamesAchievementId = "pgs_pkwalker_full_team_lv_60"
        ),
        AchievementDefinition(
            id = "full_team_lv_80",
            title = "Elite Squad (Lv.80+)",
            description = "Assemble a full 3v3 battle team of Level 80+ companions.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.EPIC,
            targetProgress = 3L,
            playGamesAchievementId = "pgs_pkwalker_full_team_lv_80"
        ),
        AchievementDefinition(
            id = "full_team_lv_100",
            title = "Apex Squad (Lv.100)",
            description = "Assemble a full 3v3 battle team of Level 100 companions.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.LEGENDARY,
            targetProgress = 3L,
            playGamesAchievementId = "pgs_pkwalker_full_team_lv_100"
        ),
        AchievementDefinition(
            id = "first_evolution",
            title = "First Evolution",
            description = "Evolve a companion for the first time.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.COMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_first_evolution"
        ),
        AchievementDefinition(
            id = "evolution_adept",
            title = "Evolution Adept",
            description = "Evolve companions 5 times.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 5L,
            playGamesAchievementId = "pgs_pkwalker_evolution_adept"
        ),
        AchievementDefinition(
            id = "final_form_evolution",
            title = "Peak Form",
            description = "Evolve a companion all the way to the end of its evolution line.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_final_form_evolution"
        ),
        AchievementDefinition(
            id = "friendship_evolution",
            title = "Bond Beyond Words",
            description = "Evolve a companion through Friendship.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.RARE,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_friendship_evolution"
        ),
        AchievementDefinition(
            id = "item_evolution",
            title = "Stone Awakener",
            description = "Evolve a companion using an Evolution Stone or Item.",
            category = AchievementCategory.MASTERY,
            rarity = AchievementRarity.UNCOMMON,
            targetProgress = 1L,
            playGamesAchievementId = "pgs_pkwalker_item_evolution"
        )
    )

    private val routeUnlockAchievements: List<AchievementDefinition> = CourseCatalog.allCourses
        .filter { it.minWattsToUnlock > 0 }
        .map { course ->
            val rarity = when {
                course.minWattsToUnlock >= 5000 -> AchievementRarity.EPIC
                course.minWattsToUnlock >= 1000 -> AchievementRarity.RARE
                course.minWattsToUnlock >= 300 -> AchievementRarity.UNCOMMON
                else -> AchievementRarity.COMMON
            }
            AchievementDefinition(
                id = routeAchievementId(course.id),
                title = "Route Unlocked: ${course.name}",
                description = "Earn ${course.minWattsToUnlock} lifetime Watts to unlock ${course.name} (${course.regionTag}).",
                category = AchievementCategory.ROUTES,
                rarity = rarity,
                targetProgress = course.minWattsToUnlock.toLong(),
                playGamesAchievementId = "pgs_pkwalker_route_${course.id}"
            )
        }

    val allAchievements: List<AchievementDefinition> = coreAchievements + routeUnlockAchievements

    fun routeAchievementId(courseId: String): String = "route_unlock_$courseId"

    fun findById(id: String): AchievementDefinition? = allAchievements.firstOrNull { it.id == id }
}
