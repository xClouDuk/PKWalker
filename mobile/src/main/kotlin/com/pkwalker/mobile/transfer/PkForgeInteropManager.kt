package com.pkwalker.mobile.transfer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.pkwalker.shared.model.WalkerPokemon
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
 * - Imports/Exports `.pk4`..`.pk9` individual Pokemon files
 * - Imports/Exports PKSM `.bnk` bank files
 * - Imports/Exports Pokemon Showdown text sets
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
                    notes = "Imported ${parsed.pokemon.size} Pokemon from PKSM bank ($fileName)."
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
                        notes = "Imported ${showdownMons.size} Pokemon from Showdown text."
                    )
                } else {
                    TransferPullResult(
                        sourceLabel = fileName,
                        pokemon = emptyList(),
                        notes = "Detected ${kind.label}. Export individual .pk* or .bnk from PKForge to send to watch."
                    )
                }
            }
        }
    }

    fun exportPokemonToUri(uri: Uri, pokemon: WalkerPokemon): Result<String> = runCatching {
        val raw = PkFileParser.export(pokemon)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            if (raw != null) {
                out.write(raw)
            } else {
                out.write(ShowdownCodec.formatSet(pokemon).encodeToByteArray())
            }
        } ?: error("Could not write to destination file.")
        if (raw != null) "Exported .pk* binary for ${pokemon.nickname}." else "Exported Showdown set for ${pokemon.nickname}."
    }

    fun exportBankToUri(uri: Uri, pokemon: List<WalkerPokemon>): Result<String> = runCatching {
        val bank = PksmBankParser.createBank(pokemon, boxes = ((pokemon.size - 1) / 30 + 1).coerceAtLeast(1))
        context.contentResolver.openOutputStream(uri)?.use { it.write(bank) }
            ?: error("Could not write .bnk file.")
        "Exported ${pokemon.size} Pokemon to PKSM .bnk."
    }

    /**
     * Imports either a single `<dexId>.png` or a `.zip` sprite pack containing `<dexId>.png` files.
     * Returns map of `dexId -> pngBytes`.
     */
    fun importSpritePackFromUri(uri: Uri): Result<Map<Int, ByteArray>> = runCatching {
        val name = resolveDisplayName(uri)?.lowercase().orEmpty()
        val result = linkedMapOf<Int, ByteArray>()

        context.contentResolver.openInputStream(uri)?.use { input ->
            if (name.endsWith(".zip")) {
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".png", true)) {
                            val dexId = extractDexIdFromFilename(entry.name)
                            if (dexId != null) {
                                val buf = ByteArrayOutputStream()
                                zis.copyTo(buf)
                                result[dexId] = buf.toByteArray()
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } else {
                val dexId = extractDexIdFromFilename(name)
                    ?: error("Name single PNGs with their National Dex number, e.g. 0025.png")
                result[dexId] = input.readBytes()
            }
        } ?: error("Could not read sprite file.")

        result
    }

    private fun extractDexIdFromFilename(path: String): Int? {
        val base = path.substringAfterLast('/').substringBeforeLast('.')
        val digits = Regex("(\\d{1,4})").find(base)?.groupValues?.get(1)?.toIntOrNull()
        return digits?.takeIf { it in 1..1025 }
    }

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
