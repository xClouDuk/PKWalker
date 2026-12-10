package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.WalkerPokemon
import java.util.Base64
import java.util.UUID

/**
 * Reads and updates unencrypted Gen 4-9 .pk* payloads (.pk4, .pk5, .pk6, .pk7, .pk8, .pk9)
 * as exported by PKForge and PKHeX.
 *
 * Preserves full raw binary bytes in [WalkerPokemon.rawPayloadBase64] so IVs, EVs, moves,
 * ribbons, OT metadata, and legality bytes survive round-trips intact.
 */
object PkFileParser {

    fun detectFormat(fileName: String, byteSize: Int): PokemonFormat {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pk4" -> PokemonFormat.PK4
            "pk5" -> PokemonFormat.PK5
            "pk6" -> PokemonFormat.PK6
            "pk7" -> PokemonFormat.PK7
            "pk8", "pb8", "pa8" -> PokemonFormat.PK8
            "pk9" -> PokemonFormat.PK9
            else -> when (byteSize) {
                136, 236 -> PokemonFormat.PK4
                220 -> PokemonFormat.PK5
                260 -> PokemonFormat.PK6
                328, 376 -> PokemonFormat.PK8
                344 -> PokemonFormat.PK9
                else -> PokemonFormat.PK4
            }
        }
    }

    fun parse(
        bytes: ByteArray,
        fileName: String = "imported.pk4",
        sourceLabel: String = "PKForge File"
    ): WalkerPokemon {
        require(bytes.size >= 0x30) { "File too small to be a valid .pk* payload (${bytes.size} bytes)." }

        val format = detectFormat(fileName, bytes.size)
        val speciesId = readUInt16LE(bytes, 0x08).coerceIn(1, NationalDexCatalog.MAX_DEX)
        val meta = NationalDexCatalog.lookup(speciesId)

        val pid = readUInt32LE(bytes, 0x00)
        val tidSid = readUInt32LE(bytes, 0x0C)
        val tid = tidSid and 0xFFFFL
        val sid = (tidSid ushr 16) and 0xFFFFL
        val psv = ((pid ushr 16) xor (pid and 0xFFFFL))
        val tsv = tid xor sid
        val shinyThreshold = if (format >= PokemonFormat.PK6) 16L else 8L
        val isShiny = (psv xor tsv) < shinyThreshold

        val experience = readUInt32LE(bytes, 0x10)
        val inferredLevel = inferLevelFromExp(experience, meta.growthRate)
        val friendshipOffset = if (bytes.size > 0xCA) 0xCA else (bytes.size - 1)
        val friendship = bytes[friendshipOffset].toInt() and 0xFF

        val encoded = Base64.getEncoder().encodeToString(bytes)
        val cleanNickname = fileName.substringBeforeLast('.').takeIf {
            it.isNotBlank() && !it.startsWith("0") && it.length <= 12 && !it.contains("_")
        } ?: meta.name

        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            nickname = cleanNickname,
            speciesName = meta.name,
            level = inferredLevel,
            experience = experience,
            friendship = friendship.coerceIn(0, 255),
            isShiny = isShiny,
            types = meta.types,
            generation = meta.generation,
            originFormat = format,
            originSource = sourceLabel,
            rawPayloadBase64 = encoded
        )
    }

    /**
     * Rebuilds a .pk* binary buffer with updated experience & friendship (if raw bytes exist),
     * recomputing the standard 16-bit word checksum at offset 0x06.
     */
    fun export(pokemon: WalkerPokemon): ByteArray? {
        val raw = pokemon.rawPayloadBase64 ?: return null
        val bytes = Base64.getDecoder().decode(raw).copyOf()
        if (bytes.size < 0x30) return bytes

        writeUInt32LE(bytes, 0x10, pokemon.experience)
        if (bytes.size > 0xCA) {
            bytes[0xCA] = (pokemon.friendship.coerceIn(0, 255) and 0xFF).toByte()
        }
        recomputeChecksum(bytes)
        return bytes
    }

    fun recomputeChecksum(bytes: ByteArray) {
        if (bytes.size < 0x10) return
        // Standard unencrypted block checksum: sum of uint16 words from 0x08 until block end.
        // For Gen 4-5 (136/236/220 bytes), stored block checksum covers 0x08..0x87.
        // For Gen 6-9, stored block checksum covers 0x08..0xE7 / 0x147.
        val endOffset = when (bytes.size) {
            136, 236, 220 -> 0x88.coerceAtMost(bytes.size)
            260 -> 0xE8.coerceAtMost(bytes.size)
            else -> (bytes.size - (bytes.size % 2))
        }
        var sum = 0
        var offset = 0x08
        while (offset + 1 < endOffset) {
            sum = (sum + readUInt16LE(bytes, offset)) and 0xFFFF
            offset += 2
        }
        writeUInt16LE(bytes, 0x06, sum)
    }

    private fun inferLevelFromExp(exp: Long, growthRate: com.pkwalker.shared.model.GrowthRate): Int {
        var lvl = 1
        while (lvl < 100 && exp >= NationalDexCatalog.expForLevel(lvl + 1, growthRate)) {
            lvl++
        }
        return lvl
    }

    internal fun readUInt16LE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    internal fun writeUInt16LE(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    internal fun readUInt32LE(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)

    internal fun writeUInt32LE(bytes: ByteArray, offset: Int, value: Long) {
        bytes[offset] = (value and 0xFFL).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFFL).toByte()
        bytes[offset + 2] = ((value ushr 16) and 0xFFL).toByte()
        bytes[offset + 3] = ((value ushr 24) and 0xFFL).toByte()
    }
}
