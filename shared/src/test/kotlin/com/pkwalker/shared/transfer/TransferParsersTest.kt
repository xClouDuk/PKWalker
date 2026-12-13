package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.PokemonFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferParsersTest {

    @Test
    fun `pk4 round trip preserves species and recomputes valid checksum`() {
        val bytes = ByteArray(236)
        PkFileParser.writeUInt32LE(bytes, 0x00, 0x12345678L) // PID
        PkFileParser.writeUInt16LE(bytes, 0x08, 25) // Pikachu
        PkFileParser.writeUInt32LE(bytes, 0x10, 1000L) // EXP
        bytes[0xCA] = 70.toByte()
        PkFileParser.recomputeChecksum(bytes)

        val parsed = PkFileParser.parse(bytes, "pikachu.pk4")
        assertEquals(25, parsed.speciesId)
        assertEquals("Pikachu", parsed.speciesName)
        assertEquals(PokemonFormat.PK4, parsed.originFormat)
        assertEquals(1000L, parsed.experience)

        val updated = parsed.copy(experience = 1500L, friendship = 120)
        val exported = PkFileParser.export(updated)

        val reparsed = PkFileParser.parse(exported, "pikachu.pk4")
        assertEquals(1500L, reparsed.experience)
        assertEquals(120, reparsed.friendship)
    }

    @Test
    fun `pksm bank encodes and decodes Gen 1 through Gen 9 pokemon`() {
        val mons = listOf(
            NationalDexCatalog.createPokemon(25, level = 15),
            NationalDexCatalog.createPokemon(448, level = 32),
            NationalDexCatalog.createPokemon(906, level = 12)
        )
        val bankBytes = PksmBankParser.createBank(mons, boxes = 1)
        assertTrue(PksmBankParser.isPksmBank(bankBytes))

        val decoded = PksmBankParser.parse(bankBytes)
        assertEquals(3, decoded.pokemon.size)
        assertEquals(25, decoded.pokemon[0].speciesId)
        assertEquals(448, decoded.pokemon[1].speciesId)
        assertEquals(906, decoded.pokemon[2].speciesId)
        assertEquals(9, decoded.pokemon[2].generation)
    }

    @Test
    fun `showdown codec parses and formats pokemon with shiny and nickname`() {
        val paste = """
            Sparky (Pikachu) @ Light Ball
            Level: 25
            Shiny: Yes
        """.trimIndent()

        val parsed = ShowdownCodec.parseSet(paste)
        assertEquals(1, parsed.size)
        val mon = parsed.first()
        assertEquals(25, mon.speciesId)
        assertEquals("Sparky", mon.nickname)
        assertEquals("Light Ball", mon.heldItemName)
        assertEquals(25, mon.level)
        assertTrue(mon.isShiny)

        val formatted = ShowdownCodec.formatSet(mon)
        assertTrue(formatted.contains("Sparky (Pikachu)"))
        assertTrue(formatted.contains("@ Light Ball"))
        assertTrue(formatted.contains("Shiny: Yes"))
    }
}
