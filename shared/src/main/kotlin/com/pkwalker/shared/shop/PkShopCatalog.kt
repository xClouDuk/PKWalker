package com.pkwalker.shared.shop

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.ItemDefinition
import com.pkwalker.shared.catalog.ItemGroup
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.TmHmCatalog
import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.WalkerPokemon
import kotlin.random.Random

enum class PkShopCategory(val label: String) {
    HELD_ITEMS("Held Items"),
    BERRIES("Berries"),
    TM_HMS("TMs & HMs"),
    OTHER("Other"),
    SPECIAL("Special / Events")
}

data class PkShopOffer(
    val itemName: String,
    val category: PkShopCategory,
    val priceWatts: Int,
    val description: String,
    val badgeText: String = "",
    val isSpecialLegendaryLure: Boolean = false
)

/**
 * Daily rotating PKShop catalog:
 * - Held Items: 10 randomly selected distinct held battle items per day
 * - Berries: 10 randomly selected distinct berries per day
 * - TMs & HMs: 10 randomly selected distinct Gen VII TMs / Gen VI HMs per day
 * - Special / Events: Astral Beacon (spawns a legendary encounter in the current stroll zone)
 */
object PkShopCatalog {

    const val ITEMS_PER_DAILY_CATEGORY = 10
    const val ASTRAL_BEACON_NAME = "Astral Beacon"
    const val ASTRAL_BEACON_PRICE_WATTS = 500

    private val heldItemPool: List<ItemDefinition> by lazy {
        ItemCatalog.allItems.filter { it.group == ItemGroup.HELD_BATTLE }
    }

    private val berryPool: List<ItemDefinition> by lazy {
        ItemCatalog.allItems.filter { it.group == ItemGroup.BERRY }
    }

    private val otherPool: List<ItemDefinition> by lazy {
        ItemCatalog.allItems.filter { it.group == ItemGroup.EVOLUTION || it.group == ItemGroup.OTHER }
    }

    private fun heldItemPrice(def: ItemDefinition): Int = when {
        def.dowsingMinSteps >= 2000 -> 180
        def.dowsingMinSteps >= 1200 -> 130
        def.dowsingMinSteps >= 700 -> 90
        else -> 60
    }

    fun dailyStockFor(
        epochDay: Long,
        userSalt: Long = 1L
    ): Map<PkShopCategory, List<PkShopOffer>> {
        val heldRng = Random(epochDay * 1_000_003L xor userSalt xor 0x11A5L)
        val berryRng = Random(epochDay * 1_000_033L xor userSalt xor 0x22B7L)
        val tmRng = Random(epochDay * 1_000_037L xor userSalt xor 0x33C9L)
        val otherRng = Random(epochDay * 1_000_039L xor userSalt xor 0x44DBL)

        val heldOffers = heldItemPool.shuffled(heldRng)
            .take(ITEMS_PER_DAILY_CATEGORY)
            .map { def ->
                PkShopOffer(
                    itemName = def.name,
                    category = PkShopCategory.HELD_ITEMS,
                    priceWatts = heldItemPrice(def),
                    description = def.description,
                    badgeText = def.typeBoost?.name ?: "BATTLE"
                )
            }

        val berryOffers = berryPool.shuffled(berryRng)
            .take(ITEMS_PER_DAILY_CATEGORY)
            .map { def ->
                PkShopOffer(
                    itemName = def.name,
                    category = PkShopCategory.BERRIES,
                    priceWatts = def.shopPriceWatts,
                    description = def.description,
                    badgeText = "BERRY"
                )
            }

        val tmOffers = TmHmCatalog.allTmHms.shuffled(tmRng)
            .take(ITEMS_PER_DAILY_CATEGORY)
            .map { tm ->
                val itemDef = ItemCatalog.findByName(tm.itemName)
                PkShopOffer(
                    itemName = tm.itemName,
                    category = PkShopCategory.TM_HMS,
                    priceWatts = tm.shopPriceWatts,
                    description = itemDef?.description ?: "Teaches ${tm.moveName} to any companion.",
                    badgeText = "${tm.category} • ${tm.moveType.name}"
                )
            }

        val otherOffers = otherPool.shuffled(otherRng)
            .take(ITEMS_PER_DAILY_CATEGORY)
            .map { def ->
                PkShopOffer(
                    itemName = def.name,
                    category = PkShopCategory.OTHER,
                    priceWatts = def.shopPriceWatts,
                    description = def.description,
                    badgeText = def.category.uppercase()
                )
            }

        val specialOffers = listOf(
            PkShopOffer(
                itemName = ASTRAL_BEACON_NAME,
                category = PkShopCategory.SPECIAL,
                priceWatts = ASTRAL_BEACON_PRICE_WATTS,
                description = "Single-use resonance beacon: immediately summons a Legendary or Mythical visitor encounter in your current stroll zone (re-buyable).",
                badgeText = "EVENT LURE",
                isSpecialLegendaryLure = true
            )
        )

        return linkedMapOf(
            PkShopCategory.HELD_ITEMS to heldOffers,
            PkShopCategory.BERRIES to berryOffers,
            PkShopCategory.TM_HMS to tmOffers,
            PkShopCategory.OTHER to otherOffers,
            PkShopCategory.SPECIAL to specialOffers
        )
    }

    fun rollLegendaryForCourse(
        course: Course,
        partnerLevel: Int,
        otName: String,
        otId: Int,
        otSid: Int,
        rng: Random = Random.Default
    ): WalkerPokemon {
        val routeLegendaries = CourseCatalog.effectiveWildPool(course)
            .filter { it.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS }
        val chosenDex = if (routeLegendaries.isNotEmpty()) {
            routeLegendaries[rng.nextInt(routeLegendaries.size)].speciesId
        } else {
            val typeAligned = AchievementCatalog.LEGENDARY_DEX_IDS.filter { dex ->
                val meta = NationalDexCatalog.lookup(dex)
                meta.primaryType == course.weatherBonusType || meta.secondaryType == course.weatherBonusType
            }
            val pool = typeAligned.ifEmpty { AchievementCatalog.LEGENDARY_DEX_IDS.toList() }
            pool[rng.nextInt(pool.size)]
        }
        val spawnLevel = partnerLevel.coerceIn(20, 50)
        val isShiny = rng.nextInt(100) == 0
        return NationalDexCatalog.createPokemon(
            dexNumber = chosenDex,
            level = spawnLevel,
            isShiny = isShiny,
            source = "Astral Beacon (${course.name})",
            otName = otName,
            otId = otId,
            otSecretId = otSid,
            rng = rng
        ).copy(friendship = 70)
    }
}
