package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.CourseItemDrop
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerItem

enum class ItemGroup(val label: String) {
    EVOLUTION("Evolution"),
    HELD_BATTLE("Held Items"),
    BERRY("Berries"),
    TM_HM("TMs & HMs"),
    OTHER("Medicine & Valuables")
}

data class ItemDefinition(
    val itemId: Int,
    val name: String,
    val category: String,
    val group: ItemGroup,
    val description: String,
    val isHoldable: Boolean,
    val typeBoost: PokemonType? = null,
    val dowsingMinSteps: Int = 0,
    val dowsingWeight: Int = 10,
    val shopPriceWatts: Int = 50
)

/**
 * Comprehensive item catalog supporting Dowsing Machine held/evolution discoveries,
 * Box Bag management, companion evolutions, and 3v3 Route Battle held effects.
 */
object ItemCatalog {

    val allItems: List<ItemDefinition> = listOf(
        // Evolution Stones & Special Evolution Items
        ItemDefinition(201, "Fire Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain Flame-attuned companions.", isHoldable = false, dowsingMinSteps = 800, dowsingWeight = 7, shopPriceWatts = 90),
        ItemDefinition(202, "Water Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain Aquatic companions.", isHoldable = false, dowsingMinSteps = 800, dowsingWeight = 7, shopPriceWatts = 90),
        ItemDefinition(203, "Thunder Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain Electric companions.", isHoldable = false, dowsingMinSteps = 800, dowsingWeight = 7, shopPriceWatts = 90),
        ItemDefinition(204, "Leaf Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain Grass companions.", isHoldable = false, dowsingMinSteps = 800, dowsingWeight = 7, shopPriceWatts = 90),
        ItemDefinition(205, "Moon Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain lunar-attuned companions.", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 6, shopPriceWatts = 100),
        ItemDefinition(206, "Sun Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain solar-attuned companions.", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 6, shopPriceWatts = 100),
        ItemDefinition(207, "Shiny Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain radiant companions.", isHoldable = false, dowsingMinSteps = 1500, dowsingWeight = 5, shopPriceWatts = 120),
        ItemDefinition(208, "Dusk Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain shadow-attuned companions.", isHoldable = false, dowsingMinSteps = 1500, dowsingWeight = 5, shopPriceWatts = 120),
        ItemDefinition(209, "Dawn Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain dawn-attuned companions.", isHoldable = false, dowsingMinSteps = 1500, dowsingWeight = 5, shopPriceWatts = 120),
        ItemDefinition(210, "Ice Stone", "Evolution", ItemGroup.EVOLUTION, "Evolves certain frost-attuned companions.", isHoldable = false, dowsingMinSteps = 1000, dowsingWeight = 6, shopPriceWatts = 100),
        ItemDefinition(211, "King's Rock", "Evolution", ItemGroup.EVOLUTION, "Evolves Poliwhirl or Slowpoke cleanly.", isHoldable = true, dowsingMinSteps = 2000, dowsingWeight = 4, shopPriceWatts = 130),
        ItemDefinition(212, "Metal Coat", "Evolution", ItemGroup.EVOLUTION, "Boosts Steel moves by 20% and evolves Onix/Scyther.", isHoldable = true, typeBoost = PokemonType.STEEL, dowsingMinSteps = 1800, dowsingWeight = 5, shopPriceWatts = 130),
        ItemDefinition(213, "Dragon Scale", "Evolution", ItemGroup.EVOLUTION, "Evolves Seadra into Kingdra.", isHoldable = true, dowsingMinSteps = 2200, dowsingWeight = 4, shopPriceWatts = 140),
        ItemDefinition(214, "Up-Grade", "Evolution", ItemGroup.EVOLUTION, "Evolves Porygon into Porygon2.", isHoldable = false, dowsingMinSteps = 2200, dowsingWeight = 4, shopPriceWatts = 135),
        ItemDefinition(215, "Dubious Disc", "Evolution", ItemGroup.EVOLUTION, "Evolves Porygon2 into Porygon-Z.", isHoldable = false, dowsingMinSteps = 2500, dowsingWeight = 3, shopPriceWatts = 150),
        ItemDefinition(216, "Razor Claw", "Evolution", ItemGroup.EVOLUTION, "Raises crit rate and evolves Sneasel at night.", isHoldable = true, dowsingMinSteps = 2000, dowsingWeight = 4, shopPriceWatts = 130),
        ItemDefinition(217, "Razor Fang", "Evolution", ItemGroup.EVOLUTION, "Sharp fang that evolves Gligar at night.", isHoldable = true, dowsingMinSteps = 2000, dowsingWeight = 4, shopPriceWatts = 130),
        ItemDefinition(218, "Link Cord", "Evolution", ItemGroup.EVOLUTION, "Evolves link-evolved companions locally without needing another console.", isHoldable = false, dowsingMinSteps = 1800, dowsingWeight = 5, shopPriceWatts = 125),
        ItemDefinition(219, "Prism Scale", "Evolution", ItemGroup.EVOLUTION, "Iridescent scale that evolves Feebas into Milotic.", isHoldable = false, dowsingMinSteps = 2400, dowsingWeight = 4, shopPriceWatts = 145),
        ItemDefinition(220, "Oval Stone", "Evolution", ItemGroup.EVOLUTION, "Smooth stone that evolves Happiny during daytime.", isHoldable = false, dowsingMinSteps = 1000, dowsingWeight = 6, shopPriceWatts = 95),
        ItemDefinition(225, "Rare Candy", "Medicine", ItemGroup.OTHER, "One-time treat: raises a selected companion's level by +1 (up to Lv.100).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 5, shopPriceWatts = 120),

        // Nature Mints
        ItemDefinition(301, "Adamant Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Adamant (+Atk / -Sp.Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(302, "Jolly Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Jolly (+Speed / -Sp.Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(303, "Modest Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Modest (+Sp.Atk / -Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(304, "Timid Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Timid (+Speed / -Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(305, "Brave Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Brave (+Atk / -Speed).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(306, "Quiet Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Quiet (+Sp.Atk / -Speed).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(307, "Bold Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Bold (+Def / -Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(308, "Impish Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Impish (+Def / -Sp.Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(309, "Calm Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Calm (+Sp.Def / -Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(310, "Careful Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Careful (+Sp.Def / -Sp.Atk).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(311, "Relaxed Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Relaxed (+Def / -Speed).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(312, "Sassy Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Sassy (+Sp.Def / -Speed).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 110),
        ItemDefinition(313, "Serious Mint", "Stat Mint", ItemGroup.OTHER, "Sets a companion's Nature to Serious (balanced neutral stats).", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 95),

        // Ability Modifiers
        ItemDefinition(315, "Ability Capsule", "Ability Mod", ItemGroup.OTHER, "Changes a companion's Ability to another standard Ability for its typing.", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 180),
        ItemDefinition(316, "Ability Patch", "Ability Mod", ItemGroup.OTHER, "Unlocks rare or Hidden Abilities when modifying a companion's Ability.", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 280),

        // EV Training Power Items (Holdable — grant +8 EV per battle win)
        ItemDefinition(320, "Power Weight", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 HP EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),
        ItemDefinition(321, "Power Bracer", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 Attack EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),
        ItemDefinition(322, "Power Belt", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 Defense EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),
        ItemDefinition(323, "Power Lens", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 Sp.Atk EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),
        ItemDefinition(324, "Power Band", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 Sp.Def EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),
        ItemDefinition(325, "Power Anklet", "EV Gear", ItemGroup.OTHER, "Holdable: grants +8 Speed EVs per Route Battle win (within 252/510 caps).", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 3, shopPriceWatts = 140),

        // EV Vitamins (+10 EV directly from Bag)
        ItemDefinition(330, "HP Up", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's HP EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(331, "Protein", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's Attack EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(332, "Iron", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's Defense EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(333, "Calcium", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's Sp.Atk EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(334, "Zinc", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's Sp.Def EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(335, "Carbos", "Vitamin", ItemGroup.OTHER, "Nutrient drink: raises a companion's Speed EVs by +10 (up to 252/510 caps).", isHoldable = false, dowsingMinSteps = 1200, dowsingWeight = 4, shopPriceWatts = 80),
        ItemDefinition(340, "Route Incense", "Incense", ItemGroup.OTHER, "Choose 1 species on your active route for a 60% encounter boost across PK Radar & Route Battles until caught or you switch routes.", isHoldable = false, dowsingMinSteps = 999999, dowsingWeight = 0, shopPriceWatts = 160),

        // Berries
        ItemDefinition(230, "Oran Berry", "Berry", ItemGroup.BERRY, "Consumable: heals 10 HP automatically when holder drops below 50% HP.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 16),
        ItemDefinition(231, "Sitrus Berry", "Berry", ItemGroup.BERRY, "Consumable: heals 25% Max HP when holder drops below 50% HP.", isHoldable = true, dowsingMinSteps = 600, dowsingWeight = 11),
        ItemDefinition(232, "Lum Berry", "Berry", ItemGroup.BERRY, "Wonder berry stored in your Bag (holdable).", isHoldable = true, dowsingMinSteps = 800, dowsingWeight = 7),
        ItemDefinition(233, "Cheri Berry", "Berry", ItemGroup.BERRY, "Spicy red berry held for emergencies.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 12),
        ItemDefinition(234, "Pecha Berry", "Berry", ItemGroup.BERRY, "Sweet pink berry held in your Bag.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 12),
        ItemDefinition(235, "Rawst Berry", "Berry", ItemGroup.BERRY, "Dry green berry soothing burns.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 10, shopPriceWatts = 25),
        ItemDefinition(236, "Chesto Berry", "Berry", ItemGroup.BERRY, "Bitter blue berry encouraging alertness.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 10, shopPriceWatts = 25),
        ItemDefinition(280, "Leppa Berry", "Berry", ItemGroup.BERRY, "Restores move energy during long routes.", isHoldable = true, dowsingMinSteps = 300, dowsingWeight = 8, shopPriceWatts = 35),
        ItemDefinition(281, "Aspear Berry", "Berry", ItemGroup.BERRY, "Sour yellow berry that wards off frost.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 9, shopPriceWatts = 25),
        ItemDefinition(282, "Persim Berry", "Berry", ItemGroup.BERRY, "Aromatic pink berry that keeps focus sharp.", isHoldable = true, dowsingMinSteps = 0, dowsingWeight = 9, shopPriceWatts = 25),
        ItemDefinition(283, "Figy Berry", "Berry", ItemGroup.BERRY, "Spicy berry favored by brave partners.", isHoldable = true, dowsingMinSteps = 500, dowsingWeight = 6, shopPriceWatts = 40),
        ItemDefinition(284, "Wiki Berry", "Berry", ItemGroup.BERRY, "Dry indigo berry favored by thoughtful partners.", isHoldable = true, dowsingMinSteps = 500, dowsingWeight = 6, shopPriceWatts = 40),
        ItemDefinition(285, "Mago Berry", "Berry", ItemGroup.BERRY, "Sweet pink berry favored by agile partners.", isHoldable = true, dowsingMinSteps = 500, dowsingWeight = 6, shopPriceWatts = 40),
        ItemDefinition(286, "Aguav Berry", "Berry", ItemGroup.BERRY, "Bitter green berry favored by resilient partners.", isHoldable = true, dowsingMinSteps = 500, dowsingWeight = 6, shopPriceWatts = 40),
        ItemDefinition(287, "Iapapa Berry", "Berry", ItemGroup.BERRY, "Sour gold berry favored by sturdy partners.", isHoldable = true, dowsingMinSteps = 500, dowsingWeight = 6, shopPriceWatts = 40),
        ItemDefinition(288, "Liechi Berry", "Berry", ItemGroup.BERRY, "Rare berry prized for boosting physical power in a pinch.", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 4, shopPriceWatts = 75),
        ItemDefinition(289, "Salac Berry", "Berry", ItemGroup.BERRY, "Rare berry prized for boosting speed in a pinch.", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 4, shopPriceWatts = 75),
        ItemDefinition(290, "Yache Berry", "Berry", ItemGroup.BERRY, "Crisp berry that cushions Ice-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),
        ItemDefinition(291, "Occa Berry", "Berry", ItemGroup.BERRY, "Warm berry that cushions Fire-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),
        ItemDefinition(292, "Passho Berry", "Berry", ItemGroup.BERRY, "Dewy berry that cushions Water-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),
        ItemDefinition(293, "Wacan Berry", "Berry", ItemGroup.BERRY, "Sparking berry that cushions Electric-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),
        ItemDefinition(294, "Chople Berry", "Berry", ItemGroup.BERRY, "Hardy berry that cushions Fighting-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),
        ItemDefinition(295, "Shuca Berry", "Berry", ItemGroup.BERRY, "Earthen berry that cushions Ground-type impacts.", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 5, shopPriceWatts = 55),

        // Held Battle Gear
        ItemDefinition(240, "Quick Claw", "Held Item", ItemGroup.HELD_BATTLE, "20% chance each turn for holder to strike first regardless of Speed.", isHoldable = true, dowsingMinSteps = 400, dowsingWeight = 10),
        ItemDefinition(241, "Leftovers", "Held Item", ItemGroup.HELD_BATTLE, "Restores 1/16 Max HP at the end of every battle turn.", isHoldable = true, dowsingMinSteps = 1200, dowsingWeight = 6),
        ItemDefinition(242, "Choice Band", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Physical move damage by 1.5x, locking the user into its first move.", isHoldable = true, dowsingMinSteps = 2200, dowsingWeight = 4),
        ItemDefinition(243, "Choice Specs", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Special move damage by 1.5x, locking the user into its first move.", isHoldable = true, dowsingMinSteps = 2200, dowsingWeight = 4),
        ItemDefinition(244, "Choice Scarf", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Speed by 1.5x, locking the user into its first move.", isHoldable = true, dowsingMinSteps = 2200, dowsingWeight = 4),
        ItemDefinition(245, "Focus Sash", "Held Item", ItemGroup.HELD_BATTLE, "Consumable: at full HP, holder survives a lethal hit with 1 HP.", isHoldable = true, dowsingMinSteps = 1500, dowsingWeight = 6),
        ItemDefinition(246, "Life Orb", "Held Item", ItemGroup.HELD_BATTLE, "Boosts attack damage by 1.3x at the cost of 10% Max HP recoil per hit.", isHoldable = true, dowsingMinSteps = 2000, dowsingWeight = 5),
        ItemDefinition(247, "Muscle Band", "Held Item", ItemGroup.HELD_BATTLE, "Slightly boosts Physical move damage by 10%.", isHoldable = true, dowsingMinSteps = 700, dowsingWeight = 8),
        ItemDefinition(248, "Wise Glasses", "Held Item", ItemGroup.HELD_BATTLE, "Slightly boosts Special move damage by 10%.", isHoldable = true, dowsingMinSteps = 700, dowsingWeight = 8),
        ItemDefinition(249, "Expert Belt", "Held Item", ItemGroup.HELD_BATTLE, "Boosts super-effective moves by 20%.", isHoldable = true, dowsingMinSteps = 1400, dowsingWeight = 6),
        ItemDefinition(250, "Assault Vest", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Special Defense against Special attacks by 1.5x.", isHoldable = true, dowsingMinSteps = 1600, dowsingWeight = 5),
        ItemDefinition(251, "Shell Bell", "Held Item", ItemGroup.HELD_BATTLE, "Heals the holder for 1/8 of the damage dealt on each hit.", isHoldable = true, dowsingMinSteps = 1000, dowsingWeight = 7),
        ItemDefinition(252, "Scope Lens", "Held Item", ItemGroup.HELD_BATTLE, "Sharpens focus for a higher critical-hit chance (1.5x damage).", isHoldable = true, dowsingMinSteps = 900, dowsingWeight = 7),
        ItemDefinition(253, "Rocky Helmet", "Held Item", ItemGroup.HELD_BATTLE, "Deals 1/6 Max HP recoil when hit by a Physical move.", isHoldable = true, dowsingMinSteps = 1400, dowsingWeight = 6),
        ItemDefinition(254, "Eviolite", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Defense & Sp. Defense by 1.5x if holder can still evolve.", isHoldable = true, dowsingMinSteps = 1200, dowsingWeight = 6),
        ItemDefinition(255, "Air Balloon", "Held Item", ItemGroup.HELD_BATTLE, "Grants Ground-type immunity until the holder takes damaging contact.", isHoldable = true, dowsingMinSteps = 1000, dowsingWeight = 7),

        // Type-Boosting Held Items
        ItemDefinition(260, "Silk Scarf", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Normal-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.NORMAL, dowsingMinSteps = 400, dowsingWeight = 8),
        ItemDefinition(261, "Charcoal", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Fire-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.FIRE, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(262, "Mystic Water", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Water-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.WATER, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(263, "Miracle Seed", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Grass-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.GRASS, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(264, "Magnet", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Electric-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.ELECTRIC, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(265, "Never-Melt Ice", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Ice-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.ICE, dowsingMinSteps = 600, dowsingWeight = 7),
        ItemDefinition(266, "Black Belt", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Fighting-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.FIGHTING, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(267, "Poison Barb", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Poison-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.POISON, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(268, "Soft Sand", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Ground-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.GROUND, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(269, "Sharp Beak", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Flying-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.FLYING, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(270, "Twisted Spoon", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Psychic-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.PSYCHIC, dowsingMinSteps = 600, dowsingWeight = 7),
        ItemDefinition(271, "Silver Powder", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Bug-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.BUG, dowsingMinSteps = 400, dowsingWeight = 7),
        ItemDefinition(272, "Hard Stone", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Rock-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.ROCK, dowsingMinSteps = 500, dowsingWeight = 7),
        ItemDefinition(273, "Spell Tag", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Ghost-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.GHOST, dowsingMinSteps = 700, dowsingWeight = 7),
        ItemDefinition(274, "Dragon Fang", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Dragon-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.DRAGON, dowsingMinSteps = 900, dowsingWeight = 6),
        ItemDefinition(275, "Black Glasses", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Dark-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.DARK, dowsingMinSteps = 700, dowsingWeight = 7),
        ItemDefinition(276, "Fairy Feather", "Held Item", ItemGroup.HELD_BATTLE, "Boosts Fairy-type moves by 20%.", isHoldable = true, typeBoost = PokemonType.FAIRY, dowsingMinSteps = 700, dowsingWeight = 7)
    ) + TmHmCatalog.allTmHms.map { tm ->
        val moveDef = BattleDataCatalog.findMove(tm.moveName)
        val moveMeta = if (moveDef != null) {
            "${moveDef.type.name} • ${moveDef.category.name} • Pwr ${moveDef.power}"
        } else {
            tm.moveType.name
        }
        val usageNote = if (tm.isHm) "Reusable HM — teaches" else "Single-use TM — teaches"
        ItemDefinition(
            itemId = tm.itemId,
            name = tm.itemName,
            category = tm.category,
            group = ItemGroup.TM_HM,
            description = "$usageNote ${tm.moveName} ($moveMeta) to any companion.",
            isHoldable = false,
            typeBoost = null,
            dowsingMinSteps = tm.dowsingMinSteps,
            dowsingWeight = tm.dowsingWeight,
            shopPriceWatts = tm.shopPriceWatts
        )
    }

    private val byNormalizedName: Map<String, ItemDefinition> = allItems.associateBy { it.name.lowercase() }

    fun findByName(name: String): ItemDefinition? = byNormalizedName[name.trim().lowercase()]

    fun describe(name: String): String =
        findByName(name)?.description ?: "Collected during strolls and stored in your Bag."

    fun isHoldable(name: String): Boolean {
        if (TmHmCatalog.isTmOrHm(name)) return false
        val def = findByName(name)
        return def?.isHoldable ?: !name.endsWith("Stone", ignoreCase = true)
    }

    fun isRareCandy(name: String): Boolean =
        name.trim().equals("Rare Candy", ignoreCase = true)

    fun isTmOrHm(name: String): Boolean = TmHmCatalog.isTmOrHm(name)

    fun isHm(name: String): Boolean = TmHmCatalog.findByItemName(name)?.isHm == true

    fun isMint(name: String): Boolean = mintTargetNature(name) != null

    fun mintTargetNature(name: String): String? {
        val clean = name.trim()
        if (!clean.endsWith(" Mint", ignoreCase = true)) return null
        val def = findByName(clean)
        if (def?.category != "Stat Mint") return null
        return def.name.removeSuffix(" Mint")
    }

    fun isAbilityModifier(name: String): Boolean =
        name.trim().equals("Ability Capsule", ignoreCase = true) ||
            name.trim().equals("Ability Patch", ignoreCase = true)

    fun isAbilityPatch(name: String): Boolean =
        name.trim().equals("Ability Patch", ignoreCase = true)

    fun isVitamin(name: String): Boolean = vitaminStatKey(name) != null

    fun isIncense(name: String): Boolean =
        name.trim().equals("Route Incense", ignoreCase = true)

    fun vitaminStatKey(name: String): String? = when (name.trim().lowercase()) {
        "hp up" -> "hp"
        "protein" -> "atk"
        "iron" -> "def"
        "calcium" -> "spAtk"
        "zinc" -> "spDef"
        "carbos" -> "speed"
        else -> null
    }

    fun powerItemStatKey(name: String): String? = when (name.trim().lowercase()) {
        "power weight" -> "hp"
        "power bracer" -> "atk"
        "power belt" -> "def"
        "power lens" -> "spAtk"
        "power band" -> "spDef"
        "power anklet" -> "speed"
        else -> null
    }

    fun isUsableFromBag(name: String): Boolean {
        val clean = name.trim()
        return isRareCandy(clean) ||
            isTmOrHm(clean) ||
            isMint(clean) ||
            isAbilityModifier(clean) ||
            isVitamin(clean) ||
            isIncense(clean) ||
            groupFor(clean) == ItemGroup.EVOLUTION ||
            clean.equals("Hard Stone", ignoreCase = true)
    }

    fun groupFor(name: String, rawCategory: String = ""): ItemGroup {
        if (TmHmCatalog.isTmOrHm(name)) return ItemGroup.TM_HM
        findByName(name)?.let { return it.group }
        return when {
            rawCategory.equals("TM", ignoreCase = true) || rawCategory.equals("HM", ignoreCase = true) -> ItemGroup.TM_HM
            rawCategory.equals("Berry", ignoreCase = true) || name.endsWith("Berry", ignoreCase = true) -> ItemGroup.BERRY
            rawCategory.equals("Evolution", ignoreCase = true) || name.endsWith("Stone", ignoreCase = true) -> ItemGroup.EVOLUTION
            rawCategory.equals("Held Item", ignoreCase = true) -> ItemGroup.HELD_BATTLE
            else -> ItemGroup.OTHER
        }
    }

    fun toWalkerItem(name: String, quantity: Int = 1): WalkerItem {
        val def = findByName(name)
        return WalkerItem(
            itemId = def?.itemId ?: (300 + kotlin.math.abs(name.hashCode() % 500)),
            name = def?.name ?: name,
            category = def?.category ?: if (name.endsWith("Berry", ignoreCase = true)) "Berry" else "Held Item",
            quantity = quantity.coerceAtLeast(1)
        )
    }

    fun dowsingBonusDrops(course: Course, steps: Int): List<CourseItemDrop> {
        val affinity = course.weatherBonusType
        val nonTmItems = allItems.filter { it.group != ItemGroup.TM_HM && it.dowsingWeight > 0 }
        return nonTmItems
            .filter { steps >= it.dowsingMinSteps }
            .ifEmpty { nonTmItems.filter { it.dowsingMinSteps == 0 } }
            .map { def ->
                val bonusWeight = when {
                    def.typeBoost == affinity -> def.dowsingWeight * 3
                    def.group == ItemGroup.EVOLUTION && isStoneAlignedWithType(def.name, affinity) -> def.dowsingWeight * 2
                    else -> def.dowsingWeight
                }
                CourseItemDrop(
                    itemId = def.itemId,
                    name = def.name,
                    category = def.category,
                    minSteps = def.dowsingMinSteps,
                    weight = bonusWeight
                )
            }
    }

    private fun isStoneAlignedWithType(itemName: String, type: PokemonType): Boolean = when (itemName) {
        "Fire Stone" -> type == PokemonType.FIRE
        "Water Stone" -> type == PokemonType.WATER
        "Thunder Stone" -> type == PokemonType.ELECTRIC
        "Leaf Stone" -> type == PokemonType.GRASS || type == PokemonType.BUG
        "Ice Stone" -> type == PokemonType.ICE
        "Dusk Stone" -> type == PokemonType.DARK || type == PokemonType.GHOST
        "Shiny Stone" -> type == PokemonType.FAIRY || type == PokemonType.FLYING
        "Moon Stone" -> type == PokemonType.NORMAL || type == PokemonType.POISON
        "Sun Stone" -> type == PokemonType.GRASS || type == PokemonType.FIRE
        "Dawn Stone" -> type == PokemonType.PSYCHIC || type == PokemonType.FIGHTING
        "Metal Coat" -> type == PokemonType.STEEL
        "Dragon Scale" -> type == PokemonType.DRAGON
        else -> false
    }
}
