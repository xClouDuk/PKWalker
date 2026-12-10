package com.pkwalker.shared.transfer

import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.WalkerPokemon

/**
 * Parser & writer for PKSM bank `.bnk` files under `/3ds/PKSM/banks/`, shared by
 * 3DS PKSM and PKForge's bank import/export workflow.
 */
object PksmBankParser {
    private val MAGIC = "PKSMBANK".encodeToByteArray()
    private const val DEFAULT_HEADER_SIZE = 16
    private const val DEFAULT_SLOT_SIZE = 264 // 4-byte gen tag + 260-byte pk6/pk7 payload

    data class BankParseResult(
        val version: Int,
        val boxes: Int,
        val pokemon: List<WalkerPokemon>
    )

    fun isPksmBank(bytes: ByteArray): Boolean {
        if (bytes.size < MAGIC.size) return false
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun parse(
        bytes: ByteArray,
        sourceLabel: String = "PKSM Bank",
        slotSize: Int = DEFAULT_SLOT_SIZE
    ): BankParseResult {
        require(isPksmBank(bytes)) { "Not a valid PKSMBANK file." }
        val version = PkFileParser.readUInt32LE(bytes, 8).toInt()
        val boxes = if (bytes.size >= 16) PkFileParser.readUInt32LE(bytes, 12).toInt().coerceAtLeast(1) else 1

        val found = mutableListOf<WalkerPokemon>()
        var offset = DEFAULT_HEADER_SIZE
        var slotIdx = 0
        while (offset + slotSize <= bytes.size) {
            val payload = bytes.copyOfRange(offset + 4, offset + slotSize)
            val species = PkFileParser.readUInt16LE(payload, 0x08)
            if (species in 1..1025) {
                val parsed = PkFileParser.parse(
                    bytes = payload,
                    fileName = "slot_$slotIdx.pk7",
                    sourceLabel = sourceLabel
                ).copy(originFormat = PokemonFormat.PKSM_BNK)
                found += parsed
            }
            offset += slotSize
            slotIdx++
        }

        return BankParseResult(version = version, boxes = boxes, pokemon = found)
    }

    fun createBank(pokemon: List<WalkerPokemon>, boxes: Int = 1): ByteArray {
        val slotsPerBox = 30
        val totalSlots = boxes.coerceAtLeast(1) * slotsPerBox
        val out = ByteArray(DEFAULT_HEADER_SIZE + totalSlots * DEFAULT_SLOT_SIZE)
        MAGIC.copyInto(out, 0)
        PkFileParser.writeUInt32LE(out, 8, 2L) // version 2
        PkFileParser.writeUInt32LE(out, 12, boxes.toLong())

        pokemon.take(totalSlots).forEachIndexed { idx, mon ->
            val slotOffset = DEFAULT_HEADER_SIZE + idx * DEFAULT_SLOT_SIZE
            val payload = PkFileParser.export(mon)
            // 4-byte generation marker
            PkFileParser.writeUInt32LE(out, slotOffset, mon.generation.toLong())
            if (payload != null) {
                val copyLen = payload.size.coerceAtMost(DEFAULT_SLOT_SIZE - 4)
                payload.copyInto(out, slotOffset + 4, 0, copyLen)
            } else {
                // Minimal valid species + exp header so round-tripping simulated mons works too.
                PkFileParser.writeUInt16LE(out, slotOffset + 4 + 0x08, mon.speciesId)
                PkFileParser.writeUInt32LE(out, slotOffset + 4 + 0x10, mon.experience)
            }
        }
        return out
    }
}
