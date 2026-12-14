package com.pkwalker.shared.catalog

import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.model.GrowthRate
import com.pkwalker.shared.model.PokemonType

data class PkDexEntry(
    val dexNumber: Int,
    val speciesName: String,
    val generation: Int,
    val types: List<PokemonType>,
    val stageLabel: String,
    val growthRateLabel: String,
    val fieldNotes: String,
    val habitats: List<SpeciesRouteSpot>,
    val evolvesFrom: List<Pair<Int, String>>,
    val evolvesTo: List<Pair<Int, String>>
)

/**
 * Provides general encyclopedic entries, habitat summaries, evolution-family links,
 * and generation-completion checks across all 1,025 National Index species without
 * any copyrighted text or instance-specific caught stats.
 */
object PkDexEntryCatalog {

    private val dexIdsByGeneration: Map<Int, Set<Int>> by lazy {
        NationalDexCatalog.allSpecies()
            .groupBy { it.generation }
            .mapValues { (_, list) -> list.map { it.dexNumber }.toSet() }
    }

    fun completedGenerationsCount(discoveredDexIds: Set<Int>): Int {
        if (discoveredDexIds.isEmpty()) return 0
        return dexIdsByGeneration.values.count { genSet ->
            genSet.isNotEmpty() && discoveredDexIds.containsAll(genSet)
        }
    }

    fun bestLocationHint(dexNumber: Int): String {
        val spots = CourseCatalog.habitatsForSpecies(dexNumber)
        if (spots.isEmpty()) return "Available through companion evolution or transfers."
        val top = spots.first()
        val unlockText = if (top.minWattsToUnlock == 0) "0W (Unlocked)" else "${top.minWattsToUnlock}W"
        val stepsText = if (top.minSteps == 0) "0+ steps" else "${top.minSteps}+ steps"
        return "Try PK Radar on ${top.courseName} ($unlockText • $stepsText • ~Lv.${top.level})"
    }

    fun entryFor(dexNumber: Int): PkDexEntry {
        val meta = NationalDexCatalog.lookup(dexNumber)
        val habitats = CourseCatalog.habitatsForSpecies(dexNumber)

        val preRules = EvolutionCatalog.rules.filter { it.toDex == meta.dexNumber }
        val nextRules = EvolutionCatalog.rules.filter { it.fromDex == meta.dexNumber }

        val evolvesFrom = preRules.map { rule ->
            rule.fromDex to "${NationalDexCatalog.lookup(rule.fromDex).name} (${formatRuleSummary(rule)})"
        }.distinctBy { it.first }

        val evolvesTo = nextRules.map { rule ->
            rule.toDex to "${NationalDexCatalog.lookup(rule.toDex).name} (${formatRuleSummary(rule)})"
        }.distinctBy { it.first }

        val stageLabel = when {
            meta.isLegendaryOrMythical || meta.dexNumber in AchievementCatalog.LEGENDARY_DEX_IDS ->
                "Legendary / Mythical"
            preRules.isEmpty() && nextRules.isNotEmpty() -> "First Stage"
            preRules.isNotEmpty() && nextRules.isNotEmpty() -> "Middle Stage"
            preRules.isNotEmpty() && nextRules.isEmpty() -> "Final Stage"
            else -> "Single Stage"
        }

        val growthRateLabel = when (meta.growthRate) {
            GrowthRate.FAST -> "Fast"
            GrowthRate.MEDIUM_FAST -> "Medium Fast"
            GrowthRate.MEDIUM_SLOW -> "Medium Slow"
            GrowthRate.SLOW -> "Slow"
            GrowthRate.ERRATIC -> "Erratic"
            GrowthRate.FLUCTUATING -> "Fluctuating"
        }

        val primarySpot = habitats.firstOrNull()
        val typePhrase = meta.types.joinToString("/") { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } }
        val traitClause = traitSentenceFor(meta.primaryType)
        val habitatClause = if (primarySpot != null) {
            "Field trackers most often spot it along ${primarySpot.courseName} (${primarySpot.regionTag})."
        } else {
            "Rarely sighted in open trails; typically registered via evolution or cross-device transfer."
        }
        val legendClause = if (meta.isLegendaryOrMythical || meta.dexNumber in AchievementCatalog.LEGENDARY_DEX_IDS) {
            " An elusive legend that responds only to dedicated long-distance strollers (7,500+ steps)."
        } else {
            ""
        }

        val fieldNotes = "${meta.name} is a $typePhrase-type Generation ${meta.generation} species ($stageLabel). " +
            "$traitClause $habitatClause$legendClause"

        return PkDexEntry(
            dexNumber = meta.dexNumber,
            speciesName = meta.name,
            generation = meta.generation,
            types = meta.types,
            stageLabel = stageLabel,
            growthRateLabel = growthRateLabel,
            fieldNotes = fieldNotes,
            habitats = habitats,
            evolvesFrom = evolvesFrom,
            evolvesTo = evolvesTo
        )
    }

    private fun formatRuleSummary(rule: EvolutionRule): String {
        val parts = buildList {
            rule.minLevel?.let { add("Lv.$it+") }
            rule.requiredItem?.let { add(it) }
            rule.minFriendship?.let { add("Friendship $it+") }
            when (rule.timeOfDay) {
                TimeOfDayRule.DAY -> add("Day")
                TimeOfDayRule.NIGHT -> add("Night")
                TimeOfDayRule.ANY -> Unit
            }
            if (rule.requiresRain) add("Rain")
            rule.requiredMoveType?.let { add("${it.name} Move") }
            rule.requiredGender?.let { add(it.label) }
            rule.minStepsWalked?.let { add("${it} Steps") }
        }
        return parts.joinToString(" • ").ifEmpty { "Level / Condition" }
    }

    private fun traitSentenceFor(type: PokemonType): String = when (type) {
        PokemonType.NORMAL -> "Adaptable and curious, it thrives comfortably alongside everyday walkers."
        PokemonType.FIRE -> "Radiates steady inner warmth and grows livelier in bright, dry weather."
        PokemonType.WATER -> "Drawn to shorelines and rain showers, pacing effortlessly over wet ground."
        PokemonType.GRASS -> "Gathers vitality from sunlight and lush meadows along peaceful trails."
        PokemonType.ELECTRIC -> "Stores brisk static energy that charges faster during active steps and storms."
        PokemonType.ICE -> "Keeps a cool, crystalline composure and feels right at home on frosty ridges."
        PokemonType.FIGHTING -> "Disciplined and tireless, thriving on long, briskly paced training walks."
        PokemonType.POISON -> "Prefers shadowy thickets and damp hollows rich in wild flora."
        PokemonType.GROUND -> "Grounded and resilient, favoring rocky trails and canyon paths."
        PokemonType.FLYING -> "Glides cleanly ahead of wind gusts and surveys wide open horizons."
        PokemonType.PSYCHIC -> "Attuned to subtle surroundings, communicating calm curiosity during quiet strolls."
        PokemonType.BUG -> "Active throughout rustling woods and tall grass patches from dawn onward."
        PokemonType.ROCK -> "Armored by mineral-dense hide shaped along steep crags and cavern walls."
        PokemonType.GHOST -> "Drifts silently through dusk-lit caverns and starry clearings after sundown."
        PokemonType.DRAGON -> "Carries ancient, formidable vitality prized by seasoned long-distance explorers."
        PokemonType.DARK -> "Alert and independent, roaming quiet outskirts and moonlit trails."
        PokemonType.STEEL -> "Reinforced with metallic endurance built for rugged, high-elevation routes."
        PokemonType.FAIRY -> "Playful and luminous, drawn to serene glades and strong companion bonds."
    }
}
