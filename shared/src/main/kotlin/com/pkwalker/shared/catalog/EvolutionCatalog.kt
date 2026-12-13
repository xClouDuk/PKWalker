package com.pkwalker.shared.catalog

import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState

enum class TimeOfDayRule {
    ANY,
    DAY,
    NIGHT
}

data class EvolutionRule(
    val fromDex: Int,
    val toDex: Int,
    val minLevel: Int? = null,
    val requiredItem: String? = null,
    val minFriendship: Int? = null,
    val timeOfDay: TimeOfDayRule = TimeOfDayRule.ANY,
    val requiresRain: Boolean = false,
    val requiredMoveType: PokemonType? = null,
    val requiredGender: CompanionGender? = null,
    val minStepsWalked: Long? = null
)

data class EvolutionCandidate(
    val rule: EvolutionRule,
    val targetSpeciesName: String,
    val summary: String,
    val isEligible: Boolean,
    val missingReason: String?
)

/**
 * Evolutions triggered from the Box detail card using companion level,
 * steps-boosted friendship, real local time (Day/Night), active real-world
 * weather (e.g., Sliggoo -> Goodra during Rain), and Evolution Stones/Items.
 */
object EvolutionCatalog {

    val rules: List<EvolutionRule> by lazy { loadRules() }

    private fun loadRules(): List<EvolutionRule> {
        val stream = EvolutionCatalog::class.java.getResourceAsStream("/evolutions_1025.tsv")
            ?: return emptyList()
        val parsed = mutableListOf<EvolutionRule>()
        stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val parts = line.split('|')
                if (parts.size < 2) return@forEach
                val fromDex = parts[0].toIntOrNull() ?: return@forEach
                val toDex = parts[1].toIntOrNull() ?: return@forEach
                if (fromDex == toDex) return@forEach
                val minLevel = parts.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                val requiredItem = parts.getOrNull(3)?.takeIf { it.isNotEmpty() }
                val minFriendship = parts.getOrNull(4)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                val timeOfDay = when (parts.getOrNull(5)?.uppercase()) {
                    "DAY" -> TimeOfDayRule.DAY
                    "NIGHT" -> TimeOfDayRule.NIGHT
                    else -> TimeOfDayRule.ANY
                }
                val requiresRain = parts.getOrNull(6) == "1"
                val requiredMoveType = parts.getOrNull(7)?.takeIf { it.isNotEmpty() }?.let {
                    runCatching { PokemonType.valueOf(it.uppercase()) }.getOrNull()
                }
                val requiredGender = when (parts.getOrNull(8)?.uppercase()) {
                    "MALE" -> CompanionGender.MALE
                    "FEMALE" -> CompanionGender.FEMALE
                    else -> null
                }
                val minStepsWalked = parts.getOrNull(9)?.takeIf { it.isNotEmpty() }?.toLongOrNull()
                parsed += EvolutionRule(
                    fromDex = fromDex,
                    toDex = toDex,
                    minLevel = minLevel,
                    requiredItem = requiredItem,
                    minFriendship = minFriendship,
                    timeOfDay = timeOfDay,
                    requiresRain = requiresRain,
                    requiredMoveType = requiredMoveType,
                    requiredGender = requiredGender,
                    minStepsWalked = minStepsWalked
                )
            }
        }
        return parsed
    }

    fun canEverEvolve(dexNumber: Int): Boolean = rules.any { it.fromDex == dexNumber }

    fun effectiveFriendship(pokemon: WalkerPokemon): Int {
        val stepBonus = (pokemon.stepsWalkedWith / 120L).toInt()
        return maxOf(pokemon.friendship, (70 + stepBonus).coerceAtMost(255))
    }

    fun evaluateEvolutions(
        pokemon: WalkerPokemon,
        bagItems: List<WalkerItem>,
        weather: WeatherState,
        currentHourOfDay: Int
    ): List<EvolutionCandidate> {
        val matchingRules = rules.filter { it.fromDex == pokemon.speciesId }
        if (matchingRules.isEmpty()) return emptyList()

        val isDay = currentHourOfDay in 6..18
        val isRaining = weather.enabled &&
            (weather.condition == WeatherCondition.RAIN || weather.condition == WeatherCondition.STORM)
        val effFriendship = effectiveFriendship(pokemon)

        return matchingRules.map { rule ->
            val targetMeta = NationalDexCatalog.lookup(rule.toDex)
            val missing = mutableListOf<String>()

            if (rule.minLevel != null && pokemon.level < rule.minLevel) {
                missing += "Requires Lv.${rule.minLevel} (currently Lv.${pokemon.level})"
            }
            if (rule.requiredItem != null) {
                val ownedCount = bagItems.firstOrNull {
                    it.name.equals(rule.requiredItem, ignoreCase = true)
                }?.quantity ?: 0
                if (ownedCount <= 0) {
                    missing += "Requires ${rule.requiredItem} in Bag"
                }
            }
            if (rule.minFriendship != null && effFriendship < rule.minFriendship) {
                val stepsNeeded = ((rule.minFriendship - 70) * 120L - pokemon.stepsWalkedWith).coerceAtLeast(120L)
                missing += "Needs Friendship ${rule.minFriendship}+ ($effFriendship/255 — walk ~$stepsNeeded more steps)"
            }
            when (rule.timeOfDay) {
                TimeOfDayRule.DAY -> if (!isDay) missing += "Requires Daytime (06:00–18:59)"
                TimeOfDayRule.NIGHT -> if (isDay) missing += "Requires Nighttime (19:00–05:59)"
                TimeOfDayRule.ANY -> Unit
            }
            if (rule.requiresRain && !isRaining) {
                missing += if (!weather.enabled) {
                    "Enable Real-World Weather Sync while raining"
                } else {
                    "Requires active Rain/Storm weather (${weather.condition.label} now)"
                }
            }
            if (rule.requiredMoveType != null) {
                val hasMove = pokemon.moves.any {
                    BattleDataCatalog.findMove(it)?.type == rule.requiredMoveType
                }
                if (!hasMove) {
                    missing += "Must know a ${rule.requiredMoveType.name}-type move"
                }
            }
            if (rule.requiredGender != null && pokemon.gender != rule.requiredGender) {
                missing += "Requires ${rule.requiredGender.label} gender"
            }
            if (rule.minStepsWalked != null && pokemon.stepsWalkedWith < rule.minStepsWalked) {
                missing += "Walk ${rule.minStepsWalked} steps with partner (${pokemon.stepsWalkedWith}/${rule.minStepsWalked})"
            }

            val reqParts = buildList {
                rule.minLevel?.let { add("Lv.$it+") }
                rule.requiredItem?.let { add(it) }
                rule.minFriendship?.let { add("Friendship $it+") }
                when (rule.timeOfDay) {
                    TimeOfDayRule.DAY -> add("Day")
                    TimeOfDayRule.NIGHT -> add("Night")
                    TimeOfDayRule.ANY -> Unit
                }
                if (rule.requiresRain) add("Rain Weather")
                rule.requiredMoveType?.let { add("${it.name} Move") }
                rule.requiredGender?.let { add(it.label) }
                rule.minStepsWalked?.let { add("${it} Steps") }
            }

            EvolutionCandidate(
                rule = rule,
                targetSpeciesName = targetMeta.name,
                summary = reqParts.joinToString(" • ").ifEmpty { "Ready" },
                isEligible = missing.isEmpty(),
                missingReason = missing.firstOrNull()
            )
        }
    }

    fun evolveCompanion(pokemon: WalkerPokemon, targetDex: Int): WalkerPokemon {
        val targetMeta = NationalDexCatalog.lookup(targetDex)
        val newAbility = BattleDataCatalog.abilityForSpecies(targetMeta.dexNumber, targetMeta.primaryType).name
        val keepNickname = pokemon.nickname.isNotBlank() &&
            !pokemon.nickname.equals(pokemon.speciesName, ignoreCase = true)
        val nextFormName = FormAndGenderCatalog.formNameFor(targetMeta.dexNumber, pokemon.formId)
            ?: if (FormAndGenderCatalog.formsForSpecies(targetMeta.dexNumber).isEmpty()) null else pokemon.formName

        // Unlock evolution's signature move if companion currently has fewer than 4 moves
        val updatedMoves = if (pokemon.moves.size < 4) {
            (pokemon.moves + BattleDataCatalog.defaultMovesFor(targetMeta.dexNumber, pokemon.level))
                .distinct()
                .take(4)
        } else {
            pokemon.moves
        }

        return pokemon.copy(
            speciesId = targetMeta.dexNumber,
            speciesName = targetMeta.name,
            nickname = if (keepNickname) pokemon.nickname else targetMeta.name,
            types = targetMeta.types,
            generation = targetMeta.generation,
            ability = newAbility,
            formName = nextFormName,
            moves = updatedMoves,
            friendship = effectiveFriendship(pokemon)
        )
    }
}
