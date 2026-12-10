package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.WalkerPokemon

/**
 * Parses and formats Pokemon Showdown paste blocks (supported directly by PKForge's
 * Share/Export box tools).
 */
object ShowdownCodec {

    fun parseSet(text: String, sourceLabel: String = "PKForge Showdown"): List<WalkerPokemon> {
        val blocks = text.trim().split(Regex("\\r?\\n\\s*\\r?\\n")).filter { it.isNotBlank() }
        return blocks.mapNotNull { block -> parseSingleBlock(block, sourceLabel) }
    }

    private fun parseSingleBlock(block: String, sourceLabel: String): WalkerPokemon? {
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val header = lines.first().substringBefore(" @ ").trim()
        val heldItem = lines.first().substringAfter(" @ ", "").takeIf { it.isNotBlank() }

        // Handle optional "(M)" or "(F)" gender tag and "Nickname (Species)" format
        val withoutGender = header.replace(Regex("\\s*\\([MF]\\)$"), "").trim()
        val nickname: String?
        val speciesName: String
        val parenMatch = Regex("^(.+?)\\s*\\(([^)]+)\\)$").find(withoutGender)
        if (parenMatch != null) {
            nickname = parenMatch.groupValues[1].trim()
            speciesName = parenMatch.groupValues[2].trim()
        } else {
            nickname = null
            speciesName = withoutGender
        }

        val species = NationalDexCatalog.findByName(speciesName) ?: return null
        var level = 50
        var isShiny = false

        for (line in lines.drop(1)) {
            when {
                line.startsWith("Level:", ignoreCase = true) -> {
                    level = line.substringAfter(":").trim().toIntOrNull()?.coerceIn(1, 100) ?: 50
                }
                line.startsWith("Shiny:", ignoreCase = true) -> {
                    isShiny = line.substringAfter(":").trim().equals("Yes", ignoreCase = true)
                }
            }
        }

        return NationalDexCatalog.createPokemon(
            dexNumber = species.dexNumber,
            level = level,
            nickname = nickname,
            isShiny = isShiny,
            format = PokemonFormat.SHOWDOWN,
            source = sourceLabel
        ).copy(heldItemName = heldItem)
    }

    fun formatSet(pokemon: WalkerPokemon): String = buildString {
        val head = if (pokemon.nickname != pokemon.speciesName) {
            "${pokemon.nickname} (${pokemon.speciesName})"
        } else {
            pokemon.speciesName
        }
        append(head)
        if (!pokemon.heldItemName.isNullOrBlank()) {
            append(" @ ").append(pokemon.heldItemName)
        }
        appendLine()
        appendLine("Level: ${pokemon.level}")
        if (pokemon.isShiny) {
            appendLine("Shiny: Yes")
        }
        appendLine("Happiness: ${pokemon.friendship}")
    }
}
