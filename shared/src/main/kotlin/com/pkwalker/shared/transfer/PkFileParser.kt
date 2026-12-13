package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID

/**
 * Reads, updates, and synthesizes unencrypted Gen 4-9 .pk* payloads (.pk4..pk9)
 * exported by PKForge and save editors.
 *
 * Preserves raw binary payloads in [WalkerPokemon.rawPayloadBase64] when imported,
 * and synthesizes complete 260-byte (.pk6/.pk7) or 344-byte (.pk9) binary structs
 * for companions met inside PKWalker so IVs, EVs, Natures, Abilities, OT Name,
 * TID/SID, Friendship, and Moves transfer out cleanly into external save tools.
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
                260 -> PokemonFormat.PK7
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

        val pid = if (format >= PokemonFormat.PK8 && bytes.size >= 0x20) {
            readUInt32LE(bytes, 0x1C)
        } else {
            readUInt32LE(bytes, 0x00)
        }
        val tidSid = readUInt32LE(bytes, 0x0C)
        val tid = (tidSid and 0xFFFFL).toInt()
        val sid = ((tidSid ushr 16) and 0xFFFFL).toInt()
        val psv = ((pid ushr 16) xor (pid and 0xFFFFL))
        val tsv = (tid xor sid).toLong()
        val shinyThreshold = if (format >= PokemonFormat.PK6) 16L else 8L
        val isShiny = (psv xor tsv) < shinyThreshold

        val experience = readUInt32LE(bytes, 0x10)
        val inferredLevel = inferLevelFromExp(experience, meta.growthRate)
        val friendshipOffset = if (bytes.size > 0xCA) 0xCA else (bytes.size - 1)
        val friendship = bytes[friendshipOffset].toInt() and 0xFF

        val isModernPk89 = bytes.size >= 328
        val isPk67 = bytes.size == 260

        val natureId = when {
            isModernPk89 && bytes.size > 0x20 -> bytes[0x20].toInt() and 0xFF
            isPk67 && bytes.size > 0x1C -> bytes[0x1C].toInt() and 0xFF
            else -> (pid % 25L).toInt()
        }
        val nature = BattleDataCatalog.natureById(natureId).name

        val abilityId = when {
            isModernPk89 -> readUInt16LE(bytes, 0x14)
            isPk67 -> bytes[0x14].toInt() and 0xFF
            else -> 0
        }
        val ability = if (abilityId > 0) {
            BattleDataCatalog.findAbilityNameById(abilityId)
                ?: BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        } else {
            BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        }

        val evs = when {
            isModernPk89 -> StatSpread(
                hp = bytes[0x26].toInt() and 0xFF,
                atk = bytes[0x27].toInt() and 0xFF,
                def = bytes[0x28].toInt() and 0xFF,
                speed = bytes[0x29].toInt() and 0xFF,
                spAtk = bytes[0x2A].toInt() and 0xFF,
                spDef = bytes[0x2B].toInt() and 0xFF
            )
            isPk67 -> StatSpread(
                hp = bytes[0x2C].toInt() and 0xFF,
                atk = bytes[0x2D].toInt() and 0xFF,
                def = bytes[0x2E].toInt() and 0xFF,
                speed = bytes[0x2F].toInt() and 0xFF,
                spAtk = bytes[0x30].toInt() and 0xFF,
                spDef = bytes[0x31].toInt() and 0xFF
            )
            else -> StatSpread()
        }

        val ivOffset = when {
            isModernPk89 -> 0x8C
            isPk67 -> 0x74
            else -> -1
        }
        val ivs = if (ivOffset > 0 && ivOffset + 3 < bytes.size) {
            val packed = readUInt32LE(bytes, ivOffset)
            StatSpread(
                hp = (packed and 0x1FL).toInt(),
                atk = ((packed ushr 5) and 0x1FL).toInt(),
                def = ((packed ushr 10) and 0x1FL).toInt(),
                speed = ((packed ushr 15) and 0x1FL).toInt(),
                spAtk = ((packed ushr 20) and 0x1FL).toInt(),
                spDef = ((packed ushr 25) and 0x1FL).toInt()
            )
        } else {
            StatSpread(15, 15, 15, 15, 15, 15)
        }

        val moveOffset = when {
            isModernPk89 -> 0x72
            isPk67 -> 0x5A
            else -> -1
        }
        val parsedMoves = if (moveOffset > 0 && moveOffset + 7 < bytes.size) {
            (0..3).mapNotNull { slot ->
                val moveId = readUInt16LE(bytes, moveOffset + slot * 2)
                if (moveId > 0) BattleDataCatalog.findMoveById(moveId)?.name else null
            }
        } else {
            emptyList()
        }
        val finalMoves = parsedMoves.ifEmpty { BattleDataCatalog.defaultMovesFor(meta.dexNumber, inferredLevel) }

        val parsedNickname = when {
            isModernPk89 -> readUtf16String(bytes, 0x58, 26)
            isPk67 -> readUtf16String(bytes, 0x40, 26)
            else -> ""
        }
        val parsedOtName = when {
            isModernPk89 -> readUtf16String(bytes, 0xF8, 26)
            isPk67 -> readUtf16String(bytes, 0xB0, 26)
            else -> ""
        }

        val cleanNickname = parsedNickname.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.').takeIf {
                it.isNotBlank() && !it.startsWith("0") && it.length <= 12 && !it.contains("_")
            }
            ?: meta.name

        val (parsedGender, parsedFormId) = when {
            isModernPk89 -> {
                val flags = bytes[0x22].toInt() and 0xFF
                val g = decodeGenderCode((flags ushr 2) and 0x03)
                val f = readUInt16LE(bytes, 0x24)
                g to f
            }
            isPk67 -> {
                val flags = bytes[0x1D].toInt() and 0xFF
                val g = decodeGenderCode((flags ushr 1) and 0x03)
                val f = (flags ushr 3) and 0x1F
                g to f
            }
            bytes.size >= 0x41 -> {
                val flags = bytes[0x40].toInt() and 0xFF
                val g = when {
                    (flags and 0x04) != 0 -> CompanionGender.GENDERLESS
                    (flags and 0x02) != 0 -> CompanionGender.FEMALE
                    else -> CompanionGender.MALE
                }
                val f = (flags ushr 3) and 0x1F
                g to f
            }
            else -> CompanionGender.UNKNOWN to 0
        }
        val finalGender = if (parsedGender == CompanionGender.UNKNOWN) {
            FormAndGenderCatalog.genderForSpecies(meta.dexNumber)
        } else {
            parsedGender
        }
        val finalFormName = FormAndGenderCatalog.formNameFor(meta.dexNumber, parsedFormId)

        val encoded = Base64.getEncoder().encodeToString(bytes)
        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            formId = parsedFormId,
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
            rawPayloadBase64 = encoded,
            otName = parsedOtName,
            otId = tid,
            otSecretId = sid,
            pid = pid,
            nature = nature,
            ability = ability,
            ivs = ivs,
            evs = evs,
            moves = finalMoves,
            gender = finalGender,
            formName = finalFormName
        )
    }

    /**
     * Rebuilds a valid `.pk*` binary payload with updated experience, friendship, IVs, EVs,
     * nature, moves, nickname, and OT metadata, recomputing the standard 16-bit checksum at 0x06.
     * Synthesizes a complete 344-byte `.pk9` (or 260-byte `.pk7` for PKSM/Bank export) if raw bytes are absent.
     */
    fun export(pokemon: WalkerPokemon, forcePk7: Boolean = false): ByteArray {
        val rawDecoded = pokemon.rawPayloadBase64?.let { Base64.getDecoder().decode(it).copyOf() }
        val bytes = when {
            forcePk7 && (rawDecoded == null || rawDecoded.size != 260) -> ByteArray(260)
            rawDecoded != null && rawDecoded.size >= 0x30 -> rawDecoded
            else -> ByteArray(344)
        }

        val isModernPk89 = bytes.size >= 328
        val isPk67 = bytes.size == 260

        writeUInt16LE(bytes, 0x08, pokemon.speciesId.coerceIn(1, NationalDexCatalog.MAX_DEX))
        if (rawDecoded == null || pokemon.otId != 0 || pokemon.otSecretId != 0) {
            val tidSid = (pokemon.otId.toLong() and 0xFFFFL) or ((pokemon.otSecretId.toLong() and 0xFFFFL) shl 16)
            writeUInt32LE(bytes, 0x0C, tidSid)
        }
        writeUInt32LE(bytes, 0x10, pokemon.experience.coerceAtLeast(0L))

        val effectivePid = if (pokemon.pid != 0L) pokemon.pid else NationalDexCatalog.generatePid(
            isShiny = pokemon.isShiny,
            tid = pokemon.otId,
            sid = pokemon.otSecretId
        )

        if (isModernPk89) {
            if (readUInt32LE(bytes, 0x00) == 0L) writeUInt32LE(bytes, 0x00, effectivePid)
            writeUInt32LE(bytes, 0x1C, effectivePid)

            val abilityId = BattleDataCatalog.findAbilityByName(pokemon.ability)?.id
                ?: BattleDataCatalog.abilityForSpecies(pokemon.speciesId, pokemon.types.first()).id
            writeUInt16LE(bytes, 0x14, abilityId)

            val natureId = BattleDataCatalog.findNature(pokemon.nature).id
            bytes[0x20] = (natureId and 0xFF).toByte()
            bytes[0x21] = (natureId and 0xFF).toByte()
            val gCode = encodeGenderCode(pokemon.gender)
            bytes[0x22] = ((bytes[0x22].toInt() and 0xF3) or ((gCode and 0x03) shl 2)).toByte()
            writeUInt16LE(bytes, 0x24, pokemon.formId.coerceAtLeast(0))

            writeEvs(bytes, 0x26, pokemon.evs)
            writeUtf16String(bytes, 0x58, 26, pokemon.nickname)
            writeMovesAndPp(bytes, 0x72, 0x7A, pokemon.moves)
            writePackedIvs(bytes, 0x8C, pokemon.ivs)
            if (bytes.size > 0xCA) bytes[0xCA] = (pokemon.friendship.coerceIn(0, 255) and 0xFF).toByte()
            writeUtf16String(bytes, 0xF8, 26, pokemon.otName.ifBlank { "PKWalker" })
            if (bytes.size > 0x112) bytes[0x112] = (pokemon.friendship.coerceIn(0, 255) and 0xFF).toByte()
            if (bytes.size > 0x13D && (bytes[0x13D].toInt() and 0xFF) == 0) {
                bytes[0x13D] = pokemon.level.coerceIn(1, 100).toByte()
            }
        } else if (isPk67) {
            writeUInt32LE(bytes, 0x00, effectivePid)
            val abilityId = BattleDataCatalog.findAbilityByName(pokemon.ability)?.id
                ?: BattleDataCatalog.abilityForSpecies(pokemon.speciesId, pokemon.types.first()).id
            bytes[0x14] = (abilityId and 0xFF).toByte()
            bytes[0x1C] = (BattleDataCatalog.findNature(pokemon.nature).id and 0xFF).toByte()
            val gCode = encodeGenderCode(pokemon.gender)
            val fBits = (pokemon.formId.coerceIn(0, 31) shl 3)
            val prevFateful = bytes[0x1D].toInt() and 0x01
            bytes[0x1D] = (prevFateful or ((gCode and 0x03) shl 1) or fBits).toByte()
            writeEvs(bytes, 0x2C, pokemon.evs)
            writeUtf16String(bytes, 0x40, 26, pokemon.nickname)
            writeMovesAndPp(bytes, 0x5A, 0x62, pokemon.moves)
            writePackedIvs(bytes, 0x74, pokemon.ivs)
            writeUtf16String(bytes, 0xB0, 26, pokemon.otName.ifBlank { "PKWalker" })
            bytes[0xCA] = (pokemon.friendship.coerceIn(0, 255) and 0xFF).toByte()
        } else {
            // PK4/PK5 legacy patch path
            if (bytes.size > 0xCA) {
                bytes[0xCA] = (pokemon.friendship.coerceIn(0, 255) and 0xFF).toByte()
            }
        }

        recomputeChecksum(bytes)
        return bytes
    }

    private fun writeEvs(bytes: ByteArray, offset: Int, evs: StatSpread) {
        if (offset + 5 >= bytes.size) return
        bytes[offset] = evs.hp.coerceIn(0, 252).toByte()
        bytes[offset + 1] = evs.atk.coerceIn(0, 252).toByte()
        bytes[offset + 2] = evs.def.coerceIn(0, 252).toByte()
        bytes[offset + 3] = evs.speed.coerceIn(0, 252).toByte()
        bytes[offset + 4] = evs.spAtk.coerceIn(0, 252).toByte()
        bytes[offset + 5] = evs.spDef.coerceIn(0, 252).toByte()
    }

    private fun writePackedIvs(bytes: ByteArray, offset: Int, ivs: StatSpread) {
        if (offset + 3 >= bytes.size) return
        val existingFlags = readUInt32LE(bytes, offset) and 0xC0000000L
        val packed = (ivs.hp.coerceIn(0, 31).toLong()) or
            (ivs.atk.coerceIn(0, 31).toLong() shl 5) or
            (ivs.def.coerceIn(0, 31).toLong() shl 10) or
            (ivs.speed.coerceIn(0, 31).toLong() shl 15) or
            (ivs.spAtk.coerceIn(0, 31).toLong() shl 20) or
            (ivs.spDef.coerceIn(0, 31).toLong() shl 25) or
            existingFlags
        writeUInt32LE(bytes, offset, packed)
    }

    private fun writeMovesAndPp(bytes: ByteArray, moveOffset: Int, ppOffset: Int, moves: List<String>) {
        if (moveOffset + 7 >= bytes.size) return
        for (slot in 0..3) {
            val moveDef = moves.getOrNull(slot)?.let { BattleDataCatalog.findMove(it) }
            val moveId = moveDef?.id ?: 0
            writeUInt16LE(bytes, moveOffset + slot * 2, moveId)
            if (ppOffset + slot < bytes.size) {
                bytes[ppOffset + slot] = (moveDef?.maxPp ?: 0).coerceIn(0, 64).toByte()
            }
        }
    }

    private fun readUtf16String(bytes: ByteArray, offset: Int, maxBytes: Int): String {
        if (offset + maxBytes > bytes.size) return ""
        val buf = ByteBuffer.wrap(bytes, offset, maxBytes).order(ByteOrder.LITTLE_ENDIAN)
        val sb = StringBuilder()
        repeat(maxBytes / 2) {
            val ch = buf.short.toInt() and 0xFFFF
            if (ch == 0 || ch == 0xFFFF) return sb.toString()
            sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun writeUtf16String(bytes: ByteArray, offset: Int, maxBytes: Int, text: String) {
        if (offset + maxBytes > bytes.size) return
        for (i in 0 until maxBytes) bytes[offset + i] = 0
        val encoded = text.take((maxBytes / 2) - 1).toByteArray(StandardCharsets.UTF_16LE)
        val len = encoded.size.coerceAtMost(maxBytes - 2)
        encoded.copyInto(bytes, offset, 0, len)
    }

    fun recomputeChecksum(bytes: ByteArray) {
        if (bytes.size < 0x10) return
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

    private fun decodeGenderCode(code: Int): CompanionGender = when (code and 0x03) {
        0 -> CompanionGender.MALE
        1 -> CompanionGender.FEMALE
        2 -> CompanionGender.GENDERLESS
        else -> CompanionGender.UNKNOWN
    }

    private fun encodeGenderCode(gender: CompanionGender): Int = when (gender) {
        CompanionGender.MALE -> 0
        CompanionGender.FEMALE -> 1
        CompanionGender.GENDERLESS -> 2
        CompanionGender.UNKNOWN -> 0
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
