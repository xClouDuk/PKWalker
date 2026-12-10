package com.pkwalker.shared.catalog

data class SpriteEntryKey(
    val dexId: Int,
    val isShiny: Boolean
)

/**
 * Parses custom sprite filenames or ZIP entry paths (such as `0025.png`, `0025_shiny.png`,
 * `Shiny/1025.png`, or `Normal/0001.png`) into a normalized `(dexId, isShiny)` key.
 */
object SpriteFilenameParser {

    fun parse(path: String): SpriteEntryKey? {
        val normalized = path.replace('\\', '/').trim()
        val fileName = normalized.substringAfterLast('/')
        if (fileName.isBlank()) return null

        val base = fileName.substringBeforeLast('.')
        val parentDirs = normalized.substringBeforeLast('/', "")
        val isShiny = base.contains("shiny", ignoreCase = true) ||
            parentDirs.contains("shiny", ignoreCase = true)

        val dexId = Regex("(\\d{1,4})").find(base)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in NationalDexCatalog.MIN_DEX..NationalDexCatalog.MAX_DEX }
            ?: return null

        return SpriteEntryKey(dexId = dexId, isShiny = isShiny)
    }

    fun canonicalFileName(dexId: Int, isShiny: Boolean): String = buildString {
        append(dexId.toString().padStart(4, '0'))
        if (isShiny) append("_shiny")
        append(".png")
    }
}
