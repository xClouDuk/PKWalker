package com.pkwalker.shared.transfer

import com.pkwalker.shared.catalog.NationalDexCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSaveBridgeTest {

    // -------------------------------------------------------------------------
    // Synthetic Save Builders Matching Real Cartridge/Emulator Layouts
    // -------------------------------------------------------------------------

    private fun buildGen3Save(frlg: Boolean, emerald: Boolean = !frlg): ByteArray {
        val bytes = ByteArray(0x20000)
        // Build active Slot 0 (14 sectors at 0x0000..0xDFFF)
        for (id in 0 until 14) {
            val ofs = id * 0x1000
            PkFileParser.writeUInt16LE(bytes, ofs + 0xFF4, id)
            PkFileParser.writeUInt32LE(bytes, ofs + 0xFF8, 0x08012025L)
            PkFileParser.writeUInt32LE(bytes, ofs + 0xFFC, 5L)
        }
        // Sector 0 game version marker
        if (frlg) {
            PkFileParser.writeUInt32LE(bytes, 0xAC, 1L)
        } else if (emerald) {
            PkFileParser.writeUInt32LE(bytes, 0xAC, 0x12345678L)
            bytes[0x900] = 0x01 // non-zero beyond 0x890 distinguishes Emerald from RS
        }
        // Seed Sector 1 Party with 2 companions (#252 Treecko, #25 Pikachu)
        val partyCountOfs = 0x1000 + if (frlg) 0x034 else 0x234
        val partyStartOfs = partyCountOfs + 4
        bytes[partyCountOfs] = 2
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(252, level = 12), 3, true)
            .copyInto(bytes, partyStartOfs)
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(25, level = 14), 3, true)
            .copyInto(bytes, partyStartOfs + 100)

        // Seed Sector 5 Box 1 Slot 0 with #358 Chimecho (unaligned Hoenn species!)
        val boxSlot0Ofs = 5 * 0x1000 + 4
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(358, level = 20), 3, false)
            .copyInto(bytes, boxSlot0Ofs)

        for (id in 0 until 14) {
            val ofs = id * 0x1000
            val chk = SaveCryptoAndChecksums.checkSum32Folded(bytes, ofs, 0xF80)
            PkFileParser.writeUInt16LE(bytes, ofs + 0xFF6, chk)
        }
        return bytes
    }

    private fun buildGen4Save(
        generalSize: Int,
        storageStart: Int,
        storageSize: Int,
        footerSize: Int,
        partyOffset: Int,
        withDsvFooter: Boolean = false
    ): ByteArray {
        val core = ByteArray(0x80000)
        // Put partition 1 as newest
        val gStart = 0x40000
        val sStart = 0x40000 + storageStart

        listOf(0, gStart).forEach { gs ->
            PkFileParser.writeUInt32LE(core, gs + generalSize - 0x0C, generalSize.toLong())
            PkFileParser.writeUInt32LE(core, gs + generalSize - 0x08, 0x20060623L)
        }
        listOf(storageStart, sStart).forEach { ss ->
            PkFileParser.writeUInt32LE(core, ss + storageSize - 0x0C, storageSize.toLong())
            PkFileParser.writeUInt32LE(core, ss + storageSize - 0x08, 0x20060623L)
        }
        if (footerSize == 0x10) {
            PkFileParser.writeUInt32LE(core, 0 + generalSize - 0x10, 1L)
            PkFileParser.writeUInt32LE(core, gStart + generalSize - 0x10, 2L)
            PkFileParser.writeUInt32LE(core, storageStart + storageSize - 0x10, 1L)
            PkFileParser.writeUInt32LE(core, sStart + storageSize - 0x10, 2L)
        } else {
            PkFileParser.writeUInt32LE(core, 0 + generalSize - 0x14, 1L)
            PkFileParser.writeUInt32LE(core, gStart + generalSize - 0x14, 2L)
            PkFileParser.writeUInt32LE(core, storageStart + storageSize - 0x14, 1L)
            PkFileParser.writeUInt32LE(core, sStart + storageSize - 0x14, 2L)
        }

        // Add 2 party companions (#155 Cyndaquil, #448 Lucario)
        core[gStart + partyOffset - 4] = 2
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(155, level = 18), 4, true)
            .copyInto(core, gStart + partyOffset)
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(448, level = 32), 4, true)
            .copyInto(core, gStart + partyOffset + 236)

        // Add Box 1 Slot 0 (#133 Eevee)
        val boxStart = if (footerSize == 0x10) 0 else 4
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(133, level = 10, isShiny = true), 4, false)
            .copyInto(core, sStart + boxStart)

        val gChk = SaveCryptoAndChecksums.crc16Ccitt(core, gStart, generalSize - footerSize)
        PkFileParser.writeUInt16LE(core, gStart + generalSize - 2, gChk)
        val sChk = SaveCryptoAndChecksums.crc16Ccitt(core, sStart, storageSize - footerSize)
        PkFileParser.writeUInt16LE(core, sStart + storageSize - 2, sChk)

        if (!withDsvFooter) return core
        val dsvFooter = "|<--Snip above here to create a raw sav by excluding this DeSmuME savedata footer:|".encodeToByteArray()
        return core + dsvFooter
    }

    private fun buildGen5Save(b2w2: Boolean): ByteArray {
        val bytes = ByteArray(0x80000)
        val footerOfs = if (b2w2) 0x25F00 else 0x23F00
        val footerLen = if (b2w2) 0x94 else 0x8C
        val footerChkOfs = if (b2w2) 0x25FA2 else 0x23F9A

        // Party: 2 companions (#495 Snivy, #637 Volcarona)
        bytes[0x18E04] = 2
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(495, level = 15), 5, true)
            .copyInto(bytes, 0x18E08)
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(637, level = 59), 5, true)
            .copyInto(bytes, 0x18E08 + 220)

        // Box 1 Slot 2: #570 Zorua
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(570, level = 25), 5, false)
            .copyInto(bytes, 0x0400 + 2 * 136)

        for (b in 0 until 24) {
            val ofs = 0x0400 + b * 0x1000
            val chk = SaveCryptoAndChecksums.crc16Ccitt(bytes, ofs, 0x0FF0)
            PkFileParser.writeUInt16LE(bytes, ofs + 0x0FF2, chk)
            PkFileParser.writeUInt16LE(bytes, footerOfs + 2 + b * 2, chk)
        }
        val pChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, 0x18E00, 0x0534)
        PkFileParser.writeUInt16LE(bytes, 0x19336, pChk)
        PkFileParser.writeUInt16LE(bytes, footerOfs + 0x34, pChk)

        val fChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, footerOfs, footerLen)
        PkFileParser.writeUInt16LE(bytes, footerChkOfs, fChk)
        return bytes
    }

    private fun buildGen67Save(
        size: Int,
        gen: Int,
        partyId: Int,
        partyOfs: Int,
        boxId: Int,
        boxOfs: Int,
        boxLen: Int
    ): ByteArray {
        val bytes = ByteArray(size)
        val bo = size - 0x200
        PkFileParser.writeUInt32LE(bytes, bo + 0x10, 0x42454546L)

        // 2 Party members (#650 Chespin, #700 Sylveon)
        bytes[partyOfs + 6 * 260] = 2
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(650, level = 16), gen, true)
            .copyInto(bytes, partyOfs)
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(700, level = 42), gen, true)
            .copyInto(bytes, partyOfs + 260)

        // Box 1 Slot 0
        val speciesInBox = if (gen == 7) 778 else 658 // Mimikyu or Greninja
        SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(speciesInBox, level = 36), gen, false)
            .copyInto(bytes, boxOfs)

        val pChk = if (gen == 6) SaveCryptoAndChecksums.crc16Ccitt(bytes, partyOfs, 0x061C)
        else SaveCryptoAndChecksums.crc16Invert(bytes, partyOfs, 0x061C)
        val bChk = if (gen == 6) SaveCryptoAndChecksums.crc16Ccitt(bytes, boxOfs, boxLen)
        else SaveCryptoAndChecksums.crc16Invert(bytes, boxOfs, boxLen)

        PkFileParser.writeUInt16LE(bytes, bo + 0x14 + partyId * 8 + 6, pChk)
        PkFileParser.writeUInt16LE(bytes, bo + 0x14 + boxId * 8 + 6, bChk)
        return bytes
    }

    // -------------------------------------------------------------------------
    // Tests
    // -------------------------------------------------------------------------

    @Test
    fun `gen3 emerald and frlg roundtrip handles unaligned hoenn species and party compaction`() {
        val emerald = buildGen3Save(frlg = false, emerald = true)
        val parsed = GameSaveBridge.parseSave(emerald, "emerald.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN3_E, parsed.format)
        assertTrue(parsed.canWriteSafely)
        assertEquals(252, parsed.party[0].pokemon?.speciesId)
        assertEquals(25, parsed.party[1].pokemon?.speciesId)
        assertEquals(358, parsed.boxes[0][0].pokemon?.speciesId) // Hoenn unaligned species

        val cyndaquil = NationalDexCatalog.createPokemon(155, level = 20, otName = "Ethan")
        val edited = GameSaveBridge.applyEditsAndVerify(
            originalBytes = emerald,
            fileName = "emerald.sav",
            actions = listOf(
                SaveEditAction.WithdrawToPkWalker(boxIndex = -1, slotIndex = 0),
                SaveEditAction.DepositFromPkWalker(boxIndex = 0, slotIndex = 5, pokemon = cyndaquil)
            )
        ).getOrThrow()

        assertTrue(edited.updatedSnapshot.canWriteSafely)
        assertEquals(1, edited.updatedSnapshot.partyCount)
        assertEquals(25, edited.updatedSnapshot.party[0].pokemon?.speciesId) // compacted cleanly!
        assertNull(edited.updatedSnapshot.party[1].pokemon)
        assertEquals(155, edited.updatedSnapshot.boxes[0][5].pokemon?.speciesId)
        assertEquals(252, edited.withdrawnPokemon.single().speciesId)

        val frlg = buildGen3Save(frlg = true, emerald = false)
        assertEquals(SaveGameFormat.GEN3_FRLG, GameSaveBridge.parseSave(frlg, "firered.sav").getOrThrow().format)
    }

    @Test
    fun `gen4 hgss dp pt and dsv footer preserve size and validate checksums`() {
        val hgssDsv = buildGen4Save(0xF628, 0xF700, 0x12310, 0x10, 0x98, withDsvFooter = true)
        val parsed = GameSaveBridge.parseSave(hgssDsv, "heartgold.dsv").getOrThrow()
        assertEquals(SaveGameFormat.GEN4_HGSS, parsed.format)
        assertTrue(parsed.canWriteSafely)
        assertEquals(155, parsed.party[0].pokemon?.speciesId)
        assertEquals(448, parsed.party[1].pokemon?.speciesId)
        assertEquals(133, parsed.boxes[0][0].pokemon?.speciesId)
        assertTrue(parsed.boxes[0][0].pokemon?.isShiny == true)

        val dp = buildGen4Save(0xC100, 0xC100, 0x121E0, 0x14, 0x98)
        assertEquals(SaveGameFormat.GEN4_DP, GameSaveBridge.parseSave(dp, "pearl.sav").getOrThrow().format)

        val pt = buildGen4Save(0xCF2C, 0xCF2C, 0x121E4, 0x14, 0xA0)
        assertEquals(SaveGameFormat.GEN4_PT, GameSaveBridge.parseSave(pt, "platinum.sav").getOrThrow().format)

        // Deposit into .dsv and confirm footer & size remain intact
        val piplup = NationalDexCatalog.createPokemon(393, level = 12)
        val applied = GameSaveBridge.applyEditsAndVerify(
            hgssDsv,
            "heartgold.dsv",
            listOf(SaveEditAction.SwapWithPkWalker(boxIndex = 0, slotIndex = 0, incomingPokemon = piplup))
        ).getOrThrow()
        assertEquals(hgssDsv.size, applied.mutatedBytes.size)
        assertTrue(applied.updatedSnapshot.canWriteSafely)
        assertEquals(393, applied.updatedSnapshot.boxes[0][0].pokemon?.speciesId)
        assertEquals(133, applied.withdrawnPokemon.single().speciesId)
    }

    @Test
    fun `gen5 bw and b2w2 validate all box and mirror checksums cleanly`() {
        val bw = buildGen5Save(b2w2 = false)
        val b2 = buildGen5Save(b2w2 = true)
        assertEquals(SaveGameFormat.GEN5_BW, GameSaveBridge.parseSave(bw, "black.sav").getOrThrow().format)
        val parsedB2 = GameSaveBridge.parseSave(b2, "white2.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN5_B2W2, parsedB2.format)
        assertTrue(parsedB2.canWriteSafely)
        assertEquals(570, parsedB2.boxes[0][2].pokemon?.speciesId)

        val reshiram = NationalDexCatalog.createPokemon(643, level = 70)
        val edited = GameSaveBridge.applyEditsAndVerify(
            b2,
            "white2.sav",
            listOf(SaveEditAction.DepositFromPkWalker(boxIndex = 3, slotIndex = 10, pokemon = reshiram))
        ).getOrThrow()
        assertTrue(edited.updatedSnapshot.canWriteSafely)
        assertEquals(643, edited.updatedSnapshot.boxes[3][10].pokemon?.speciesId)
    }

    @Test
    fun `gen6 xy oras and gen7 sm usum parse verify and mutate safely`() {
        val xy = buildGen67Save(0x65600, 6, 18, 0x14200, 53, 0x22600, 0x34AD0)
        val usum = buildGen67Save(0x6CC00, 7, 4, 0x01600, 14, 0x05200, 0x36600)

        val parsedXy = GameSaveBridge.parseSave(xy, "main").getOrThrow()
        assertEquals(SaveGameFormat.GEN6_XY, parsedXy.format)
        assertEquals(658, parsedXy.boxes[0][0].pokemon?.speciesId)

        val parsedUsum = GameSaveBridge.parseSave(usum, "main").getOrThrow()
        assertEquals(SaveGameFormat.GEN7_USUM, parsedUsum.format)
        assertEquals(778, parsedUsum.boxes[0][0].pokemon?.speciesId)

        val cosmo = NationalDexCatalog.createPokemon(789, level = 5)
        val editedUsum = GameSaveBridge.applyEditsAndVerify(
            usum,
            "main",
            listOf(SaveEditAction.DepositFromPkWalker(boxIndex = 2, slotIndex = 0, pokemon = cosmo))
        ).getOrThrow()
        assertTrue(editedUsum.updatedSnapshot.canWriteSafely)
        assertEquals(789, editedUsum.updatedSnapshot.boxes[2][0].pokemon?.speciesId)
    }

    @Test
    fun `safety guards block corrupted saves last party member withdrawal and future gen species`() {
        val corruptedEmerald = buildGen3Save(frlg = false, emerald = true)
        corruptedEmerald[0x5010] = (corruptedEmerald[0x5010].toInt() xor 0xFF).toByte() // flip 1 bit in Box sector
        val corruptedSnap = GameSaveBridge.parseSave(corruptedEmerald, "emerald.sav").getOrThrow()
        assertFalse(corruptedSnap.checksumsValid)
        assertFalse(corruptedSnap.canWriteSafely)

        val writeAttempt = GameSaveBridge.applyEditsAndVerify(
            corruptedEmerald,
            "emerald.sav",
            listOf(SaveEditAction.WithdrawToPkWalker(0, 0))
        )
        assertTrue(writeAttempt.isFailure)

        // Future gen species (#906 Sprigatito) rejected for Gen 4 HGSS (#493 cap)
        val hgss = buildGen4Save(0xF628, 0xF700, 0x12310, 0x10, 0x98)
        val sprigatito = NationalDexCatalog.createPokemon(906, level = 5)
        val capAttempt = GameSaveBridge.applyEditsAndVerify(
            hgss,
            "hgss.sav",
            listOf(SaveEditAction.DepositFromPkWalker(0, 1, sprigatito))
        )
        assertTrue(capAttempt.isFailure)

        // Withdrawing ALL party companions blocked
        val partyWipeAttempt = GameSaveBridge.applyEditsAndVerify(
            hgss,
            "hgss.sav",
            listOf(
                SaveEditAction.WithdrawToPkWalker(-1, 0),
                SaveEditAction.WithdrawToPkWalker(-1, 1)
            )
        )
        assertTrue(partyWipeAttempt.isFailure)
    }

    @Test
    fun `pksm bank roundtrip works inside GameSaveBridge`() {
        val bank = PksmBankParser.createBank(listOf(NationalDexCatalog.createPokemon(25, level = 50)), boxes = 2)
        val snap = GameSaveBridge.parseSave(bank, "bank.bnk").getOrThrow()
        assertEquals(SaveGameFormat.PKSM_BANK, snap.format)
        assertTrue(snap.canWriteSafely)
        assertNotNull(snap.boxes[0][0].pokemon)

        val lucario = NationalDexCatalog.createPokemon(448, level = 40)
        val updated = GameSaveBridge.applyEditsAndVerify(
            bank,
            "bank.bnk",
            listOf(SaveEditAction.DepositFromPkWalker(1, 29, lucario))
        ).getOrThrow()
        assertEquals(448, updated.updatedSnapshot.boxes[1][29].pokemon?.speciesId)
    }

    private fun writeGen1ListForTest(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        entries: List<Triple<ByteArray, ByteArray, ByteArray>>
    ) {
        val bodySize = if (isParty) 44 else 33
        val totalLen = 1 + (capacity + 1) + (bodySize + 22) * capacity
        for (i in offset until offset + totalLen) bytes[i] = 0
        bytes[offset] = entries.size.toByte()
        for (i in 0 until capacity + 1) bytes[offset + 1 + i] = 0xFF.toByte()
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity
        entries.forEachIndexed { idx, (body, ot, nick) ->
            bytes[offset + 1 + idx] = body[0]
            body.copyInto(bytes, bodiesStart + idx * bodySize, 0, bodySize)
            ot.copyInto(bytes, otStart + idx * 11, 0, 11)
            nick.copyInto(bytes, nickStart + idx * 11, 0, 11)
        }
        bytes[offset + 1 + entries.size] = 0xFF.toByte()
    }

    private fun buildGen1Save(yellow: Boolean, rtcTailBytes: Int = 0): ByteArray {
        val core = ByteArray(0x8000)
        core[0x271C] = if (yellow) 90 else 0
        core[0x284C] = 0x80.toByte() // Box 1 current, initialized

        val partyEntries = listOf(
            SaveCryptoAndChecksums.encodeGen1Slot(NationalDexCatalog.createPokemon(25, level = 15, otName = "ASH"), true),
            SaveCryptoAndChecksums.encodeGen1Slot(NationalDexCatalog.createPokemon(1, level = 12, otName = "ASH"), true)
        )
        writeGen1ListForTest(core, 0x2F2C, 6, true, partyEntries)

        val box1Entries = listOf(
            SaveCryptoAndChecksums.encodeGen1Slot(NationalDexCatalog.createPokemon(151, level = 30, otName = "OAK"), false)
        )
        writeGen1ListForTest(core, 0x30C0, 20, false, box1Entries)
        for (b in 0 until 12) {
            val ofs = if (b < 6) 0x4000 + b * 0x462 else 0x6000 + (b - 6) * 0x462
            writeGen1ListForTest(core, ofs, 20, false, if (b == 0) box1Entries else emptyList())
        }
        core[0x3523] = SaveCryptoAndChecksums.rbyChecksum(core, 0x2598, 0x3523 - 0x2598).toByte()
        core[0x5A4C] = SaveCryptoAndChecksums.rbyChecksum(core, 0x4000, 6 * 0x462).toByte()
        core[0x7A4C] = SaveCryptoAndChecksums.rbyChecksum(core, 0x6000, 6 * 0x462).toByte()
        if (rtcTailBytes <= 0) return core
        val tail = ByteArray(rtcTailBytes) { (0x40 + it).toByte() }
        return core + tail
    }

    private fun writeGen2ListForTest(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        entries: List<Pair<Triple<ByteArray, ByteArray, ByteArray>, Boolean>>
    ) {
        val bodySize = if (isParty) 48 else 32
        val totalLen = 1 + (capacity + 1) + (bodySize + 22) * capacity
        for (i in offset until offset + totalLen) bytes[i] = 0
        bytes[offset] = entries.size.toByte()
        for (i in 0 until capacity + 1) bytes[offset + 1 + i] = 0xFF.toByte()
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity
        entries.forEachIndexed { idx, (triple, isEgg) ->
            val (body, ot, nick) = triple
            bytes[offset + 1 + idx] = if (isEgg) 0xFD.toByte() else body[0]
            body.copyInto(bytes, bodiesStart + idx * bodySize, 0, bodySize)
            ot.copyInto(bytes, otStart + idx * 11, 0, 11)
            nick.copyInto(bytes, nickStart + idx * 11, 0, 11)
        }
        bytes[offset + 1 + entries.size] = 0xFF.toByte()
    }

    private fun buildGen2Save(crystal: Boolean, partyHasEggSlot1: Boolean = false, rtcTailBytes: Int = 0): ByteArray {
        val core = ByteArray(0x8000)
        val partyOfs = if (crystal) 0x2865 else 0x288A
        val curBoxOfs = if (crystal) 0x2D10 else 0x2D6C
        val chkEnd = if (crystal) 0x2B82 else 0x2D68
        val chk1 = if (crystal) 0x2D0D else 0x2D69
        val chk2 = if (crystal) 0x1F0D else 0x7E6D

        val partyEntries = listOf(
            SaveCryptoAndChecksums.encodeGen2Slot(NationalDexCatalog.createPokemon(155, level = 14, otName = "GOLD"), true) to false,
            SaveCryptoAndChecksums.encodeGen2Slot(NationalDexCatalog.createPokemon(175, level = 5, otName = "ELM"), true) to partyHasEggSlot1
        )
        writeGen2ListForTest(core, partyOfs, 6, true, partyEntries)

        val shinyGyarados = NationalDexCatalog.createPokemon(130, level = 30, isShiny = true, otName = "GOLD")
        val box1Entries = listOf(SaveCryptoAndChecksums.encodeGen2Slot(shinyGyarados, false) to false)
        for (b in 0 until 14) {
            val bOfs = if (b < 7) 0x4000 + b * 0x450 else 0x6000 + (b - 7) * 0x450
            writeGen2ListForTest(core, bOfs, 20, false, if (b == 0) box1Entries else emptyList())
        }
        core.copyInto(core, curBoxOfs, 0x4000, 0x4000 + 0x44E)

        val chk = SaveCryptoAndChecksums.sum16(core, 0x2009, chkEnd - 0x2009 + 1)
        PkFileParser.writeUInt16LE(core, chk1, chk)
        PkFileParser.writeUInt16LE(core, chk2, chk)
        if (crystal) {
            core.copyInto(core, 0x1209, 0x2009, 0x2009 + 0xB7A)
        } else {
            core.copyInto(core, 0x15C7, 0x2009, 0x222F)
            core.copyInto(core, 0x3D69, 0x222F, 0x23D9)
            core.copyInto(core, 0x0C6B, 0x23D9, 0x2856)
            core.copyInto(core, 0x7E39, 0x2856, 0x288A)
            core.copyInto(core, 0x10E8, 0x288A, 0x2D69)
        }
        if (rtcTailBytes <= 0) return core
        val tail = ByteArray(rtcTailBytes) { (0x70 + it).toByte() }
        return core + tail
    }

    @Test
    fun `gen1 red blue yellow sav and srm roundtrip preserves rtc tail and internal species`() {
        val yellowSrm = buildGen1Save(yellow = true, rtcTailBytes = 48)
        val snap = GameSaveBridge.parseSave(yellowSrm, "Pokemon_Yellow.srm").getOrThrow()
        assertEquals(SaveGameFormat.GEN1_YELLOW, snap.format)
        assertTrue(snap.canWriteSafely)
        assertEquals(25, snap.party[0].pokemon?.speciesId)
        assertEquals(1, snap.party[1].pokemon?.speciesId)
        assertEquals(151, snap.boxes[0][0].pokemon?.speciesId) // #151 Mew!

        val charizard = NationalDexCatalog.createPokemon(6, level = 36, otName = "RED")
        val edited = GameSaveBridge.applyEditsAndVerify(
            originalBytes = yellowSrm,
            fileName = "Pokemon_Yellow.srm",
            actions = listOf(
                SaveEditAction.DepositFromPkWalker(boxIndex = 4, slotIndex = 0, pokemon = charizard),
                SaveEditAction.WithdrawToPkWalker(boxIndex = -1, slotIndex = 1)
            )
        ).getOrThrow()

        assertEquals(yellowSrm.size, edited.mutatedBytes.size)
        // Verify trailing 48B RetroArch/Gambatte RTC bytes are untouched byte-for-byte
        assertTrue(yellowSrm.copyOfRange(0x8000, yellowSrm.size).contentEquals(edited.mutatedBytes.copyOfRange(0x8000, edited.mutatedBytes.size)))
        assertTrue(edited.updatedSnapshot.canWriteSafely)
        assertEquals(1, edited.updatedSnapshot.partyCount)
        assertEquals(6, edited.updatedSnapshot.boxes[4][0].pokemon?.speciesId)

        val rb = buildGen1Save(yellow = false)
        assertEquals(SaveGameFormat.GEN1_RB, GameSaveBridge.parseSave(rb, "blue.sav").getOrThrow().format)
    }

    @Test
    fun `gen2 crystal and gs sav srm roundtrip preserves shiny dvs mirrors and blocks egg only party`() {
        val crystalSrm = buildGen2Save(crystal = true, partyHasEggSlot1 = true, rtcTailBytes = 44)
        val snap = GameSaveBridge.parseSave(crystalSrm, "Crystal.srm").getOrThrow()
        assertEquals(SaveGameFormat.GEN2_CRYSTAL, snap.format)
        assertTrue(snap.canWriteSafely)
        assertEquals(2, snap.partyCount)
        assertEquals(1, snap.playablePartyCount)
        assertTrue(snap.party[1].isEgg)
        assertTrue(snap.boxes[0][0].pokemon?.isShiny == true) // shiny Gyarados DV check

        // Trying to withdraw the only non-egg companion (Cyndaquil) leaves only an Egg -> MUST fail!
        val eggSoftlockAttempt = GameSaveBridge.applyEditsAndVerify(
            crystalSrm,
            "Crystal.srm",
            listOf(SaveEditAction.WithdrawToPkWalker(boxIndex = -1, slotIndex = 0))
        )
        assertTrue(eggSoftlockAttempt.isFailure)

        // Swapping Cyndaquil with Espeon keeps 1 playable party member -> succeeds cleanly!
        val espeon = NationalDexCatalog.createPokemon(196, level = 28, otName = "GOLD")
        val swapRes = GameSaveBridge.applyEditsAndVerify(
            crystalSrm,
            "Crystal.srm",
            listOf(SaveEditAction.SwapWithPkWalker(boxIndex = -1, slotIndex = 0, incomingPokemon = espeon))
        ).getOrThrow()
        assertEquals(crystalSrm.size, swapRes.mutatedBytes.size)
        assertTrue(swapRes.updatedSnapshot.canWriteSafely)
        assertEquals(196, swapRes.updatedSnapshot.party[0].pokemon?.speciesId)
        assertEquals(155, swapRes.withdrawnPokemon.single().speciesId)

        val gs = buildGen2Save(crystal = false)
        val gsSnap = GameSaveBridge.parseSave(gs, "gold.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN2_GS, gsSnap.format)
        assertTrue(gsSnap.canWriteSafely)
    }

    @Test
    fun `gba srm and 3ds dat bin sav extensions work cleanly`() {
        val gbaSrm = buildGen3Save(frlg = false, emerald = true) + ByteArray(16) { 0x5A }
        val gbaSnap = GameSaveBridge.parseSave(gbaSrm, "emerald.srm").getOrThrow()
        assertEquals(SaveGameFormat.GEN3_E, gbaSnap.format)
        assertTrue(gbaSnap.canWriteSafely)

        val saveDat = buildGen67Save(0x65600, 6, 18, 0x14200, 53, 0x22600, 0x34AD0)
        assertEquals(SaveGameFormat.GEN6_XY, GameSaveBridge.parseSave(saveDat, "save.dat").getOrThrow().format)

        val saveBin = buildGen67Save(0x6CC00, 7, 4, 0x01600, 14, 0x05200, 0x36600)
        assertEquals(SaveGameFormat.GEN7_USUM, GameSaveBridge.parseSave(saveBin, "backup.bin").getOrThrow().format)
        assertEquals(SaveGameFormat.GEN7_USUM, GameSaveBridge.parseSave(saveBin, "ultra_moon.sav").getOrThrow().format)
    }

    private fun buildHgssDualPartitionSave(
        slot0Blank: Boolean,
        slot0Counter: Long,
        slot1Counter: Long,
        slot0Species: Int = 152,
        slot1Species: Int = 158
    ): ByteArray {
        val core = ByteArray(0x80000) { if (slot0Blank) 0xFF.toByte() else 0x00 }
        val genSize = 0xF628
        val stoStart = 0xF700
        val stoSize = 0x12310
        val footerSize = 0x10

        fun writePartition(base: Int, counter: Long, boxSpecies: Int, bogusPriorBytes: Long) {
            for (i in base until base + genSize) core[i] = 0
            for (i in base + stoStart until base + stoStart + stoSize) core[i] = 0

            PkFileParser.writeUInt32LE(core, base + genSize - 0x14, bogusPriorBytes)
            PkFileParser.writeUInt32LE(core, base + genSize - 0x10, counter)
            PkFileParser.writeUInt32LE(core, base + genSize - 0x0C, genSize.toLong())
            PkFileParser.writeUInt32LE(core, base + genSize - 0x08, 0x20060623L)

            val stoBase = base + stoStart
            PkFileParser.writeUInt32LE(core, stoBase + stoSize - 0x14, bogusPriorBytes)
            PkFileParser.writeUInt32LE(core, stoBase + stoSize - 0x10, counter)
            PkFileParser.writeUInt32LE(core, stoBase + stoSize - 0x0C, stoSize.toLong())
            PkFileParser.writeUInt32LE(core, stoBase + stoSize - 0x08, 0x20060623L)

            core[base + 0x98 - 4] = 1
            SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(25, level = 10), 4, true)
                .copyInto(core, base + 0x98)
            SaveCryptoAndChecksums.encodeSlot(NationalDexCatalog.createPokemon(boxSpecies, level = 5), 4, false)
                .copyInto(core, stoBase)

            val gChk = SaveCryptoAndChecksums.crc16Ccitt(core, base, genSize - footerSize)
            PkFileParser.writeUInt16LE(core, base + genSize - 2, gChk)
            val sChk = SaveCryptoAndChecksums.crc16Ccitt(core, stoBase, stoSize - footerSize)
            PkFileParser.writeUInt16LE(core, stoBase + stoSize - 2, sChk)
        }

        if (!slot0Blank) {
            writePartition(0, slot0Counter, slot0Species, bogusPriorBytes = 1L)
        }
        writePartition(0x40000, slot1Counter, slot1Species, bogusPriorBytes = 99999L)
        return core
    }

    @Test
    fun `hgss 16-byte footer partition selection works with blank slot 0 and dual valid slots`() {
        val blankSlot0 = buildHgssDualPartitionSave(slot0Blank = true, slot0Counter = 0L, slot1Counter = 3L, slot1Species = 158)
        val snap1 = GameSaveBridge.parseSave(blankSlot0, "SoulSilver.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN4_HGSS, snap1.format)
        assertTrue(snap1.canWriteSafely)
        assertEquals(158, snap1.boxes[0][0].pokemon?.speciesId)

        // Slot 0 has higher 16-byte footer counter (10 > 5) even though slot 1 has larger bytes at -0x14
        val slot0Newer = buildHgssDualPartitionSave(
            slot0Blank = false,
            slot0Counter = 10L,
            slot1Counter = 5L,
            slot0Species = 152,
            slot1Species = 158
        )
        val snap0 = GameSaveBridge.parseSave(slot0Newer, "SoulSilver.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN4_HGSS, snap0.format)
        assertTrue(snap0.canWriteSafely)
        assertEquals(152, snap0.boxes[0][0].pokemon?.speciesId)
    }

    @Test
    fun `extensionless SAF filenames parse and classify without UNKNOWN`() {
        val emeraldWithRtc = buildGen3Save(frlg = false, emerald = true) + ByteArray(16) { 0x42 }
        assertEquals(SaveGameFormat.GEN3_E, GameSaveBridge.parseSave(emeraldWithRtc, "document_12345").getOrThrow().format)
        assertEquals(SaveKind.GEN3_GBA, SaveFileInspector.classify("document_12345", emeraldWithRtc))

        val hgssDsv = buildHgssDualPartitionSave(slot0Blank = true, slot0Counter = 0L, slot1Counter = 4L) +
            "|<--Snip above here to create a raw sav by excluding this DeSmuME savedata footer:|".encodeToByteArray()
        assertEquals(SaveGameFormat.GEN4_HGSS, GameSaveBridge.parseSave(hgssDsv, "content_9876").getOrThrow().format)
        assertEquals(SaveKind.GEN4_NDS, SaveFileInspector.classify("content_9876", hgssDsv))
    }

    @Test
    fun `fresh zero-party save allows box edits and depositing into party while 1-party lock remains strict`() {
        val freshSave = buildHgssDualPartitionSave(slot0Blank = true, slot0Counter = 0L, slot1Counter = 1L, slot1Species = 155)
        // Clear party to simulate pre-starter SoulSilver save and recompute general CRC16
        val gStart = 0x40000
        val genSize = 0xF628
        freshSave[gStart + 0x98 - 4] = 0
        for (i in gStart + 0x98 until gStart + 0x98 + 236) freshSave[i] = 0
        val gChk = SaveCryptoAndChecksums.crc16Ccitt(freshSave, gStart, genSize - 0x10)
        PkFileParser.writeUInt16LE(freshSave, gStart + genSize - 2, gChk)

        val preSnap = GameSaveBridge.parseSave(freshSave, "fresh_ss.sav").getOrThrow()
        assertEquals(0, preSnap.partyCount)
        assertTrue(preSnap.canWriteSafely)

        // Box withdrawal on a 0-party save should succeed cleanly
        val boxWithdraw = GameSaveBridge.applyEditsAndVerify(
            freshSave,
            "fresh_ss.sav",
            listOf(SaveEditAction.WithdrawToPkWalker(boxIndex = 0, slotIndex = 0))
        ).getOrThrow()
        assertEquals(0, boxWithdraw.updatedSnapshot.partyCount)
        assertEquals(155, boxWithdraw.withdrawnPokemon.single().speciesId)

        // Depositing a companion into Party Slot 0 on a 0-party save should succeed
        val starter = NationalDexCatalog.createPokemon(158, level = 5, otName = "ETHAN")
        val depositParty = GameSaveBridge.applyEditsAndVerify(
            freshSave,
            "fresh_ss.sav",
            listOf(SaveEditAction.DepositFromPkWalker(boxIndex = -1, slotIndex = 0, pokemon = starter))
        ).getOrThrow()
        assertEquals(1, depositParty.updatedSnapshot.partyCount)

        // Once Party has 1 playable companion, withdrawing it MUST fail!
        val withdrawLast = GameSaveBridge.applyEditsAndVerify(
            depositParty.mutatedBytes,
            "fresh_ss.sav",
            listOf(SaveEditAction.WithdrawToPkWalker(boxIndex = -1, slotIndex = 0))
        )
        assertTrue(withdrawLast.isFailure)
    }

    @Test
    fun `gen2 ignores spurious gen1 markers reads active curBox first and heals stale backup chk2`() {
        val crystal = buildGen2Save(crystal = true)
        // Put spurious 0x00, 0xFF at Gen 1 Party & CurBox offsets (inside Crystal data but safely testable on synthetic buffer)
        val gen2WithSpuriousG1 = crystal.copyOf()
        gen2WithSpuriousG1[0x2F2C] = 0x00
        gen2WithSpuriousG1[0x2F2D] = 0xFF.toByte()
        gen2WithSpuriousG1[0x30C0] = 0x00
        gen2WithSpuriousG1[0x30C1] = 0xFF.toByte()
        // Put Umbreon (#197) inside currentBoxOffset (0x2D10) while Bank 2 (0x4000) still has Gyarados (#130)
        val umbreon = SaveCryptoAndChecksums.encodeGen2Slot(NationalDexCatalog.createPokemon(197, level = 22, otName = "KRIS"), false)
        writeGen2ListForTest(gen2WithSpuriousG1, 0x2D10, 20, false, listOf(umbreon to false))
        gen2WithSpuriousG1[0x2700] = 0 // current box = 0

        // Recompute ONLY primary checksum chk1 (0x2D0D), leave backup chk2 (0x1F0D) stale/zero!
        val chk = SaveCryptoAndChecksums.sum16(gen2WithSpuriousG1, 0x2009, 0x2B82 - 0x2009 + 1)
        PkFileParser.writeUInt16LE(gen2WithSpuriousG1, 0x2D0D, chk)
        PkFileParser.writeUInt16LE(gen2WithSpuriousG1, 0x1F0D, 0)

        val snap = GameSaveBridge.parseSave(gen2WithSpuriousG1, "Crystal.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN2_CRYSTAL, snap.format)
        assertTrue(snap.canWriteSafely)
        assertEquals(197, snap.boxes[0][0].pokemon?.speciesId)

        // Writing edits restores dual checksums chk1 == chk2
        val edited = GameSaveBridge.applyEditsAndVerify(
            gen2WithSpuriousG1,
            "Crystal.sav",
            listOf(SaveEditAction.DepositFromPkWalker(1, 0, NationalDexCatalog.createPokemon(249, level = 45, otName = "KRIS")))
        ).getOrThrow()
        val chk1After = PkFileParser.readUInt16LE(edited.mutatedBytes, 0x2D0D)
        val chk2After = PkFileParser.readUInt16LE(edited.mutatedBytes, 0x1F0D)
        assertEquals(chk1After, chk2After)
    }

    @Test
    fun `gen3 brand new emerald 64kb srm and extension-agnostic trailers parse cleanly`() {
        // Fresh Emerald save where gameCode != 0/1 and 0x890..0xF2B is all zeros, trimmed to 64KB + 16B RTC trailer
        val fullEmerald = buildGen3Save(frlg = false, emerald = true)
        fullEmerald[0x900] = 0
        val chk0 = SaveCryptoAndChecksums.checkSum32Folded(fullEmerald, 0, 0xF80)
        PkFileParser.writeUInt16LE(fullEmerald, 0xFF6, chk0)

        val emerald64kSrm = fullEmerald.copyOfRange(0, 0x10000) + ByteArray(16) { 0x3C }
        val snap64k = GameSaveBridge.parseSave(emerald64kSrm, "Emerald (U).ram").getOrThrow()
        assertEquals(SaveGameFormat.GEN3_E, snap64k.format)
        assertTrue(snap64k.canWriteSafely)

        val yellowDat = buildGen1Save(yellow = true, rtcTailBytes = 48)
        assertEquals(SaveGameFormat.GEN1_YELLOW, GameSaveBridge.parseSave(yellowDat, "Yellow (USA).dat").getOrThrow().format)
    }

    @Test
    fun `nds 256kb single-partition saves for gen4 and gen5 parse cleanly`() {
        val ptFull = buildGen4Save(0xCF2C, 0xCF2C, 0x121E4, 0x14, 0xA0)
        // Put valid Platinum block in partition 0 and slice to 256 KB (0x40000)
        val pt256k = ptFull.copyOfRange(0x40000, 0x80000)
        val ptSnap = GameSaveBridge.parseSave(pt256k, "platinum_trim.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN4_PT, ptSnap.format)
        assertTrue(ptSnap.canWriteSafely)

        val bw256k = buildGen5Save(b2w2 = false).copyOfRange(0, 0x40000)
        val bwSnap = GameSaveBridge.parseSave(bw256k, "white_trim.sav").getOrThrow()
        assertEquals(SaveGameFormat.GEN5_BW, bwSnap.format)
        assertTrue(bwSnap.canWriteSafely)
    }
}
