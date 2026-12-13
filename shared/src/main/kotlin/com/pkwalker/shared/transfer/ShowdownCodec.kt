package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon

/**
 * Parses and formats Showdown-style companion set blocks (supported directly by PKForge's
 * Share/Export box tools), preserving Ability, Nature, EVs, IVs, Level, and Moves.
 */
object ShowdownCodec {

    fun parseSet(
        text: String,
        sourceLabel: String = "PKForge Showdown",
        defaultOt: String = "",
        defaultTid: Int = 0,
        defaultSid: Int = 0
    ): List<WalkerPokemon> {
        val blocks = text.trim().split(Regex("\\r?\\n\\s*\\r?\\n")).filter { it.isNotBlank() }
        return blocks.mapNotNull { block ->
            parseSingleBlock(block, sourceLabel, defaultOt, defaultTid, defaultSid)
        }
    }

    private fun parseSingleBlock(
        block: String,
        sourceLabel: String,
        defaultOt: String,
        defaultTid: Int,
        defaultSid: Int
    ): WalkerPokemon? {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val header = lines.first().substringBefore(" @ ").trim()
        val heldItem = lines.first().substringAfter(" @ ", "").takeIf { it.isNotBlank() }

        val parsedGender = when {
            header.endsWith("(M)") -> CompanionGender.MALE
            header.endsWith("(F)") -> CompanionGender.FEMALE
            else -> null
        }
        val withoutGender = header.replace(Regex("\\s*\\([MF]\\)$"), "").trim()
        val nickname: String?
        val rawSpeciesToken: String
        val parenMatch = Regex("^(.+?)\\s*\\(([^)]+)\\)$").find(withoutGender)
        if (parenMatch != null) {
            nickname = parenMatch.groupValues[1].trim()
            rawSpeciesToken = parenMatch.groupValues[2].trim()
        } else {
            nickname = null
            rawSpeciesToken = withoutGender
        }

        val directSpecies = NationalDexCatalog.findByName(rawSpeciesToken)
        var parsedFormId: Int? = null
        var parsedFormName: String? = null
        val species = if (directSpecies != null) {
            directSpecies
        } else if ('-' in rawSpeciesToken) {
            val baseName = rawSpeciesToken.substringBeforeLast('-').trim()
            val suffix = rawSpeciesToken.substringAfterLast('-').trim()
            val resolved = NationalDexCatalog.findByName(baseName) ?: return null
            val (fid, fname) = FormAndGenderCatalog.parseFormSuffix(resolved.dexNumber, suffix)
            parsedFormId = fid
            parsedFormName = fname
            resolved
        } else {
            return null
        }
        var level = 50
        var isShiny = false
        var ability: String? = null
        var nature: String? = null
        var evs = StatSpread()
        var ivs: StatSpread? = null
        val parsedMoves = mutableListOf<String>()

        for (line in lines.drop(1)) {
            when {
                line.startsWith("Level:", ignoreCase = true) -> {
                    level = line.substringAfter(":").trim().toIntOrNull()?.coerceIn(1, 100) ?: 50
                }
                line.startsWith("Shiny:", ignoreCase = true) -> {
                    isShiny = line.substringAfter(":").trim().equals("Yes", ignoreCase = true)
                }
                line.startsWith("Ability:", ignoreCase = true) -> {
                    ability = line.substringAfter(":").trim().takeIf { it.isNotBlank() }
                }
                line.endsWith("Nature", ignoreCase = true) && !line.contains(":") -> {
                    val natName = line.removeSuffix("Nature").removeSuffix("nature").trim()
                    nature = BattleDataCatalog.findNature(natName).name
                }
                line.startsWith("EVs:", ignoreCase = true) -> {
                    evs = parseSpreadLine(line.substringAfter(":"), defaultVal = 0)
                }
                line.startsWith("IVs:", ignoreCase = true) -> {
                    ivs = parseSpreadLine(line.substringAfter(":"), defaultVal = 31)
                }
                line.startsWith("- ") -> {
                    val moveName = line.removePrefix("- ").trim()
                    if (moveName.isNotBlank() && parsedMoves.size < 4) {
                        parsedMoves += (BattleDataCatalog.findMove(moveName)?.name ?: moveName)
                    }
                }
            }
        }

        val created = NationalDexCatalog.createPokemon(
            dexNumber = species.dexNumber,
            level = level,
            nickname = nickname,
            isShiny = isShiny,
            format = PokemonFormat.SHOWDOWN,
            source = sourceLabel,
            otName = defaultOt,
            otId = defaultTid,
            otSecretId = defaultSid,
            formId = parsedFormId,
            formName = parsedFormName,
            gender = parsedGender
        )
        return created.copy(
            heldItemName = heldItem,
            ability = ability ?: created.ability,
            nature = nature ?: created.nature,
            evs = evs,
            ivs = ivs ?: created.ivs,
            moves = parsedMoves.ifEmpty { created.moves }
        )
    }

    private fun parseSpreadLine(raw: String, defaultVal: Int): StatSpread {
        var hp = defaultVal
        var atk = defaultVal
        var def = defaultVal
        var spa = defaultVal
        var spd = defaultVal
        var spe = defaultVal
        raw.split('/').forEach { token ->
            val parts = token.trim().split(Regex("\\s+"))
            if (parts.size >= 2) {
                val v = parts[0].toIntOrNull() ?: return@forEach
                when (parts[1].uppercase()) {
                    "HP" -> hp = v
                    "ATK" -> atk = v
                    "DEF" -> def = v
                    "SPA" -> spa = v
                    "SPD" -> spd = v
                    "SPE" -> spe = v
                }
            }
        }
        return StatSpread(hp, atk, def, spa, spd, spe)
    }

    fun formatSet(pokemon: WalkerPokemon): String = buildString {
        val baseHead = if (pokemon.nickname != pokemon.speciesName) {
            "${pokemon.nickname} (${pokemon.speciesName})"
        } else {
            pokemon.speciesName
        }
        val genderSuffix = when (pokemon.gender) {
            CompanionGender.MALE -> " (M)"
            CompanionGender.FEMALE -> " (F)"
            else -> ""
        }
        append(baseHead).append(genderSuffix)
        if (!pokemon.heldItemName.isNullOrBlank()) {
            append(" @ ").append(pokemon.heldItemName)
        }
        appendLine()
        appendLine("Ability: ${pokemon.ability}")
        appendLine("Level: ${pokemon.level}")
        if (pokemon.isShiny) {
            appendLine("Shiny: Yes")
        }
        appendLine("Happiness: ${pokemon.friendship}")
        appendLine("${pokemon.nature} Nature")
        val evParts = listOfNotNull(
            pokemon.evs.hp.takeIf { it > 0 }?.let { "$it HP" },
            pokemon.evs.atk.takeIf { it > 0 }?.let { "$it Atk" },
            pokemon.evs.def.takeIf { it > 0 }?.let { "$it Def" },
            pokemon.evs.spAtk.takeIf { it > 0 }?.let { "$it SpA" },
            pokemon.evs.spDef.takeIf { it > 0 }?.let { "$it SpD" },
            pokemon.evs.speed.takeIf { it > 0 }?.let { "$it Spe" }
        )
        if (evParts.isNotEmpty()) {
            appendLine("EVs: ${evParts.joinToString(" / ")}")
        }
        appendLine("IVs: ${pokemon.ivs.hp} HP / ${pokemon.ivs.atk} Atk / ${pokemon.ivs.def} Def / ${pokemon.ivs.spAtk} SpA / ${pokemon.ivs.spDef} SpD / ${pokemon.ivs.speed} Spe")
        pokemon.moves.take(4).forEach { move ->
            appendLine("- $move")
        }
    }
}
