package com.pkwalker.shared.events

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon
import kotlin.random.Random

/**
 * Pure-Kotlin GitHub-driven free Battlepass / Seasonal Events engine.
 * - Supports ACTIVE, ARCHIVED (permanent anti-FOMO replay), and UPCOMING teaser events.
 * - Tracks delta activity points only while an event pass is active.
 */
object EventEngine {

    const val EP_PER_100_STEPS = 10
    const val EP_VISITOR_CAUGHT = 25
    const val EP_DOWSING_FOUND = 15
    const val EP_GIFT_CHECKED = 20
    const val EP_ROUTE_BATTLE_WIN = 30
    const val EP_BOOSTED_BATTLE_WIN = 50
    const val EP_EVOLUTION = 60

    fun isPlayable(def: EventPassDefinition): Boolean =
        def.status == EventPassStatus.ACTIVE || def.status == EventPassStatus.ARCHIVED

    fun maxPoints(def: EventPassDefinition): Int =
        def.tiers.maxOfOrNull { it.requiredPoints } ?: 0

    fun applyActivity(
        progress: EventProgressState,
        deltaSteps: Int = 0,
        visitorsCaught: Int = 0,
        dowsingFinds: Int = 0,
        giftsChecked: Int = 0,
        routeBattlesWon: Int = 0,
        boostedBattlesWon: Int = 0,
        evolutionsCompleted: Int = 0
    ): EventProgressState {
        val safeSteps = deltaSteps.coerceAtLeast(0)
        val prevSteps = progress.stepsEarned.coerceAtLeast(0L)
        val nextSteps = prevSteps + safeSteps.toLong()
        val stepBucketsEarned = ((nextSteps / 100L) - (prevSteps / 100L)).toInt().coerceAtLeast(0)

        val safeVisitors = visitorsCaught.coerceAtLeast(0)
        val safeDowsing = dowsingFinds.coerceAtLeast(0)
        val safeGifts = giftsChecked.coerceAtLeast(0)
        val safeNormalWins = routeBattlesWon.coerceAtLeast(0)
        val safeBoostedWins = boostedBattlesWon.coerceAtLeast(0)
        val safeEvos = evolutionsCompleted.coerceAtLeast(0)

        val gainedPoints =
            stepBucketsEarned * EP_PER_100_STEPS +
                safeVisitors * EP_VISITOR_CAUGHT +
                safeDowsing * EP_DOWSING_FOUND +
                safeGifts * EP_GIFT_CHECKED +
                safeNormalWins * EP_ROUTE_BATTLE_WIN +
                safeBoostedWins * EP_BOOSTED_BATTLE_WIN +
                safeEvos * EP_EVOLUTION

        return progress.copy(
            points = progress.points + gainedPoints,
            stepsEarned = nextSteps,
            visitorsCaught = progress.visitorsCaught + safeVisitors,
            dowsingFinds = progress.dowsingFinds + safeDowsing,
            giftsChecked = progress.giftsChecked + safeGifts,
            battlesWon = progress.battlesWon + safeNormalWins + safeBoostedWins,
            evolutionsCompleted = progress.evolutionsCompleted + safeEvos
        )
    }

    fun unclaimedTiers(def: EventPassDefinition, progress: EventProgressState): List<EventTierDefinition> =
        def.tiers.filter { tier ->
            progress.points >= tier.requiredPoints && tier.tier !in progress.claimedTiers
        }.sortedBy { it.tier }

    fun materializeCompanion(
        reward: EventRewardSpec,
        eventTitle: String,
        otName: String,
        otId: Int,
        otSid: Int,
        rng: Random = Random.Default
    ): WalkerPokemon {
        val base = NationalDexCatalog.createPokemon(
            dexNumber = reward.speciesId.coerceIn(1, NationalDexCatalog.MAX_DEX),
            level = reward.speciesLevel.coerceIn(1, 100),
            isShiny = reward.isShiny,
            source = eventTitle.ifBlank { "Seasonal Event" },
            otName = otName,
            otId = otId,
            otSecretId = otSid,
            rng = rng
        )
        val floor = reward.minIv.coerceIn(0, 31)
        val hiIvs = StatSpread(
            hp = rng.nextInt(floor, 32),
            atk = rng.nextInt(floor, 32),
            def = rng.nextInt(floor, 32),
            spAtk = rng.nextInt(floor, 32),
            spDef = rng.nextInt(floor, 32),
            speed = rng.nextInt(floor, 32)
        )
        val validMoves = reward.moves
            .mapNotNull { BattleDataCatalog.findMove(it)?.name }
            .distinct()
            .take(4)
            .ifEmpty { base.moves }
        val validHeld = reward.heldItemName?.trim()?.takeIf {
            it.isNotEmpty() && ItemCatalog.findByName(it) != null
        }
        val natureName = BattleDataCatalog.findNature(reward.nature).name
        return base.copy(
            nature = natureName,
            ivs = hiIvs,
            moves = validMoves,
            heldItemName = validHeld,
            friendship = 120,
            customMovesModified = reward.moves.isNotEmpty()
        )
    }

    fun bundledManifest(): EventCatalogManifest = EventCatalogManifest(
        schemaVersion = 1,
        updatedAtIso = "2026-12-17",
        events = listOf(
            EventPassDefinition(
                id = "winter_solstice",
                title = "Winter Solstice Festival",
                subtitle = "10 Free Tiers • ★ Shiny Glaceon Finale",
                description = "Celebrate the winter season by walking, befriending visitors, dowsing treasures, checking partner gifts, and winning Route Battles. Progress stays permanently unlockable with zero FOMO.",
                status = EventPassStatus.ACTIVE,
                seasonTag = "WINTER 2026",
                artworkTheme = "winter_solstice",
                primaryHex = 0xFF0F2942L,
                secondaryHex = 0xFF1B4F72L,
                accentHex = 0xFF7DD3FCL,
                featuredSpeciesId = 471,
                featuredShiny = true,
                featuredCaption = "Tier 10 Grand Prize: ★ Shiny Glaceon",
                minAppVersion = "1.6.0",
                habitatPreset = EventHabitatPreset(
                    id = "frostpine_clearing",
                    label = "Frostpine Clearing",
                    grassPrimaryHex = 0xFF8FB8D8L,
                    grassAltHex = 0xFF7BA7CAL,
                    treeOuterHex = 0xFF1D4E4FL,
                    treeInnerHex = 0xFF337A78L,
                    pathHex = 0xFFDCEEF8L,
                    waterHex = 0xFF3B82B8L,
                    waterShimmerHex = 0xFFE0F7FAL,
                    particleStyle = "SNOW"
                ),
                tiers = listOf(
                    EventTierDefinition(
                        tier = 1,
                        requiredPoints = 100,
                        title = "Trail Scent",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "1× Route Incense",
                                itemName = "Route Incense",
                                itemQuantity = 1
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 2,
                        requiredPoints = 250,
                        title = "Fireside Rations",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.WATTS,
                                label = "+50W",
                                watts = 50
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "3× Sitrus Berry",
                                itemName = "Sitrus Berry",
                                itemQuantity = 3
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 3,
                        requiredPoints = 450,
                        title = "Frostbound Relics",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Ice Stone",
                                itemName = "Ice Stone",
                                itemQuantity = 1
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Never-Melt Ice",
                                itemName = "Never-Melt Ice",
                                itemQuantity = 1
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 4,
                        requiredPoints = 700,
                        title = "Solstice Courier",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.COMPANION,
                                label = "Lv.15 Delibird (holding Rare Candy)",
                                speciesId = 225,
                                speciesLevel = 15,
                                isShiny = false,
                                nature = "Jolly",
                                heldItemName = "Rare Candy",
                                moves = listOf("Ice Shard", "Ice Beam", "Aerial Ace", "Fly"),
                                minIv = 22
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 5,
                        requiredPoints = 950,
                        title = "Subzero Technique",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "TM13 Ice Beam",
                                itemName = "TM13 Ice Beam",
                                itemQuantity = 1
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Modest Mint",
                                itemName = "Modest Mint",
                                itemQuantity = 1
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 6,
                        requiredPoints = 1250,
                        title = "Botanist's Bundle",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "3× Route Incense",
                                itemName = "Route Incense",
                                itemQuantity = 3
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 7,
                        requiredPoints = 1550,
                        title = "Special Conditioning",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Power Lens",
                                itemName = "Power Lens",
                                itemQuantity = 1
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "2× Calcium",
                                itemName = "Calcium",
                                itemQuantity = 2
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Ability Capsule",
                                itemName = "Ability Capsule",
                                itemQuantity = 1
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 8,
                        requiredPoints = 1850,
                        title = "Sanctuary Snowfall",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.PARK_HABITAT,
                                label = "PKPark Habitat: Frostpine Clearing",
                                habitatId = "frostpine_clearing"
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 9,
                        requiredPoints = 2150,
                        title = "Aurora Treasury",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.ITEM,
                                label = "Ability Patch",
                                itemName = "Ability Patch",
                                itemQuantity = 1
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.WATTS,
                                label = "+150W",
                                watts = 150
                            )
                        )
                    ),
                    EventTierDefinition(
                        tier = 10,
                        requiredPoints = 2500,
                        title = "Solstice Crowning Prize",
                        rewards = listOf(
                            EventRewardSpec(
                                kind = EventRewardKind.COMPANION,
                                label = "★ Shiny Lv.30 Glaceon (Modest • High IV • Leftovers)",
                                speciesId = 471,
                                speciesLevel = 30,
                                isShiny = true,
                                nature = "Modest",
                                heldItemName = "Leftovers",
                                moves = listOf("Ice Beam", "Blizzard", "Shadow Ball", "Water Pulse"),
                                minIv = 28
                            ),
                            EventRewardSpec(
                                kind = EventRewardKind.BADGE,
                                label = "Event Title: Solstice Star",
                                badgeTitle = "Solstice Star"
                            )
                        )
                    )
                )
            ),
            EventPassDefinition(
                id = "blossom_breeze",
                title = "Blossom Breeze Walk",
                subtitle = "Upcoming Spring Pass • Preview",
                description = "Drifting cherry blossoms are on the horizon! Check back for new spring companions, Route Incense bundles, Leaf & Sun Stones, a Blossom Grove PKPark habitat, and a shiny spring finale—always permanently playable.",
                status = EventPassStatus.UPCOMING,
                seasonTag = "UPCOMING • SPRING",
                artworkTheme = "blossom_breeze",
                primaryHex = 0xFF5D2A42L,
                secondaryHex = 0xFF8C4A66L,
                accentHex = 0xFFF9A8D4L,
                featuredSpeciesId = 470,
                featuredShiny = true,
                featuredCaption = "Coming Soon: Spring Companions, Blossom Grove & Route Incense",
                minAppVersion = "1.6.0",
                tiers = emptyList()
            )
        )
    )
}
