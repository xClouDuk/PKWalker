package com.pkwalker.mobile.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.pkwalker.shared.catalog.SpriteEntryKey
import com.pkwalker.shared.catalog.SpriteFilenameParser
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.transfer.GameSaveBridge
import com.pkwalker.shared.transfer.PkFileParser
import com.pkwalker.shared.transfer.PksmBankParser
import com.pkwalker.shared.transfer.SaveFileInspector
import com.pkwalker.shared.transfer.SaveKind
import com.pkwalker.shared.transfer.ShowdownCodec
import com.pkwalker.shared.transfer.TransferPullResult
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * Interop manager for official PKForge (github.com/sofianeelhor/PKForge):
 * - Imports/Exports `.pk4`..`.pk9` individual companion files
 * - Imports/Exports PKSM `.bnk` bank files
 * - Imports/Exports Showdown text sets
 * - Imports custom user sprite packs (PNG files or ZIP archive of `<dex>.png`)
 */
class PkForgeInteropManager(private val context: Context) {

    fun importFromUri(uri: Uri): Result<TransferPullResult> = runCatching {
        val fileName = resolveDisplayName(uri) ?: "pkforge_import.bin"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Could not open selected file.")

        when (val kind = SaveFileInspector.classify(fileName, bytes)) {
            SaveKind.PKSM_BANK -> {
                val parsed = PksmBankParser.parse(bytes, sourceLabel = "PKForge Bank ($fileName)")
                TransferPullResult(
                    sourceLabel = fileName,
                    pokemon = parsed.pokemon,
                    notes = "Imported ${parsed.pokemon.size} companions from PKSM bank ($fileName)."
                )
            }
            SaveKind.SINGLE_PK -> {
                val mon = PkFileParser.parse(bytes, fileName, sourceLabel = "PKForge ($fileName)")
                TransferPullResult(
                    sourceLabel = fileName,
                    pokemon = listOf(mon),
                    notes = "Imported ${mon.speciesName} (${mon.originFormat.name})."
                )
            }
            else -> {
                // Also allow plain-text Showdown files (.txt)
                val asText = bytes.decodeToString()
                val showdownMons = ShowdownCodec.parseSet(asText, sourceLabel = "PKForge Showdown ($fileName)")
                if (showdownMons.isNotEmpty()) {
                    TransferPullResult(
                        sourceLabel = fileName,
                        pokemon = showdownMons,
                        notes = "Imported ${showdownMons.size} companions from Showdown text."
                    )
                } else {
                    val note = when (kind) {
                        SaveKind.GEN1_2_GB,
                        SaveKind.GEN3_GBA,
                        SaveKind.GEN4_NDS,
                        SaveKind.GEN5_NDS,
                        SaveKind.GEN6_7_3DS ->
                            "Detected ${kind.label}. Open it via Link Save File in the Visual Save-Sync Bridge above."
                        else ->
                            "Detected ${kind.label}. Export individual .pk* or .bnk from PKForge to send to watch."
                    }
                    TransferPullResult(
                        sourceLabel = fileName,
                        pokemon = emptyList(),
                        notes = note
                    )
                }
            }
        }
    }

    fun exportPokemonToUri(uri: Uri, pokemon: WalkerPokemon): Result<String> = runCatching {
        val raw = PkFileParser.export(pokemon)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(raw)
        } ?: error("Could not write to destination file.")
        "Exported .pk9 binary for ${pokemon.nickname}."
    }

    fun exportBankToUri(uri: Uri, pokemon: List<WalkerPokemon>): Result<String> = runCatching {
        val bank = PksmBankParser.createBank(pokemon, boxes = ((pokemon.size - 1) / 30 + 1).coerceAtLeast(1))
        context.contentResolver.openOutputStream(uri)?.use { it.write(bank) }
            ?: error("Could not write .bnk file.")
        "Exported ${pokemon.size} companions to PKSM .bnk."
    }

    /**
     * Imports either a single `<dexId>.png` / `<dexId>_shiny.png` or a `.zip` sprite pack.
     * Returns map of `(dexId, isShiny) -> pngBytes` so normal and shiny variants never collide.
     */
    fun importSpritePackFromUri(uri: Uri): Result<Map<SpriteEntryKey, ByteArray>> = runCatching {
        val name = resolveDisplayName(uri).orEmpty()
        val result = linkedMapOf<SpriteEntryKey, ByteArray>()

        context.contentResolver.openInputStream(uri)?.use { input ->
            if (name.endsWith(".zip", ignoreCase = true)) {
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".png", ignoreCase = true)) {
                            val key = SpriteFilenameParser.parse(entry.name)
                            if (key != null) {
                                val buf = ByteArrayOutputStream()
                                zis.copyTo(buf)
                                val bytes = buf.toByteArray()
                                if (bytes.isNotEmpty()) {
                                    result[key] = bytes
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } else {
                val key = SpriteFilenameParser.parse(name)
                    ?: error("Name single PNGs with their National Dex number, e.g. 0025.png or 0025_shiny.png")
                result[key] = input.readBytes()
            }
        } ?: error("Could not read sprite file.")

        require(result.isNotEmpty()) {
            "No valid National Dex PNG sprites (#0001..#1025) found in selected file."
        }
        result
    }

    fun isSupportedGameSave(uri: Uri): Boolean = runCatching {
        val fileName = resolveDisplayName(uri) ?: "save.sav"
        val lower = fileName.lowercase()
        if (lower.endsWith(".bnk") || lower.matches(Regex(".*\\.p[kba][4-9]$"))) {
            return@runCatching false
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@runCatching false
        if (PksmBankParser.isPksmBank(bytes)) return@runCatching false
        GameSaveBridge.parseSave(bytes, fileName).isSuccess
    }.getOrDefault(false)

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
