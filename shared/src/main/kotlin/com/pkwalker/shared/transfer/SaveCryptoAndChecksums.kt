package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.FormAndGenderCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.RouteBattleEngine
import com.pkwalker.shared.model.CompanionGender
import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.StatSpread
import com.pkwalker.shared.model.WalkerPokemon
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.UUID

/**
 * Verified cryptographic routines, checksum algorithms, Gen 3 species index mapping,
 * and slot serializers/deserializers for Gen 3–7 mainline save files (matching PKHeX specs).
 */
object SaveCryptoAndChecksums {

    private val CRC16_REFLECTED_TABLE = intArrayOf(
        0x0000, 0xC0C1, 0xC181, 0x0140, 0xC301, 0x03C0, 0x0280, 0xC241,
        0xC601, 0x06C0, 0x0780, 0xC741, 0x0500, 0xC5C1, 0xC481, 0x0440,
        0xCC01, 0x0CC0, 0x0D80, 0xCD41, 0x0F00, 0xCFC1, 0xCE81, 0x0E40,
        0x0A00, 0xCAC1, 0xCB81, 0x0B40, 0xC901, 0x09C0, 0x0880, 0xC841,
        0xD801, 0x18C0, 0x1980, 0xD941, 0x1B00, 0xDBC1, 0xDA81, 0x1A40,
        0x1E00, 0xDEC1, 0xDF81, 0x1F40, 0xDD01, 0x1DC0, 0x1C80, 0xDC41,
        0x1400, 0xD4C1, 0xD581, 0x1540, 0xD701, 0x17C0, 0x1680, 0xD641,
        0xD201, 0x12C0, 0x1380, 0xD341, 0x1100, 0xD1C1, 0xD081, 0x1040,
        0xF001, 0x30C0, 0x3180, 0xF141, 0x3300, 0xF3C1, 0xF281, 0x3240,
        0x3600, 0xF6C1, 0xF781, 0x3740, 0xF501, 0x35C0, 0x3480, 0xF441,
        0x3C00, 0xFCC1, 0xFD81, 0x3D40, 0xFF01, 0x3FC0, 0x3E80, 0xFE41,
        0xFA01, 0x3AC0, 0x3B80, 0xFB41, 0x3900, 0xF9C1, 0xF881, 0x3840,
        0x2800, 0xE8C1, 0xE981, 0x2940, 0xEB01, 0x2BC0, 0x2A80, 0xEA41,
        0xEE01, 0x2EC0, 0x2F80, 0xEF41, 0x2D00, 0xEDC1, 0xEC81, 0x2C40,
        0xE401, 0x24C0, 0x2580, 0xE541, 0x2700, 0xE7C1, 0xE681, 0x2640,
        0x2200, 0xE2C1, 0xE381, 0x2340, 0xE101, 0x21C0, 0x2080, 0xE041,
        0xA001, 0x60C0, 0x6180, 0xA141, 0x6300, 0xA3C1, 0xA281, 0x6240,
        0x6600, 0xA6C1, 0xA781, 0x6740, 0xA501, 0x65C0, 0x6480, 0xA441,
        0x6C00, 0xACC1, 0xAD81, 0x6D40, 0xAF01, 0x6FC0, 0x6E80, 0xAE41,
        0xAA01, 0x6AC0, 0x6B80, 0xAB41, 0x6900, 0xA9C1, 0xA881, 0x6840,
        0x7800, 0xB8C1, 0xB981, 0x7940, 0xBB01, 0x7BC0, 0x7A80, 0xBA41,
        0xBE01, 0x7EC0, 0x7F80, 0xBF41, 0x7D00, 0xBDC1, 0xBC81, 0x7C40,
        0xB401, 0x74C0, 0x7580, 0xB541, 0x7700, 0xB7C1, 0xB681, 0x7640,
        0x7200, 0xB2C1, 0xB381, 0x7340, 0xB101, 0x71C0, 0x7080, 0xB041,
        0x5000, 0x90C1, 0x9181, 0x5140, 0x9301, 0x53C0, 0x5280, 0x9241,
        0x9601, 0x56C0, 0x5780, 0x9741, 0x5500, 0x95C1, 0x9481, 0x5440,
        0x9C01, 0x5CC0, 0x5D80, 0x9D41, 0x5F00, 0x9FC1, 0x9E81, 0x5E40,
        0x5A00, 0x9AC1, 0x9B81, 0x5B40, 0x9901, 0x59C0, 0x5880, 0x9841,
        0x8801, 0x48C0, 0x4980, 0x8941, 0x4B00, 0x8BC1, 0x8A81, 0x4A40,
        0x4E00, 0x8EC1, 0x8F81, 0x4F40, 0x8D01, 0x4DC0, 0x4C80, 0x8C41,
        0x4400, 0x84C1, 0x8581, 0x4540, 0x8701, 0x47C0, 0x4680, 0x8641,
        0x8201, 0x42C0, 0x4380, 0x8341, 0x4100, 0x81C1, 0x8081, 0x4040
    )

    private val BLOCK_POSITION = intArrayOf(
        0, 1, 2, 3, 0, 1, 3, 2, 0, 2, 1, 3, 0, 3, 1, 2,
        0, 2, 3, 1, 0, 3, 2, 1, 1, 0, 2, 3, 1, 0, 3, 2,
        2, 0, 1, 3, 3, 0, 1, 2, 2, 0, 3, 1, 3, 0, 2, 1,
        1, 2, 0, 3, 1, 3, 0, 2, 2, 1, 0, 3, 3, 1, 0, 2,
        2, 3, 0, 1, 3, 2, 0, 1, 1, 2, 3, 0, 1, 3, 2, 0,
        2, 1, 3, 0, 3, 1, 2, 0, 2, 3, 1, 0, 3, 2, 1, 0,
        // duplicates 0..7 for (& 31)
        0, 1, 2, 3, 0, 1, 3, 2, 0, 2, 1, 3, 0, 3, 1, 2,
        0, 2, 3, 1, 0, 3, 2, 1, 1, 0, 2, 3, 1, 0, 3, 2
    )

    private val BLOCK_POSITION_INVERT = intArrayOf(
        0, 1, 2, 4,
        3, 5, 6, 7,
        12, 18, 13, 19,
        8, 10, 14, 20,
        16, 22, 9, 11,
        15, 21, 17, 23,
        // duplicates 0..7 for (& 31)
        0, 1, 2, 4,
        3, 5, 6, 7
    )

    private val TABLE1_NATIONAL_TO_INTERNAL = intArrayOf(
        0x00, 0x99, 0x09, 0x9A, 0xB0, 0xB2, 0xB4, 0xB1, 0xB3, 0x1C, 0x7B, 0x7C, 0x7D, 0x70, 0x71, 0x72,
        0x24, 0x96, 0x97, 0xA5, 0xA6, 0x05, 0x23, 0x6C, 0x2D, 0x54, 0x55, 0x60, 0x61, 0x0F, 0xA8, 0x10,
        0x03, 0xA7, 0x07, 0x04, 0x8E, 0x52, 0x53, 0x64, 0x65, 0x6B, 0x82, 0xB9, 0xBA, 0xBB, 0x6D, 0x2E,
        0x41, 0x77, 0x3B, 0x76, 0x4D, 0x90, 0x2F, 0x80, 0x39, 0x75, 0x21, 0x14, 0x47, 0x6E, 0x6F, 0x94,
        0x26, 0x95, 0x6A, 0x29, 0x7E, 0xBC, 0xBD, 0xBE, 0x18, 0x9B, 0xA9, 0x27, 0x31, 0xA3, 0xA4, 0x25,
        0x08, 0xAD, 0x36, 0x40, 0x46, 0x74, 0x3A, 0x78, 0x0D, 0x88, 0x17, 0x8B, 0x19, 0x93, 0x0E, 0x22,
        0x30, 0x81, 0x4E, 0x8A, 0x06, 0x8D, 0x0C, 0x0A, 0x11, 0x91, 0x2B, 0x2C, 0x0B, 0x37, 0x8F, 0x12,
        0x01, 0x28, 0x1E, 0x02, 0x5C, 0x5D, 0x9D, 0x9E, 0x1B, 0x98, 0x2A, 0x1A, 0x48, 0x35, 0x33, 0x1D,
        0x3C, 0x85, 0x16, 0x13, 0x4C, 0x66, 0x69, 0x68, 0x67, 0xAA, 0x62, 0x63, 0x5A, 0x5B, 0xAB, 0x84,
        0x4A, 0x4B, 0x49, 0x58, 0x59, 0x42, 0x83, 0x15
    )

    private val TABLE1_INTERNAL_TO_NATIONAL = intArrayOf(
        0x00, 0x70, 0x73, 0x20, 0x23, 0x15, 0x64, 0x22, 0x50, 0x02, 0x67, 0x6C, 0x66, 0x58, 0x5E, 0x1D,
        0x1F, 0x68, 0x6F, 0x83, 0x3B, 0x97, 0x82, 0x5A, 0x48, 0x5C, 0x7B, 0x78, 0x09, 0x7F, 0x72, 0x00,
        0x00, 0x3A, 0x5F, 0x16, 0x10, 0x4F, 0x40, 0x4B, 0x71, 0x43, 0x7A, 0x6A, 0x6B, 0x18, 0x2F, 0x36,
        0x60, 0x4C, 0x00, 0x7E, 0x00, 0x7D, 0x52, 0x6D, 0x00, 0x38, 0x56, 0x32, 0x80, 0x00, 0x00, 0x00,
        0x53, 0x30, 0x95, 0x00, 0x00, 0x00, 0x54, 0x3C, 0x7C, 0x92, 0x90, 0x91, 0x84, 0x34, 0x62, 0x00,
        0x00, 0x00, 0x25, 0x26, 0x19, 0x1A, 0x00, 0x00, 0x93, 0x94, 0x8C, 0x8D, 0x74, 0x75, 0x00, 0x00,
        0x1B, 0x1C, 0x8A, 0x8B, 0x27, 0x28, 0x85, 0x88, 0x87, 0x86, 0x42, 0x29, 0x17, 0x2E, 0x3D, 0x3E,
        0x0D, 0x0E, 0x0F, 0x00, 0x55, 0x39, 0x33, 0x31, 0x57, 0x00, 0x00, 0x0A, 0x0B, 0x0C, 0x44, 0x00,
        0x37, 0x61, 0x2A, 0x96, 0x8F, 0x81, 0x00, 0x00, 0x59, 0x00, 0x63, 0x5B, 0x00, 0x65, 0x24, 0x6E,
        0x35, 0x69, 0x00, 0x5D, 0x3F, 0x41, 0x11, 0x12, 0x79, 0x01, 0x03, 0x49, 0x00, 0x76, 0x77, 0x00,
        0x00, 0x00, 0x00, 0x4D, 0x4E, 0x13, 0x14, 0x21, 0x1E, 0x4A, 0x89, 0x8E, 0x00, 0x51, 0x00, 0x00,
        0x04, 0x07, 0x05, 0x08, 0x06, 0x00, 0x00, 0x00, 0x00, 0x2B, 0x2C, 0x2D, 0x45, 0x46, 0x47
    )

    fun nationalToInternalGen1(species: Int): Int {
        if (species !in 1..151) return 0
        return TABLE1_NATIONAL_TO_INTERNAL[species]
    }

    fun internalGen1ToNational(raw: Int): Int {
        if (raw <= 0 || raw >= TABLE1_INTERNAL_TO_NATIONAL.size) return 0
        return TABLE1_INTERNAL_TO_NATIONAL[raw]
    }

    fun rbyChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        for (i in offset until (offset + length)) {
            sum = (sum + (data[i].toInt() and 0xFF)) and 0xFF
        }
        return (sum xor 0xFF) and 0xFF
    }

    fun sum16(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        for (i in offset until (offset + length)) {
            sum = (sum + (data[i].toInt() and 0xFF)) and 0xFFFF
        }
        return sum
    }

    fun readUInt16BE(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    fun writeUInt16BE(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 1] = (value and 0xFF).toByte()
    }

    fun readUInt24BE(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 2].toLong() and 0xFFL)

    fun writeUInt24BE(bytes: ByteArray, offset: Int, value: Long) {
        bytes[offset] = ((value ushr 16) and 0xFFL).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFFL).toByte()
        bytes[offset + 2] = (value and 0xFFL).toByte()
    }

    fun readGen12String(bytes: ByteArray, offset: Int, maxLen: Int): String {
        val sb = StringBuilder()
        for (i in 0 until maxLen) {
            val b = bytes[offset + i].toInt() and 0xFF
            if (b == 0x50 || b == 0x00) break
            val ch = when (b) {
                0x7F -> ' '
                in 0x80..0x99 -> ('A'.code + (b - 0x80)).toChar()
                in 0xA0..0xB9 -> ('a'.code + (b - 0xA0)).toChar()
                in 0xF6..0xFF -> ('0'.code + (b - 0xF6)).toChar()
                0xE3 -> '-'
                else -> '?'
            }
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun writeGen12String(bytes: ByteArray, offset: Int, maxLen: Int, text: String) {
        for (i in 0 until maxLen) bytes[offset + i] = 0x50.toByte()
        val trimmed = text.take(maxLen - 1)
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            val code = when (ch) {
                ' ' -> 0x7F
                in 'A'..'Z' -> 0x80 + (ch.code - 'A'.code)
                in 'a'..'z' -> 0xA0 + (ch.code - 'a'.code)
                in '0'..'9' -> 0xF6 + (ch.code - '0'.code)
                '-' -> 0xE3
                else -> 0x7F
            }
            bytes[offset + i] = (code and 0xFF).toByte()
        }
        if (trimmed.length < maxLen) {
            bytes[offset + trimmed.length] = 0x50.toByte()
        }
    }

    private val FIRST_UNALIGNED_NATIONAL3 = 252
    private const val FIRST_UNALIGNED_INTERNAL3 = 277

    private val TABLE3_NATIONAL_TO_INTERNAL = intArrayOf(
        25, 25, 25, 25, 25, 25, 25, 25,
        25, 25, 25, 25, 25, 25, 25, 25, 25, 25,
        25, 25, 25, 25, 25, 25, 28, 28, 31, 31,
        112, 112, 112, 28, 28, 21, 21, 77, 77, 77,
        11, 11, 11, 77, 77, 77, 39, 39, 52, 21,
        15, 15, 20, 52, 78, 78, 78, 49, 49, 28,
        28, 42, 42, 73, 73, 48, 51, 51, 12, 12,
        -7, -7, 17, 17, -3, 26, 26, -19, 4, 4,
        4, 13, 13, 25, 25, 45, 43, 11, 11, -16,
        -16, -15, -15, -25, -25, 43, 43, 43, 43, -21,
        -21, 34, -35, 24, 24, 6, 6, 12, 53, 17,
        0, -15, -15, -22, -22, -22, 7, 7, 7, 12,
        -45, 24, 24, 24, 24, 24, 24, 24, 24, 24,
        27, 27, 22, 22, 22, 24, 24
    )

    private val TABLE3_INTERNAL_TO_NATIONAL = intArrayOf(
        -25, -25, -25,
        -25, -25, -25, -25, -25, -25, -25, -25, -25, -25,
        -25, -25, -25, -25, -25, -25, -25, -25, -25, -25,
        -25, -11, -11, -11, -28, -28, -21, -21, 19, -31,
        -31, -28, -28, 7, 7, -15, -15, 35, 25, 25,
        -21, 3, -20, 16, 16, 45, 15, 15, 21, 21,
        -12, -12, -4, -4, -4, -39, -39, -28, -28, -17,
        -17, 22, 22, 22, -13, -13, 15, 15, -11, -11,
        -52, -26, -26, -42, -42, -52, -49, -49, -25, -25,
        0, -6, -6, -48, -77, -77, -77, -51, -51, -12,
        -77, -77, -77, -7, -7, -7, -17, -24, -24, -43,
        -45, -12, -78, -78, -78, -34, -73, -73, -43, -43,
        -43, -43, -112, -112, -112, -24, -24, -24, -24, -24,
        -24, -24, -24, -24, -22, -22, -22, -27, -27, -24,
        -24, -53
    )

    fun nationalToInternalGen3(species: Int): Int {
        if (species !in 1..386) return 0
        val shift = species - FIRST_UNALIGNED_NATIONAL3
        if (shift < 0 || shift >= TABLE3_NATIONAL_TO_INTERNAL.size) return species
        return species + TABLE3_NATIONAL_TO_INTERNAL[shift]
    }

    fun internalGen3ToNational(raw: Int): Int {
        if (raw <= 0) return 0
        if (raw < FIRST_UNALIGNED_NATIONAL3) return raw
        val shift = raw - FIRST_UNALIGNED_INTERNAL3
        if (shift < 0 || shift >= TABLE3_INTERNAL_TO_NATIONAL.size) return 0
        val nat = raw + TABLE3_INTERNAL_TO_NATIONAL[shift]
        return if (nat in 1..386) nat else 0
    }

    fun crc16Ccitt(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var top = 0xFF
        var bot = 0xFF
        val end = offset + length
        for (i in offset until end) {
            val b = data[i].toInt() and 0xFF
            var x = b xor top
            x = x xor (x ushr 4)
            top = (bot xor (x ushr 3) xor ((x shl 4) and 0xFF)) and 0xFF
            bot = (x xor ((x shl 5) and 0xFF)) and 0xFF
        }
        return ((top shl 8) or bot) and 0xFFFF
    }

    fun crc16Invert(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var chk = 0xFFFF
        val end = offset + length
        for (i in offset until end) {
            val b = data[i].toInt() and 0xFF
            chk = CRC16_REFLECTED_TABLE[(b xor chk) and 0xFF] xor (chk ushr 8)
        }
        return (chk xor 0xFFFF) and 0xFFFF
    }

    fun checkSum32Folded(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var sum = 0L
        var pos = offset
        val end = offset + length
        while (pos + 3 < end) {
            sum = (sum + PkFileParser.readUInt32LE(data, pos)) and 0xFFFFFFFFL
            pos += 4
        }
        return (((sum and 0xFFFFL) + (sum ushr 16)) and 0xFFFFL).toInt()
    }

    fun cryptLcg(data: ByteArray, offset: Int, length: Int, initialSeed: Long) {
        var seed = initialSeed and 0xFFFFFFFFL
        var pos = offset
        val end = offset + length
        while (pos + 1 < end) {
            seed = (0x41C64E6DL * seed + 0x00006073L) and 0xFFFFFFFFL
            val xorWord = ((seed ushr 16) and 0xFFFFL).toInt()
            val cur = PkFileParser.readUInt16LE(data, pos)
            PkFileParser.writeUInt16LE(data, pos, cur xor xorWord)
            pos += 2
        }
    }

    private fun shuffleBlocks(data: ByteArray, offset: Int, blockSize: Int, sv: Int) {
        val src = data.copyOfRange(offset, offset + 4 * blockSize)
        val tableIdx = (sv and 31) * 4
        for (i in 0 until 4) {
            val desired = BLOCK_POSITION[tableIdx + i]
            src.copyInto(
                destination = data,
                destinationOffset = offset + i * blockSize,
                startIndex = desired * blockSize,
                endIndex = (desired + 1) * blockSize
            )
        }
    }

    fun decrypt3(data: ByteArray) {
        require(data.size == 80 || data.size == 100)
        val pid = PkFileParser.readUInt32LE(data, 0x00)
        val oid = PkFileParser.readUInt32LE(data, 0x04)
        val seed = (pid xor oid) and 0xFFFFFFFFL
        val sv = (pid % 24L).toInt()
        var pos = 0x20
        while (pos + 3 < 0x50) {
            val w = PkFileParser.readUInt32LE(data, pos)
            PkFileParser.writeUInt32LE(data, pos, w xor seed)
            pos += 4
        }
        shuffleBlocks(data, 0x20, 12, sv)
    }

    fun encrypt3(data: ByteArray) {
        require(data.size == 80 || data.size == 100)
        val pid = PkFileParser.readUInt32LE(data, 0x00)
        val oid = PkFileParser.readUInt32LE(data, 0x04)
        val seed = (pid xor oid) and 0xFFFFFFFFL
        val sv = BLOCK_POSITION_INVERT[(pid % 24L).toInt()]
        shuffleBlocks(data, 0x20, 12, sv)
        var pos = 0x20
        while (pos + 3 < 0x50) {
            val w = PkFileParser.readUInt32LE(data, pos)
            PkFileParser.writeUInt32LE(data, pos, w xor seed)
            pos += 4
        }
    }

    fun decrypt45(data: ByteArray) {
        require(data.size == 136 || data.size == 220 || data.size == 236)
        val pv = PkFileParser.readUInt32LE(data, 0x00)
        val chk = PkFileParser.readUInt16LE(data, 0x06).toLong()
        val sv = ((pv ushr 13) and 31L).toInt()
        cryptLcg(data, 0x08, 128, chk)
        if (data.size > 136) {
            cryptLcg(data, 136, data.size - 136, pv)
        }
        shuffleBlocks(data, 0x08, 32, sv)
    }

    fun encrypt45(data: ByteArray) {
        require(data.size == 136 || data.size == 220 || data.size == 236)
        val pv = PkFileParser.readUInt32LE(data, 0x00)
        val chk = PkFileParser.readUInt16LE(data, 0x06).toLong()
        val sv = BLOCK_POSITION_INVERT[((pv ushr 13) and 31L).toInt()]
        shuffleBlocks(data, 0x08, 32, sv)
        cryptLcg(data, 0x08, 128, chk)
        if (data.size > 136) {
            cryptLcg(data, 136, data.size - 136, pv)
        }
    }

    fun decrypt67(data: ByteArray) {
        require(data.size == 232 || data.size == 260)
        val pv = PkFileParser.readUInt32LE(data, 0x00)
        val sv = ((pv ushr 13) and 31L).toInt()
        cryptLcg(data, 0x08, 224, pv)
        if (data.size > 232) {
            cryptLcg(data, 232, data.size - 232, pv)
        }
        shuffleBlocks(data, 0x08, 56, sv)
    }

    fun encrypt67(data: ByteArray) {
        require(data.size == 232 || data.size == 260)
        val pv = PkFileParser.readUInt32LE(data, 0x00)
        val sv = BLOCK_POSITION_INVERT[((pv ushr 13) and 31L).toInt()]
        shuffleBlocks(data, 0x08, 56, sv)
        cryptLcg(data, 0x08, 224, pv)
        if (data.size > 232) {
            cryptLcg(data, 232, data.size - 232, pv)
        }
    }

    fun readGen3String(bytes: ByteArray, offset: Int, maxLen: Int): String {
        val sb = StringBuilder()
        for (i in 0 until maxLen) {
            val b = bytes[offset + i].toInt() and 0xFF
            if (b == 0xFF) break
            val ch = when (b) {
                0x00 -> ' '
                in 0xA1..0xAA -> ('0'.code + (b - 0xA1)).toChar()
                in 0xBB..0xD4 -> ('A'.code + (b - 0xBB)).toChar()
                in 0xD5..0xEE -> ('a'.code + (b - 0xD5)).toChar()
                0xAE -> '-'
                0xBA -> '\''
                else -> '?'
            }
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun writeGen3String(bytes: ByteArray, offset: Int, maxLen: Int, text: String) {
        for (i in 0 until maxLen) bytes[offset + i] = 0xFF.toByte()
        val trimmed = text.take(maxLen - 1)
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            val code = when (ch) {
                ' ' -> 0x00
                in '0'..'9' -> 0xA1 + (ch.code - '0'.code)
                in 'A'..'Z' -> 0xBB + (ch.code - 'A'.code)
                in 'a'..'z' -> 0xD5 + (ch.code - 'a'.code)
                '-' -> 0xAE
                '\'' -> 0xBA
                else -> 0x00
            }
            bytes[offset + i] = (code and 0xFF).toByte()
        }
    }

    fun readGen4String(bytes: ByteArray, offset: Int, maxBytes: Int): String {
        val sb = StringBuilder()
        val buf = ByteBuffer.wrap(bytes, offset, maxBytes).order(ByteOrder.LITTLE_ENDIAN)
        repeat(maxBytes / 2) {
            val code = buf.short.toInt() and 0xFFFF
            if (code == 0xFFFF || code == 0x0000) return sb.toString().trim()
            val ch = when (code) {
                0x01DE -> ' '
                in 0x0121..0x012A -> ('0'.code + (code - 0x0121)).toChar()
                in 0x012B..0x0144 -> ('A'.code + (code - 0x012B)).toChar()
                in 0x0145..0x015E -> ('a'.code + (code - 0x0145)).toChar()
                0x01BD -> '-'
                else -> '?'
            }
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun writeGen4String(bytes: ByteArray, offset: Int, maxBytes: Int, text: String) {
        val count = maxBytes / 2
        for (i in 0 until count) {
            PkFileParser.writeUInt16LE(bytes, offset + i * 2, 0xFFFF)
        }
        val trimmed = text.take(count - 1)
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            val code = when (ch) {
                ' ' -> 0x01DE
                in '0'..'9' -> 0x0121 + (ch.code - '0'.code)
                in 'A'..'Z' -> 0x012B + (ch.code - 'A'.code)
                in 'a'..'z' -> 0x0145 + (ch.code - 'a'.code)
                '-' -> 0x01BD
                else -> 0x01DE
            }
            PkFileParser.writeUInt16LE(bytes, offset + i * 2, code)
        }
        if (trimmed.length < count) {
            PkFileParser.writeUInt16LE(bytes, offset + trimmed.length * 2, 0xFFFF)
        }
    }

    fun isSlotAllZero(bytes: ByteArray, offset: Int, length: Int): Boolean {
        for (i in offset until offset + length) {
            if (bytes[i].toInt() != 0) return false
        }
        return true
    }

    fun decodeSlot(
        encryptedSlot: ByteArray,
        gen: Int,
        isParty: Boolean,
        sourceLabel: String
    ): WalkerPokemon? {
        if (encryptedSlot.all { it.toInt() == 0 }) return null
        val decrypted = encryptedSlot.copyOf()
        when (gen) {
            3 -> {
                if (decrypted.size != 80 && decrypted.size != 100) return null
                decrypt3(decrypted)
                val internalSpecies = PkFileParser.readUInt16LE(decrypted, 0x20)
                val natSpecies = internalGen3ToNational(internalSpecies)
                if (natSpecies !in 1..386) return null
                val chk = PkFileParser.readUInt16LE(decrypted, 0x1C)
                val expectedChk = computeGen3InnerChecksum(decrypted)
                if (chk != expectedChk && decrypted.size == 80) {
                    // Checksum sanity guard: reject corrupted box slots rather than showing garbage
                    return null
                }
                return parseDecryptedGen3(decrypted, natSpecies, sourceLabel)
            }
            4, 5 -> {
                if (decrypted.size != 136 && decrypted.size != 220 && decrypted.size != 236) return null
                decrypt45(decrypted)
                val species = PkFileParser.readUInt16LE(decrypted, 0x08)
                val maxGenSpecies = if (gen == 4) 493 else 649
                if (species !in 1..maxGenSpecies) return null
                return parseDecryptedGen45(decrypted, gen, sourceLabel)
            }
            6, 7 -> {
                if (decrypted.size != 232 && decrypted.size != 260) return null
                decrypt67(decrypted)
                val species = PkFileParser.readUInt16LE(decrypted, 0x08)
                val maxGenSpecies = if (gen == 6) 721 else 807
                if (species !in 1..maxGenSpecies) return null
                val padded260 = if (decrypted.size == 260) decrypted else decrypted.copyOf(260)
                val fileName = if (gen == 6) "0000.pk6" else "0000.pk7"
                val parsed = PkFileParser.parse(padded260, fileName, sourceLabel)
                val partyLvl = if (isParty && decrypted.size >= 260) {
                    (decrypted[0xEC].toInt() and 0xFF).takeIf { it in 1..100 }
                } else {
                    null
                }
                return parsed.copy(
                    level = partyLvl ?: parsed.level,
                    originFormat = if (gen == 6) PokemonFormat.PK6 else PokemonFormat.PK7,
                    rawPayloadBase64 = Base64.getEncoder().encodeToString(decrypted)
                )
            }
            else -> return null
        }
    }

    fun encodeSlot(pokemon: WalkerPokemon, targetGen: Int, isParty: Boolean): ByteArray {
        val raw = pokemon.rawPayloadBase64?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
        val encoded = when (targetGen) {
            3 -> encodeDecryptedGen3(pokemon, raw, isParty).also { encrypt3(it) }
            4 -> encodeDecryptedGen45(pokemon, raw, gen = 4, isParty = isParty).also { encrypt45(it) }
            5 -> encodeDecryptedGen45(pokemon, raw, gen = 5, isParty = isParty).also { encrypt45(it) }
            6, 7 -> encodeDecryptedGen67(pokemon, raw, gen = targetGen, isParty = isParty).also { encrypt67(it) }
            else -> error("Unsupported save generation: $targetGen")
        }
        return encoded
    }

    private fun parseDecryptedGen3(decrypted: ByteArray, natSpecies: Int, sourceLabel: String): WalkerPokemon {
        val meta = NationalDexCatalog.lookup(natSpecies)
        val pid = PkFileParser.readUInt32LE(decrypted, 0x00)
        val otid = PkFileParser.readUInt32LE(decrypted, 0x04)
        val tid = (otid and 0xFFFFL).toInt()
        val sid = ((otid ushr 16) and 0xFFFFL).toInt()
        val psv = ((pid ushr 16) xor (pid and 0xFFFFL))
        val tsv = (tid xor sid).toLong()
        val isShiny = (psv xor tsv) < 8L

        val nickname = readGen3String(decrypted, 0x08, 10).ifBlank { meta.name }
        val otName = readGen3String(decrypted, 0x14, 7)
        val exp = PkFileParser.readUInt32LE(decrypted, 0x24)
        val level = inferLevelFromExp(exp, meta.growthRate)
        val friendship = decrypted[0x29].toInt() and 0xFF
        val moves = (0..3).mapNotNull { slot ->
            val id = PkFileParser.readUInt16LE(decrypted, 0x2C + slot * 2)
            if (id > 0) BattleDataCatalog.findMoveById(id)?.name else null
        }.ifEmpty { BattleDataCatalog.defaultMovesFor(meta.dexNumber, level) }

        val evs = StatSpread(
            hp = decrypted[0x38].toInt() and 0xFF,
            atk = decrypted[0x39].toInt() and 0xFF,
            def = decrypted[0x3A].toInt() and 0xFF,
            speed = decrypted[0x3B].toInt() and 0xFF,
            spAtk = decrypted[0x3C].toInt() and 0xFF,
            spDef = decrypted[0x3D].toInt() and 0xFF
        )
        val ivPacked = PkFileParser.readUInt32LE(decrypted, 0x48)
        val ivs = StatSpread(
            hp = (ivPacked and 0x1FL).toInt(),
            atk = ((ivPacked ushr 5) and 0x1FL).toInt(),
            def = ((ivPacked ushr 10) and 0x1FL).toInt(),
            speed = ((ivPacked ushr 15) and 0x1FL).toInt(),
            spAtk = ((ivPacked ushr 20) and 0x1FL).toInt(),
            spDef = ((ivPacked ushr 25) and 0x1FL).toInt()
        )
        val nature = BattleDataCatalog.natureById((pid % 25L).toInt()).name
        val ability = BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        val gender = FormAndGenderCatalog.genderForSpecies(meta.dexNumber, kotlin.random.Random(pid))
        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            nickname = nickname,
            speciesName = meta.name,
            level = level,
            experience = exp,
            friendship = friendship,
            isShiny = isShiny,
            types = meta.types,
            generation = meta.generation,
            originFormat = PokemonFormat.PK3,
            originSource = sourceLabel,
            rawPayloadBase64 = Base64.getEncoder().encodeToString(decrypted),
            otName = otName,
            otId = tid,
            otSecretId = sid,
            pid = pid,
            nature = nature,
            ability = ability,
            ivs = ivs,
            evs = evs,
            moves = moves,
            gender = gender
        )
    }

    private fun parseDecryptedGen45(decrypted: ByteArray, gen: Int, sourceLabel: String): WalkerPokemon {
        val species = PkFileParser.readUInt16LE(decrypted, 0x08).coerceIn(1, NationalDexCatalog.MAX_DEX)
        val meta = NationalDexCatalog.lookup(species)
        val pid = PkFileParser.readUInt32LE(decrypted, 0x00)
        val tidSid = PkFileParser.readUInt32LE(decrypted, 0x0C)
        val tid = (tidSid and 0xFFFFL).toInt()
        val sid = ((tidSid ushr 16) and 0xFFFFL).toInt()
        val psv = ((pid ushr 16) xor (pid and 0xFFFFL))
        val isShiny = (psv xor (tid xor sid).toLong()) < 8L

        val exp = PkFileParser.readUInt32LE(decrypted, 0x10)
        val level = inferLevelFromExp(exp, meta.growthRate)
        val friendship = decrypted[0x14].toInt() and 0xFF
        val abilityId = decrypted[0x15].toInt() and 0xFF
        val ability = if (abilityId > 0) {
            BattleDataCatalog.findAbilityNameById(abilityId)
                ?: BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        } else {
            BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name
        }

        val evs = StatSpread(
            hp = decrypted[0x18].toInt() and 0xFF,
            atk = decrypted[0x19].toInt() and 0xFF,
            def = decrypted[0x1A].toInt() and 0xFF,
            speed = decrypted[0x1B].toInt() and 0xFF,
            spAtk = decrypted[0x1C].toInt() and 0xFF,
            spDef = decrypted[0x1D].toInt() and 0xFF
        )
        val moves = (0..3).mapNotNull { slot ->
            val id = PkFileParser.readUInt16LE(decrypted, 0x28 + slot * 2)
            if (id > 0) BattleDataCatalog.findMoveById(id)?.name else null
        }.ifEmpty { BattleDataCatalog.defaultMovesFor(meta.dexNumber, level) }

        val ivPacked = PkFileParser.readUInt32LE(decrypted, 0x38)
        val ivs = StatSpread(
            hp = (ivPacked and 0x1FL).toInt(),
            atk = ((ivPacked ushr 5) and 0x1FL).toInt(),
            def = ((ivPacked ushr 10) and 0x1FL).toInt(),
            speed = ((ivPacked ushr 15) and 0x1FL).toInt(),
            spAtk = ((ivPacked ushr 20) and 0x1FL).toInt(),
            spDef = ((ivPacked ushr 25) and 0x1FL).toInt()
        )
        val flags40 = decrypted[0x40].toInt() and 0xFF
        val parsedGender = when {
            (flags40 and 0x04) != 0 -> CompanionGender.GENDERLESS
            (flags40 and 0x02) != 0 -> CompanionGender.FEMALE
            else -> CompanionGender.MALE
        }
        val parsedFormId = (flags40 ushr 3) and 0x1F
        val natureId = if (gen == 5) (decrypted[0x41].toInt() and 0xFF) else (pid % 25L).toInt()
        val nature = BattleDataCatalog.natureById(natureId).name

        val nickname = if (gen == 5) readGen5Utf16(decrypted, 0x48, 22) else readGen4String(decrypted, 0x48, 22)
        val otName = if (gen == 5) readGen5Utf16(decrypted, 0x68, 16) else readGen4String(decrypted, 0x68, 16)

        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            formId = parsedFormId,
            nickname = nickname.ifBlank { meta.name },
            speciesName = meta.name,
            level = level,
            experience = exp,
            friendship = friendship,
            isShiny = isShiny,
            types = meta.types,
            generation = meta.generation,
            originFormat = if (gen == 4) PokemonFormat.PK4 else PokemonFormat.PK5,
            originSource = sourceLabel,
            rawPayloadBase64 = Base64.getEncoder().encodeToString(decrypted),
            otName = otName,
            otId = tid,
            otSecretId = sid,
            pid = pid,
            nature = nature,
            ability = ability,
            ivs = ivs,
            evs = evs,
            moves = moves,
            gender = parsedGender,
            formName = FormAndGenderCatalog.formNameFor(meta.dexNumber, parsedFormId)
        )
    }

    private fun encodeDecryptedGen3(pokemon: WalkerPokemon, raw: ByteArray?, isParty: Boolean): ByteArray {
        val targetSize = if (isParty) 100 else 80
        val out = ByteArray(targetSize)
        val preserveGen3 = raw != null && (raw.size == 80 || raw.size == 100) &&
            internalGen3ToNational(PkFileParser.readUInt16LE(raw, 0x20)) in 1..386
        if (preserveGen3 && raw != null) {
            raw.copyInto(out, 0, 0, raw.size.coerceAtMost(targetSize))
        }

        val internalSpecies = nationalToInternalGen3(pokemon.speciesId)
        require(internalSpecies > 0) { "${pokemon.speciesName} cannot be stored in a Gen 3 save (#1–#386)." }

        val tid = pokemon.otId and 0xFFFF
        val sid = pokemon.otSecretId and 0xFFFF
        val natureId = BattleDataCatalog.findNature(pokemon.nature).id.coerceIn(0, 24)
        val pid = if (preserveGen3) {
            PkFileParser.readUInt32LE(out, 0x00)
        } else {
            val basePid = if (pokemon.pid != 0L) pokemon.pid else NationalDexCatalog.generatePid(pokemon.isShiny, tid, sid)
            // Adjust PID % 25 to match nature while keeping PSV close
            val adjusted = ((basePid / 25L) * 25L + natureId.toLong()) and 0xFFFFFFFFL
            adjusted
        }

        PkFileParser.writeUInt32LE(out, 0x00, pid)
        PkFileParser.writeUInt32LE(out, 0x04, (tid.toLong() or (sid.toLong() shl 16)))
        writeGen3String(out, 0x08, 10, pokemon.nickname)
        if (!preserveGen3) {
            PkFileParser.writeUInt16LE(out, 0x12, 0x0202) // English
        }
        writeGen3String(out, 0x14, 7, pokemon.otName.ifBlank { "PKWalker" })

        PkFileParser.writeUInt16LE(out, 0x20, internalSpecies)
        PkFileParser.writeUInt32LE(out, 0x24, pokemon.experience.coerceAtLeast(1L))
        out[0x29] = (pokemon.friendship.coerceIn(0, 255)).toByte()

        for (slot in 0..3) {
            val moveDef = pokemon.moves.getOrNull(slot)?.let { BattleDataCatalog.findMove(it) }
            val moveId = moveDef?.id?.takeIf { it <= 354 } ?: if (slot == 0) 33 else 0
            PkFileParser.writeUInt16LE(out, 0x2C + slot * 2, moveId)
            out[0x34 + slot] = (moveDef?.maxPp ?: if (moveId == 33) 35 else 0).toByte()
        }

        out[0x38] = pokemon.evs.hp.coerceIn(0, 255).toByte()
        out[0x39] = pokemon.evs.atk.coerceIn(0, 255).toByte()
        out[0x3A] = pokemon.evs.def.coerceIn(0, 255).toByte()
        out[0x3B] = pokemon.evs.speed.coerceIn(0, 255).toByte()
        out[0x3C] = pokemon.evs.spAtk.coerceIn(0, 255).toByte()
        out[0x3D] = pokemon.evs.spDef.coerceIn(0, 255).toByte()

        if (!preserveGen3) {
            out[0x45] = 0x55 // Met location (Route 101-style)
            PkFileParser.writeUInt16LE(out, 0x46, (pokemon.level.coerceIn(1, 100) and 0x7F) or (4 shl 11))
        }
        val ivs = pokemon.ivs
        val existingFlags = if (preserveGen3) (PkFileParser.readUInt32LE(out, 0x48) and 0xC0000000L) else 0L
        val packedIv = (ivs.hp.coerceIn(0, 31).toLong()) or
            (ivs.atk.coerceIn(0, 31).toLong() shl 5) or
            (ivs.def.coerceIn(0, 31).toLong() shl 10) or
            (ivs.speed.coerceIn(0, 31).toLong() shl 15) or
            (ivs.spAtk.coerceIn(0, 31).toLong() shl 20) or
            (ivs.spDef.coerceIn(0, 31).toLong() shl 25) or
            existingFlags
        PkFileParser.writeUInt32LE(out, 0x48, packedIv)

        PkFileParser.writeUInt16LE(out, 0x1C, computeGen3InnerChecksum(out))

        if (isParty) {
            val stats = RouteBattleEngine.computeStats(pokemon)
            PkFileParser.writeUInt32LE(out, 0x50, 0L) // Status OK
            out[0x54] = pokemon.level.coerceIn(1, 100).toByte()
            out[0x55] = 0xFF.toByte() // Mail ID none
            PkFileParser.writeUInt16LE(out, 0x56, stats.hp)
            PkFileParser.writeUInt16LE(out, 0x58, stats.hp)
            PkFileParser.writeUInt16LE(out, 0x5A, stats.atk)
            PkFileParser.writeUInt16LE(out, 0x5C, stats.def)
            PkFileParser.writeUInt16LE(out, 0x5E, stats.speed)
            PkFileParser.writeUInt16LE(out, 0x60, stats.spAtk)
            PkFileParser.writeUInt16LE(out, 0x62, stats.spDef)
        }
        return out
    }

    private fun encodeDecryptedGen45(pokemon: WalkerPokemon, raw: ByteArray?, gen: Int, isParty: Boolean): ByteArray {
        val partySize = if (gen == 4) 236 else 220
        val targetSize = if (isParty) partySize else 136
        val out = ByteArray(targetSize)
        val preserve45 = raw != null && (raw.size == 136 || raw.size == 220 || raw.size == 236)
        if (preserve45 && raw != null) {
            raw.copyInto(out, 0, 0, raw.size.coerceAtMost(targetSize))
        }

        val maxSpecies = if (gen == 4) 493 else 649
        require(pokemon.speciesId in 1..maxSpecies) { "${pokemon.speciesName} exceeds Gen $gen Dex cap (#$maxSpecies)." }

        val pid = if (pokemon.pid != 0L) pokemon.pid else NationalDexCatalog.generatePid(pokemon.isShiny, pokemon.otId, pokemon.otSecretId)
        PkFileParser.writeUInt32LE(out, 0x00, pid)
        PkFileParser.writeUInt16LE(out, 0x08, pokemon.speciesId)
        PkFileParser.writeUInt32LE(
            out,
            0x0C,
            (pokemon.otId.toLong() and 0xFFFFL) or ((pokemon.otSecretId.toLong() and 0xFFFFL) shl 16)
        )
        PkFileParser.writeUInt32LE(out, 0x10, pokemon.experience.coerceAtLeast(1L))
        out[0x14] = pokemon.friendship.coerceIn(0, 255).toByte()
        val abilityId = BattleDataCatalog.findAbilityByName(pokemon.ability)?.id ?: 0
        if (abilityId in 1..255) out[0x15] = abilityId.toByte()
        if (!preserve45) out[0x17] = 0x02 // English

        out[0x18] = pokemon.evs.hp.coerceIn(0, 255).toByte()
        out[0x19] = pokemon.evs.atk.coerceIn(0, 255).toByte()
        out[0x1A] = pokemon.evs.def.coerceIn(0, 255).toByte()
        out[0x1B] = pokemon.evs.speed.coerceIn(0, 255).toByte()
        out[0x1C] = pokemon.evs.spAtk.coerceIn(0, 255).toByte()
        out[0x1D] = pokemon.evs.spDef.coerceIn(0, 255).toByte()

        val maxMove = if (gen == 4) 467 else 559
        for (slot in 0..3) {
            val moveDef = pokemon.moves.getOrNull(slot)?.let { BattleDataCatalog.findMove(it) }
            val moveId = moveDef?.id?.takeIf { it <= maxMove } ?: if (slot == 0) 33 else 0
            PkFileParser.writeUInt16LE(out, 0x28 + slot * 2, moveId)
            out[0x30 + slot] = (moveDef?.maxPp ?: if (moveId == 33) 35 else 0).toByte()
        }

        val ivs = pokemon.ivs
        val existingFlags = PkFileParser.readUInt32LE(out, 0x38) and 0xC0000000L
        val packedIv = (ivs.hp.coerceIn(0, 31).toLong()) or
            (ivs.atk.coerceIn(0, 31).toLong() shl 5) or
            (ivs.def.coerceIn(0, 31).toLong() shl 10) or
            (ivs.speed.coerceIn(0, 31).toLong() shl 15) or
            (ivs.spAtk.coerceIn(0, 31).toLong() shl 20) or
            (ivs.spDef.coerceIn(0, 31).toLong() shl 25) or
            existingFlags
        PkFileParser.writeUInt32LE(out, 0x38, packedIv)

        val genderBit = when (pokemon.gender) {
            CompanionGender.GENDERLESS -> 0x04
            CompanionGender.FEMALE -> 0x02
            else -> 0x00
        }
        val fatefulBit = out[0x40].toInt() and 0x01
        out[0x40] = (fatefulBit or genderBit or ((pokemon.formId.coerceIn(0, 31)) shl 3)).toByte()
        if (gen == 5) {
            out[0x41] = (BattleDataCatalog.findNature(pokemon.nature).id and 0xFF).toByte()
        }

        if (gen == 5) {
            writeGen5Utf16(out, 0x48, 22, pokemon.nickname)
            writeGen5Utf16(out, 0x68, 16, pokemon.otName.ifBlank { "PKWalker" })
        } else {
            writeGen4String(out, 0x48, 22, pokemon.nickname)
            writeGen4String(out, 0x68, 16, pokemon.otName.ifBlank { "PKWalker" })
        }
        if (!preserve45) {
            out[0x82] = pokemon.level.coerceIn(1, 100).toByte()
            out[0x83] = 4 // Poke Ball
            out[0x5F] = if (gen == 4) 7 else 21 // origin game HG / B
        }

        PkFileParser.recomputeChecksum(out)

        if (isParty) {
            val stats = RouteBattleEngine.computeStats(pokemon)
            out[0x88] = 0 // Status
            out[0x8C] = pokemon.level.coerceIn(1, 100).toByte()
            PkFileParser.writeUInt16LE(out, 0x8E, stats.hp)
            PkFileParser.writeUInt16LE(out, 0x90, stats.hp)
            PkFileParser.writeUInt16LE(out, 0x92, stats.atk)
            PkFileParser.writeUInt16LE(out, 0x94, stats.def)
            PkFileParser.writeUInt16LE(out, 0x96, stats.speed)
            PkFileParser.writeUInt16LE(out, 0x98, stats.spAtk)
            PkFileParser.writeUInt16LE(out, 0x9A, stats.spDef)
        }
        return out
    }

    private fun encodeDecryptedGen67(pokemon: WalkerPokemon, raw: ByteArray?, gen: Int, isParty: Boolean): ByteArray {
        val targetSize = if (isParty) 260 else 232
        val exported260 = PkFileParser.export(pokemon.copy(rawPayloadBase64 = raw?.takeIf { it.size == 232 || it.size == 260 }?.let {
            Base64.getEncoder().encodeToString(it.copyOf(260))
        }), forcePk7 = true)
        val out = exported260.copyOf(targetSize)
        if (out[0x1D].toInt() and 0xF8 == 0 && pokemon.formId > 0) {
            out[0x1D] = ((out[0x1D].toInt() and 0x07) or ((pokemon.formId.coerceIn(0, 31)) shl 3)).toByte()
        }
        if (out[0xE3].toInt() == 0) out[0xE3] = 2 // English
        if (out[0xDF].toInt() == 0) out[0xDF] = if (gen == 6) 24 else 30 // X / Sun origin
        out[0xDD] = pokemon.level.coerceIn(1, 100).toByte()
        if (out[0xDC].toInt() == 0) out[0xDC] = 4 // Poke Ball

        // Checksum over 0x08..0xE7
        PkFileParser.recomputeChecksum(out)

        if (isParty) {
            val stats = RouteBattleEngine.computeStats(pokemon)
            PkFileParser.writeUInt32LE(out, 0xE8, 0L)
            out[0xEC] = pokemon.level.coerceIn(1, 100).toByte()
            PkFileParser.writeUInt16LE(out, 0xF0, stats.hp)
            PkFileParser.writeUInt16LE(out, 0xF2, stats.hp)
            PkFileParser.writeUInt16LE(out, 0xF4, stats.atk)
            PkFileParser.writeUInt16LE(out, 0xF6, stats.def)
            PkFileParser.writeUInt16LE(out, 0xF8, stats.speed)
            PkFileParser.writeUInt16LE(out, 0xFA, stats.spAtk)
            PkFileParser.writeUInt16LE(out, 0xFC, stats.spDef)
        }
        return out
    }

    private fun computeGen3InnerChecksum(decrypted80Or100: ByteArray): Int {
        var sum = 0
        var pos = 0x20
        while (pos < 0x50) {
            sum = (sum + PkFileParser.readUInt16LE(decrypted80Or100, pos)) and 0xFFFF
            pos += 2
        }
        return sum
    }

    private fun readGen5Utf16(bytes: ByteArray, offset: Int, maxBytes: Int): String {
        val buf = ByteBuffer.wrap(bytes, offset, maxBytes).order(ByteOrder.LITTLE_ENDIAN)
        val sb = StringBuilder()
        repeat(maxBytes / 2) {
            val ch = buf.short.toInt() and 0xFFFF
            if (ch == 0xFFFF || ch == 0x0000) return sb.toString().trim()
            sb.append(ch.toChar())
        }
        return sb.toString().trim()
    }

    private fun writeGen5Utf16(bytes: ByteArray, offset: Int, maxBytes: Int, text: String) {
        val count = maxBytes / 2
        for (i in 0 until count) PkFileParser.writeUInt16LE(bytes, offset + i * 2, 0xFFFF)
        val trimmed = text.take(count - 1)
        for (i in trimmed.indices) {
            PkFileParser.writeUInt16LE(bytes, offset + i * 2, trimmed[i].code)
        }
        if (trimmed.length < count) {
            PkFileParser.writeUInt16LE(bytes, offset + trimmed.length * 2, 0xFFFF)
        }
    }

    private fun inferLevelFromExp(exp: Long, growthRate: com.pkwalker.shared.model.GrowthRate): Int {
        var lvl = 1
        while (lvl < 100 && exp >= NationalDexCatalog.expForLevel(lvl + 1, growthRate)) {
            lvl++
        }
        return lvl
    }

    // -------------------------------------------------------------------------
    // Gen 1 & Gen 2 Slot Encoders / Decoders
    // -------------------------------------------------------------------------

    fun decodeGen1Slot(
        body: ByteArray,
        otBytes: ByteArray,
        nickBytes: ByteArray,
        isParty: Boolean,
        sourceLabel: String
    ): WalkerPokemon? {
        if (body.size < 33) return null
        val natSpecies = internalGen1ToNational(body[0].toInt() and 0xFF)
        if (natSpecies !in 1..151) return null
        val meta = NationalDexCatalog.lookup(natSpecies)
        val tid = readUInt16BE(body, 0x0C)
        val exp = readUInt24BE(body, 0x0E)
        val boxLvl = (body[0x03].toInt() and 0xFF).takeIf { it in 1..100 }
        val partyLvl = if (isParty && body.size >= 44) (body[0x21].toInt() and 0xFF).takeIf { it in 1..100 } else null
        val level = partyLvl ?: boxLvl ?: inferLevelFromExp(exp, meta.growthRate)

        val dv = readUInt16BE(body, 0x1B)
        val dvAtk = (dv ushr 12) and 0xF
        val dvDef = (dv ushr 8) and 0xF
        val dvSpe = (dv ushr 4) and 0xF
        val dvSpc = dv and 0xF
        val dvHp = ((dvAtk and 1) shl 3) or ((dvDef and 1) shl 2) or ((dvSpe and 1) shl 1) or (dvSpc and 1)
        val ivs = StatSpread(dvHp * 2, dvAtk * 2, dvDef * 2, dvSpc * 2, dvSpc * 2, dvSpe * 2)

        val moves = (0..3).mapNotNull { slot ->
            val id = body[0x08 + slot].toInt() and 0xFF
            if (id > 0) BattleDataCatalog.findMoveById(id)?.name else null
        }.ifEmpty { BattleDataCatalog.defaultMovesFor(meta.dexNumber, level) }

        val nickname = readGen12String(nickBytes, 0, nickBytes.size).ifBlank { meta.name }
        val otName = readGen12String(otBytes, 0, otBytes.size)
        val combined = body.copyOf(44) + otBytes.copyOf(11) + nickBytes.copyOf(11)

        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            nickname = nickname,
            speciesName = meta.name,
            level = level,
            experience = exp,
            friendship = 70,
            isShiny = false,
            types = meta.types,
            generation = meta.generation,
            originFormat = PokemonFormat.PK1,
            originSource = sourceLabel,
            rawPayloadBase64 = Base64.getEncoder().encodeToString(combined),
            otName = otName,
            otId = tid,
            otSecretId = 0,
            nature = "Hardy",
            ability = BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name,
            ivs = ivs,
            evs = StatSpread(0, 0, 0, 0, 0, 0),
            moves = moves,
            gender = CompanionGender.UNKNOWN
        )
    }

    fun encodeGen1Slot(pokemon: WalkerPokemon, isParty: Boolean): Triple<ByteArray, ByteArray, ByteArray> {
        val raw = pokemon.rawPayloadBase64?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
        val preserve = raw != null && raw.size == 66 && internalGen1ToNational(raw[0].toInt() and 0xFF) in 1..151

        val bodySize = if (isParty) 44 else 33
        val body = ByteArray(bodySize)
        val ot = ByteArray(11) { 0x50.toByte() }
        val nick = ByteArray(11) { 0x50.toByte() }

        if (preserve && raw != null) {
            raw.copyInto(body, 0, 0, bodySize.coerceAtMost(44))
            raw.copyInto(ot, 0, 44, 55)
            raw.copyInto(nick, 0, 55, 66)
        }

        val internalSpecies = nationalToInternalGen1(pokemon.speciesId)
        require(internalSpecies > 0) { "${pokemon.speciesName} cannot be stored in a Gen 1 save (#1–#151)." }

        val meta = NationalDexCatalog.lookup(pokemon.speciesId)
        val stats = RouteBattleEngine.computeStats(pokemon)
        body[0x00] = internalSpecies.toByte()
        writeUInt16BE(body, 0x01, stats.hp.coerceAtLeast(1))
        body[0x03] = pokemon.level.coerceIn(1, 100).toByte()
        if (!preserve) {
            body[0x05] = gen1TypeId(meta.primaryType).toByte()
            body[0x06] = gen1TypeId(meta.secondaryType ?: meta.primaryType).toByte()
            body[0x07] = 45.toByte() // CatchRate
        }
        for (slot in 0..3) {
            val moveDef = pokemon.moves.getOrNull(slot)?.let { BattleDataCatalog.findMove(it) }
            val moveId = moveDef?.id?.takeIf { it <= 165 } ?: if (slot == 0) 33 else 0
            body[0x08 + slot] = moveId.toByte()
            body[0x1D + slot] = ((moveDef?.maxPp ?: if (moveId == 33) 35 else 0).coerceIn(0, 63)).toByte()
        }
        writeUInt16BE(body, 0x0C, pokemon.otId and 0xFFFF)
        writeUInt24BE(body, 0x0E, pokemon.experience.coerceIn(1L, 0xFFFFFFL))

        val dvAtk = (pokemon.ivs.atk / 2).coerceIn(0, 15)
        val dvDef = (pokemon.ivs.def / 2).coerceIn(0, 15)
        val dvSpe = (pokemon.ivs.speed / 2).coerceIn(0, 15)
        val dvSpc = (pokemon.ivs.spAtk / 2).coerceIn(0, 15)
        writeUInt16BE(body, 0x1B, (dvAtk shl 12) or (dvDef shl 8) or (dvSpe shl 4) or dvSpc)

        if (isParty) {
            body[0x21] = pokemon.level.coerceIn(1, 100).toByte()
            writeUInt16BE(body, 0x22, stats.hp.coerceAtLeast(1))
            writeUInt16BE(body, 0x24, stats.atk)
            writeUInt16BE(body, 0x26, stats.def)
            writeUInt16BE(body, 0x28, stats.speed)
            writeUInt16BE(body, 0x2A, stats.spAtk)
        }

        writeGen12String(ot, 0, 11, pokemon.otName.ifBlank { "RED" })
        writeGen12String(nick, 0, 11, pokemon.nickname)
        return Triple(body, ot, nick)
    }

    fun decodeGen2Slot(
        body: ByteArray,
        otBytes: ByteArray,
        nickBytes: ByteArray,
        isParty: Boolean,
        isEgg: Boolean,
        sourceLabel: String
    ): WalkerPokemon? {
        if (body.size < 32) return null
        val species = body[0].toInt() and 0xFF
        if (species !in 1..251) return null
        val meta = NationalDexCatalog.lookup(species)
        val tid = readUInt16BE(body, 0x06)
        val exp = readUInt24BE(body, 0x08)
        val storedLvl = (body[0x1F].toInt() and 0xFF).takeIf { it in 1..100 }
        val level = storedLvl ?: inferLevelFromExp(exp, meta.growthRate)
        val friendship = body[0x1B].toInt() and 0xFF

        val dv = readUInt16BE(body, 0x15)
        val dvAtk = (dv ushr 12) and 0xF
        val dvDef = (dv ushr 8) and 0xF
        val dvSpe = (dv ushr 4) and 0xF
        val dvSpc = dv and 0xF
        val dvHp = ((dvAtk and 1) shl 3) or ((dvDef and 1) shl 2) or ((dvSpe and 1) shl 1) or (dvSpc and 1)
        val isShiny = dvDef == 10 && dvSpe == 10 && dvSpc == 10 && (dvAtk and 2) != 0
        val ivs = StatSpread(dvHp * 2, dvAtk * 2, dvDef * 2, dvSpc * 2, dvSpc * 2, dvSpe * 2)

        val moves = (0..3).mapNotNull { slot ->
            val id = body[0x02 + slot].toInt() and 0xFF
            if (id > 0) BattleDataCatalog.findMoveById(id)?.name else null
        }.ifEmpty { BattleDataCatalog.defaultMovesFor(meta.dexNumber, level) }

        val nickname = readGen12String(nickBytes, 0, nickBytes.size).ifBlank { if (isEgg) "Egg" else meta.name }
        val otName = readGen12String(otBytes, 0, otBytes.size)
        val combined = body.copyOf(48) + otBytes.copyOf(11) + nickBytes.copyOf(11)

        return WalkerPokemon(
            id = UUID.randomUUID().toString(),
            speciesId = meta.dexNumber,
            nickname = nickname,
            speciesName = meta.name,
            level = level,
            experience = exp,
            friendship = friendship,
            isShiny = isShiny,
            types = meta.types,
            generation = meta.generation,
            originFormat = PokemonFormat.PK2,
            originSource = sourceLabel,
            rawPayloadBase64 = Base64.getEncoder().encodeToString(combined),
            otName = otName,
            otId = tid,
            otSecretId = 0,
            nature = "Hardy",
            ability = BattleDataCatalog.abilityForSpecies(meta.dexNumber, meta.primaryType).name,
            ivs = ivs,
            evs = StatSpread(0, 0, 0, 0, 0, 0),
            moves = moves,
            gender = FormAndGenderCatalog.genderForSpecies(meta.dexNumber)
        )
    }

    fun encodeGen2Slot(pokemon: WalkerPokemon, isParty: Boolean): Triple<ByteArray, ByteArray, ByteArray> {
        val raw = pokemon.rawPayloadBase64?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
        val preserve = raw != null && raw.size == 70 && (raw[0].toInt() and 0xFF) in 1..251

        val bodySize = if (isParty) 48 else 32
        val body = ByteArray(bodySize)
        val ot = ByteArray(11) { 0x50.toByte() }
        val nick = ByteArray(11) { 0x50.toByte() }

        if (preserve && raw != null) {
            raw.copyInto(body, 0, 0, bodySize.coerceAtMost(48))
            raw.copyInto(ot, 0, 48, 59)
            raw.copyInto(nick, 0, 59, 70)
        }

        require(pokemon.speciesId in 1..251) { "${pokemon.speciesName} cannot be stored in a Gen 2 save (#1–#251)." }
        body[0x00] = pokemon.speciesId.toByte()
        for (slot in 0..3) {
            val moveDef = pokemon.moves.getOrNull(slot)?.let { BattleDataCatalog.findMove(it) }
            val moveId = moveDef?.id?.takeIf { it <= 251 } ?: if (slot == 0) 33 else 0
            body[0x02 + slot] = moveId.toByte()
            body[0x17 + slot] = ((moveDef?.maxPp ?: if (moveId == 33) 35 else 0).coerceIn(0, 63)).toByte()
        }
        writeUInt16BE(body, 0x06, pokemon.otId and 0xFFFF)
        writeUInt24BE(body, 0x08, pokemon.experience.coerceIn(1L, 0xFFFFFFL))

        val dvAtk = if (pokemon.isShiny) (((pokemon.ivs.atk / 2).coerceIn(0, 15)) or 0x02) else (pokemon.ivs.atk / 2).coerceIn(0, 15)
        val dvDef = if (pokemon.isShiny) 10 else (pokemon.ivs.def / 2).coerceIn(0, 15)
        val dvSpe = if (pokemon.isShiny) 10 else (pokemon.ivs.speed / 2).coerceIn(0, 15)
        val dvSpc = if (pokemon.isShiny) 10 else (pokemon.ivs.spAtk / 2).coerceIn(0, 15)
        writeUInt16BE(body, 0x15, (dvAtk shl 12) or (dvDef shl 8) or (dvSpe shl 4) or dvSpc)

        body[0x1B] = pokemon.friendship.coerceIn(0, 255).toByte()
        if (!preserve) {
            body[0x1D] = (pokemon.level.coerceIn(1, 63) and 0x3F).toByte()
        }
        body[0x1F] = pokemon.level.coerceIn(1, 100).toByte()

        if (isParty) {
            val stats = RouteBattleEngine.computeStats(pokemon)
            body[0x20] = 0
            writeUInt16BE(body, 0x22, stats.hp.coerceAtLeast(1))
            writeUInt16BE(body, 0x24, stats.hp.coerceAtLeast(1))
            writeUInt16BE(body, 0x26, stats.atk)
            writeUInt16BE(body, 0x28, stats.def)
            writeUInt16BE(body, 0x2A, stats.speed)
            writeUInt16BE(body, 0x2C, stats.spAtk)
            writeUInt16BE(body, 0x2E, stats.spDef)
        }

        writeGen12String(ot, 0, 11, pokemon.otName.ifBlank { "GOLD" })
        writeGen12String(nick, 0, 11, pokemon.nickname)
        return Triple(body, ot, nick)
    }

    private fun gen1TypeId(type: PokemonType): Int = when (type) {
        PokemonType.NORMAL -> 0
        PokemonType.FIGHTING -> 1
        PokemonType.FLYING -> 2
        PokemonType.POISON -> 3
        PokemonType.GROUND -> 4
        PokemonType.ROCK -> 5
        PokemonType.BUG -> 7
        PokemonType.GHOST -> 8
        PokemonType.FIRE -> 20
        PokemonType.WATER -> 21
        PokemonType.GRASS -> 22
        PokemonType.ELECTRIC -> 23
        PokemonType.PSYCHIC -> 24
        PokemonType.ICE -> 25
        PokemonType.DRAGON -> 26
        else -> 0
    }
}
