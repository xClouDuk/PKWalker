package com.pkwalker.shared.progression

import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.catalog.CourseCatalog

/**
 * Defines the 8 escalating progression Emblems across all non-GameCorner areas of PKWalker.
 * Each unlocked Emblem grants +1 Visitor and +1 Item capacity on strolls (3 base -> 11 max).
 */
object EmblemCatalog {

    const val BASE_STROLL_CAPACITY = 3
    const val MAX_EMBLEMS = 8

    private val gatedCourseIds: Set<String> by lazy {
        CourseCatalog.allCourses.filter { it.minWattsToUnlock > 0 }.map { it.id }.toSet()
    }

    val allEmblems: List<EmblemDefinition> = listOf(
        EmblemDefinition(
            id = "emblem_stride",
            tier = 1,
            name = "Stride Emblem",
            areaLabel = "First Steps",
            description = "Take your first strides together on the Handheld Walker.",
            requirements = listOf(
                EmblemRequirement("steps_2k", "Walk 2,000 lifetime steps", 2_000L)
            ),
            accentColorHex = 0xFF2E7D32L,
            shape = EmblemShape.SHIELD
        ),
        EmblemDefinition(
            id = "emblem_scout",
            tier = 2,
            name = "Scout Emblem",
            areaLabel = "Field Exploration",
            description = "Track down wild visitors and uncover treasures along the trail.",
            requirements = listOf(
                EmblemRequirement("visitors_25", "Befriend 25 wild visitors", 25L),
                EmblemRequirement("finds_30", "Find 30 Dowsing items & partner gifts", 30L)
            ),
            accentColorHex = 0xFF0288D1L,
            shape = EmblemShape.COMPASS
        ),
        EmblemDefinition(
            id = "emblem_sanctuary",
            tier = 3,
            name = "Sanctuary Emblem",
            areaLabel = "PKPark & Growth",
            description = "Build a thriving sanctuary and guide companions through evolution.",
            requirements = listOf(
                EmblemRequirement("park_20", "House 20 companions in PKPark", 20L),
                EmblemRequirement("evo_15", "Complete 15 companion evolutions", 15L)
            ),
            accentColorHex = 0xFF00897BL,
            shape = EmblemShape.LEAF_CREST
        ),
        EmblemDefinition(
            id = "emblem_challenger",
            tier = 4,
            name = "Challenger Emblem",
            areaLabel = "Arena Readiness",
            description = "Prove your squad against rivals, including boosted route challenges.",
            requirements = listOf(
                EmblemRequirement("battles_50", "Win 50 Route Battles", 50L),
                EmblemRequirement("boosted_15", "Win 15 Boosted Route Battles", 15L)
            ),
            accentColorHex = 0xFFF57C00L,
            shape = EmblemShape.CRYSTAL
        ),
        EmblemDefinition(
            id = "emblem_collector",
            tier = 5,
            name = "Collector Emblem",
            areaLabel = "Research & Veteran Squad",
            description = "Expand your PKDex research while training an experienced core squad.",
            requirements = listOf(
                EmblemRequirement("dex_250", "Discover 250 PKDex species", 250L),
                EmblemRequirement("lv60_3", "Raise 3 companions to Lv. 60+", 3L)
            ),
            accentColorHex = 0xFF7B1FA2L,
            shape = EmblemShape.STAR
        ),
        EmblemDefinition(
            id = "emblem_voyager",
            tier = 6,
            name = "Voyager Emblem",
            areaLabel = "Endurance & Expeditions",
            description = "Cover serious distance, unlock far routes, and build lasting bonds.",
            requirements = listOf(
                EmblemRequirement("steps_100k", "Walk 100,000 lifetime steps", 100_000L),
                EmblemRequirement("routes_20", "Unlock 20 Watt-gated routes", 20L),
                EmblemRequirement("bond_25h", "Bond 25 hours with active partners", 25L, isHours = true)
            ),
            accentColorHex = 0xFF1565C0L,
            shape = EmblemShape.HEXAGON
        ),
        EmblemDefinition(
            id = "emblem_champion",
            tier = 7,
            name = "Champion Emblem",
            areaLabel = "League Mastery",
            description = "Dominate hundreds of rival trainers with a battle-hardened team.",
            requirements = listOf(
                EmblemRequirement("battles_500", "Beat 500 trainers in Route Battles", 500L),
                EmblemRequirement("lv80_3", "Raise 3 companions to Lv. 80+", 3L)
            ),
            accentColorHex = 0xFFC2185BL,
            shape = EmblemShape.DIAMOND
        ),
        EmblemDefinition(
            id = "emblem_apex",
            tier = 8,
            name = "Apex Emblem",
            areaLabel = "Grandmaster Pinnacle",
            description = "Master every pillar of PKWalker: endurance, research, and peak training.",
            requirements = listOf(
                EmblemRequirement("dex_600", "Discover 600 PKDex species", 600L),
                EmblemRequirement("steps_250k", "Walk 250,000 lifetime steps", 250_000L),
                EmblemRequirement("lv100_3", "Raise 3 companions to Lv. 100", 3L),
                EmblemRequirement("full_gen_1", "Complete 1 full Generation in PKDex", 1L)
            ),
            accentColorHex = 0xFFFFB300L,
            shape = EmblemShape.CROWN
        )
    )

    private fun measureRequirement(reqId: String, metrics: AchievementMetrics): Long = when (reqId) {
        "steps_2k", "steps_100k", "steps_250k" -> metrics.lifetimeSteps
        "visitors_25" -> metrics.visitorsCaughtCount.toLong()
        "finds_30" -> metrics.itemsFoundCount.toLong() + metrics.giftsReceivedCount.toLong()
        "park_20" -> metrics.parkResidentsCount.toLong()
        "evo_15" -> metrics.evolutionsCompleted.toLong()
        "battles_50", "battles_500" -> metrics.routeBattlesWon.toLong()
        "boosted_15" -> metrics.boostedBattlesWon.toLong()
        "dex_250", "dex_600" -> metrics.pkDexDiscoveredCount.toLong()
        "lv60_3" -> metrics.teamMembersLv60Plus.toLong()
        "lv80_3" -> metrics.teamMembersLv80Plus.toLong()
        "lv100_3" -> metrics.teamMembersLv100.toLong()
        "routes_20" -> metrics.unlockedRouteIds.count { it in gatedCourseIds }.toLong()
        "bond_25h" -> (metrics.totalCompanionSeconds / 3600L)
        "full_gen_1" -> metrics.pkDexCompletedGenerations.toLong()
        else -> 0L
    }.coerceAtLeast(0L)

    fun evaluate(metrics: AchievementMetrics): List<EmblemProgress> = allEmblems.map { def ->
        val reqProgress = def.requirements.map { req ->
            val raw = measureRequirement(req.id, metrics)
            EmblemRequirementProgress(
                requirement = req,
                current = raw.coerceAtMost(req.target),
                met = raw >= req.target
            )
        }
        EmblemProgress(
            definition = def,
            requirements = reqProgress,
            unlocked = reqProgress.all { it.met }
        )
    }

    fun countUnlocked(metrics: AchievementMetrics): Int =
        evaluate(metrics).count { it.unlocked }.coerceIn(0, MAX_EMBLEMS)

    fun strollCapacityFor(unlockedEmblems: Int): Int =
        BASE_STROLL_CAPACITY + unlockedEmblems.coerceIn(0, MAX_EMBLEMS)
}
