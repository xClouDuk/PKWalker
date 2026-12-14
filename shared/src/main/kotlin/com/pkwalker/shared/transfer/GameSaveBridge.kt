package com.pkwalker.shared.transfer

import com.pkwalker.shared.model.PokemonFormat
import com.pkwalker.shared.model.WalkerPokemon
import java.security.MessageDigest
import java.util.Base64

enum class SaveGameFormat(
    val displayName: String,
    val generation: Int,
    val maxSpeciesId: Int,
    val boxCount: Int,
    val supportsParty: Boolean,
    val supportsWrite: Boolean
) {
    GEN1_RB("Gen 1: Red / Blue (.sav/.srm)", 1, 151, 12, true, true),
    GEN1_YELLOW("Gen 1: Yellow (.sav/.srm)", 1, 151, 12, true, true),
    GEN2_GS("Gen 2: Gold / Silver (.sav/.srm)", 2, 251, 14, true, true),
    GEN2_CRYSTAL("Gen 2: Crystal (.sav/.srm)", 2, 251, 14, true, true),
    GEN3_RS("Gen 3: Ruby / Sapphire (.sav/.srm)", 3, 386, 14, true, true),
    GEN3_E("Gen 3: Emerald (.sav/.srm)", 3, 386, 14, true, true),
    GEN3_FRLG("Gen 3: FireRed / LeafGreen (.sav/.srm)", 3, 386, 14, true, true),
    GEN4_DP("Gen 4: Diamond / Pearl (.sav/.dsv)", 4, 493, 18, true, true),
    GEN4_PT("Gen 4: Platinum (.sav/.dsv)", 4, 493, 18, true, true),
    GEN4_HGSS("Gen 4: HeartGold / SoulSilver (.sav/.dsv)", 4, 493, 18, true, true),
    GEN5_BW("Gen 5: Black / White (.sav/.dsv)", 5, 649, 24, true, true),
    GEN5_B2W2("Gen 5: Black 2 / White 2 (.sav/.dsv)", 5, 649, 24, true, true),
    GEN6_XY("Gen 6: X / Y (main/.dat/.bin/.sav)", 6, 721, 31, true, true),
    GEN6_ORAS("Gen 6: Omega Ruby / Alpha Sapphire (main/.dat/.bin/.sav)", 6, 721, 31, true, true),
    GEN7_SM("Gen 7: Sun / Moon (main/.dat/.bin/.sav)", 7, 807, 32, true, true),
    GEN7_USUM("Gen 7: Ultra Sun / Ultra Moon (main/.dat/.bin/.sav)", 7, 807, 32, true, true),
    PKSM_BANK("PKSM Bank (.bnk)", 7, 1025, 1, false, true)
}

data class SaveSlotEntry(
    val boxIndex: Int, // -1 = Party (slots 0..5), >= 0 = PC Box (slots 0..29)
    val slotIndex: Int,
    val pokemon: WalkerPokemon?,
    val isEgg: Boolean = false
) {
    val isParty: Boolean get() = boxIndex < 0
    val isPlayablePartyMember: Boolean get() = pokemon != null && !isEgg
}

data class ParsedSaveSnapshot(
    val fileName: String,
    val format: SaveGameFormat,
    val sha256: String,
    val byteSize: Int,
    val boxCount: Int,
    val checksumsValid: Boolean,
    val checksumSummary: String,
    val party: List<SaveSlotEntry>,
    val boxes: List<List<SaveSlotEntry>>,
    val boxNames: List<String> = emptyList()
) {
    val canWriteSafely: Boolean get() = format.supportsWrite && checksumsValid
    val partyCount: Int get() = party.count { it.pokemon != null }
    val playablePartyCount: Int get() = party.count { it.isPlayablePartyMember }
    val totalStoredCount: Int get() = boxes.sumOf { box -> box.count { it.pokemon != null } }
}

sealed class SaveEditAction {
    data class WithdrawToPkWalker(
        val boxIndex: Int, // -1 = Party
        val slotIndex: Int
    ) : SaveEditAction()

    data class DepositFromPkWalker(
        val boxIndex: Int, // -1 = Party
        val slotIndex: Int,
        val pokemon: WalkerPokemon
    ) : SaveEditAction()

    data class SwapWithPkWalker(
        val boxIndex: Int, // -1 = Party
        val slotIndex: Int,
        val incomingPokemon: WalkerPokemon
    ) : SaveEditAction()
}

data class AppliedSaveResult(
    val mutatedBytes: ByteArray,
    val updatedSnapshot: ParsedSaveSnapshot,
    val withdrawnPokemon: List<WalkerPokemon>,
    val depositedPokemonIds: Set<String>
)

/**
 * Binary reader/writer and strict integrity verifier for Gen 3–7 mainline game saves
 * and PKSM `.bnk` containers. Never returns writable status if any pre-flight checksum fails,
 * and re-parses every mutated buffer in-memory before returning it for disk write.
 */
object GameSaveBridge {

    private const val GEN3_SECTOR_SIZE = 0x1000
    private const val GEN3_SECTOR_USED = 0xF80
    private const val GEN3_SECTOR_COUNT = 14
    private const val GEN3_SLOT_SIZE = GEN3_SECTOR_COUNT * GEN3_SECTOR_SIZE // 0xE000
    private const val GEN3_SIGNATURE = 0x08012025L

    private const val GEN4_PARTITION_SIZE = 0x40000
    private const val GEN4_MAGIC_INTL = 0x20060623L
    private const val GEN4_MAGIC_KOR = 0x20070903L

    private const val SIZE_G5_BW = 0x24000
    private const val SIZE_G5_B2W2 = 0x26000

    private const val SIZE_G6_XY = 0x65600
    private const val SIZE_G6_ORAS = 0x76000
    private const val SIZE_G7_SM = 0x6BE00
    private const val SIZE_G7_USUM = 0x6CC00
    private const val BEEF_MAGIC = 0x42454546L

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun parseSave(rawBytes: ByteArray, fileName: String = "save.sav"): Result<ParsedSaveSnapshot> = runCatching {
        if (PksmBankParser.isPksmBank(rawBytes)) {
            return@runCatching parsePksmBank(rawBytes, fileName)
        }

        val coreBytes = extractCoreSaveBytes(rawBytes, fileName)
        val sha = sha256Hex(rawBytes)

        // Gen 1 / Gen 2 GB & GBC (32 KB core + optional RTC footer)
        if (coreBytes.size == 0x8000) {
            val g1 = detectAndParseGen1(coreBytes, rawBytes.size, fileName, sha)
            val g2 = detectAndParseGen2(coreBytes, rawBytes.size, fileName, sha)
            val best = listOfNotNull(g1, g2).firstOrNull { it.checksumsValid } ?: g1 ?: g2
            best?.let { return@runCatching it }
        }

        // Gen 3 GBA (128 KB or 64 KB core + optional RTC footer)
        if (coreBytes.size == 0x20000 || coreBytes.size == 0x10000) {
            parseGen3(coreBytes, rawBytes.size, fileName, sha)?.let { return@runCatching it }
        }

        // Gen 4 / Gen 5 NDS (512 KB or 256 KB core + optional .dsv/emulator footer)
        if (coreBytes.size == 0x80000 || coreBytes.size == 0x40000) {
            val g4 = detectAndParseGen4(coreBytes, rawBytes.size, fileName, sha)
            val g5 = detectAndParseGen5(coreBytes, rawBytes.size, fileName, sha)
            val best = listOfNotNull(g4, g5).firstOrNull { it.checksumsValid } ?: g4 ?: g5
            best?.let { return@runCatching it }
        }

        // Gen 6 / Gen 7 3DS decrypted (`main`, `.dat`, `.bin`, `.sav`)
        when (coreBytes.size) {
            SIZE_G6_XY -> parseGen67(coreBytes, SaveGameFormat.GEN6_XY, fileName, sha)?.let { return@runCatching it }
            SIZE_G6_ORAS -> parseGen67(coreBytes, SaveGameFormat.GEN6_ORAS, fileName, sha)?.let { return@runCatching it }
            SIZE_G7_SM -> parseGen67(coreBytes, SaveGameFormat.GEN7_SM, fileName, sha)?.let { return@runCatching it }
            SIZE_G7_USUM -> parseGen67(coreBytes, SaveGameFormat.GEN7_USUM, fileName, sha)?.let { return@runCatching it }
        }

        error(
            "Unsupported or unrecognized save format (${rawBytes.size} bytes). " +
                "Supported: GB/GBC (.sav/.srm), GBA (.sav/.srm), DS (.sav/.dsv), 3DS (main/.dat/.bin/.sav), and PKSM (.bnk)."
        )
    }

    fun applyEditsAndVerify(
        originalBytes: ByteArray,
        fileName: String,
        actions: List<SaveEditAction>
    ): Result<AppliedSaveResult> = runCatching {
        require(actions.isNotEmpty()) { "No staged Save-Sync actions to apply." }
        val preSnapshot = parseSave(originalBytes, fileName).getOrThrow()
        require(preSnapshot.canWriteSafely) {
            "Save integrity check failed (${preSnapshot.checksumSummary}). Opening in read-only mode to protect your save."
        }

        // Pre-validate every action cleanly and simulate final Party state so the game can NEVER be left unusable!
        val withdrawnMons = mutableListOf<WalkerPokemon>()
        val depositedIds = mutableSetOf<String>()

        var simPartyCount = preSnapshot.partyCount
        var simPlayablePartyCount = preSnapshot.playablePartyCount
        var totalDelta = 0
        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        val targetSlot = preSnapshot.party.getOrNull(action.slotIndex)
                        if (targetSlot?.pokemon != null) {
                            simPartyCount--
                            if (!targetSlot.isEgg) simPlayablePartyCount--
                        }
                    }
                    totalDelta--
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    require(action.pokemon.speciesId in 1..preSnapshot.format.maxSpeciesId) {
                        "${action.pokemon.speciesName} (#${action.pokemon.speciesId}) exceeds ${preSnapshot.format.displayName}'s Dex limit (#${preSnapshot.format.maxSpeciesId})."
                    }
                    if (action.boxIndex < 0) {
                        val existing = preSnapshot.party.getOrNull(action.slotIndex)
                        if (existing?.pokemon == null) {
                            simPartyCount++
                            simPlayablePartyCount++
                        } else if (existing.isEgg) {
                            simPlayablePartyCount++
                        }
                    }
                    totalDelta++
                    depositedIds += action.pokemon.id
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    require(action.incomingPokemon.speciesId in 1..preSnapshot.format.maxSpeciesId) {
                        "${action.incomingPokemon.speciesName} (#${action.incomingPokemon.speciesId}) exceeds ${preSnapshot.format.displayName}'s Dex limit (#${preSnapshot.format.maxSpeciesId})."
                    }
                    if (action.boxIndex < 0) {
                        val existing = preSnapshot.party.getOrNull(action.slotIndex)
                        if (existing?.isEgg == true) simPlayablePartyCount++
                    }
                    depositedIds += action.incomingPokemon.id
                }
            }
        }
        if (preSnapshot.format.supportsParty) {
            val minPartyCount = if (preSnapshot.partyCount >= 1) 1 else 0
            require(simPartyCount in minPartyCount..6) {
                "Your in-game Party must always contain $minPartyCount–6 companions (transfer would leave $simPartyCount)."
            }
            if (preSnapshot.playablePartyCount >= 1) {
                require(simPlayablePartyCount >= 1) {
                    "Cannot withdraw all hatched/playable companions from your Party — leaving 0 playable companions (or only Eggs) would softlock your save."
                }
            }
        }
        val expectedCountDelta = totalDelta

        val mutated = originalBytes.copyOf()
        when (preSnapshot.format) {
            SaveGameFormat.PKSM_BANK -> applyToPksmBank(mutated, actions, withdrawnMons)
            SaveGameFormat.GEN1_RB, SaveGameFormat.GEN1_YELLOW ->
                applyToGen1(mutated, preSnapshot.format, actions, withdrawnMons)
            SaveGameFormat.GEN2_GS, SaveGameFormat.GEN2_CRYSTAL ->
                applyToGen2(mutated, preSnapshot.format, actions, withdrawnMons)
            SaveGameFormat.GEN3_RS, SaveGameFormat.GEN3_E, SaveGameFormat.GEN3_FRLG ->
                applyToGen3(mutated, preSnapshot.format, actions, withdrawnMons)
            SaveGameFormat.GEN4_DP, SaveGameFormat.GEN4_PT, SaveGameFormat.GEN4_HGSS ->
                applyToGen4(mutated, preSnapshot.format, actions, withdrawnMons)
            SaveGameFormat.GEN5_BW, SaveGameFormat.GEN5_B2W2 ->
                applyToGen5(mutated, preSnapshot.format, actions, withdrawnMons)
            SaveGameFormat.GEN6_XY, SaveGameFormat.GEN6_ORAS, SaveGameFormat.GEN7_SM, SaveGameFormat.GEN7_USUM ->
                applyToGen67(mutated, preSnapshot.format, actions, withdrawnMons)
        }

        // Strict round-trip verification before returning
        check(mutated.size == originalBytes.size) {
            "Internal safety abort: output byte size (${mutated.size}) != original (${originalBytes.size})."
        }
        val postSnapshot = parseSave(mutated, fileName).getOrThrow()
        check(postSnapshot.checksumsValid) {
            "Post-write checksum verification failed (${postSnapshot.checksumSummary}). Aborting write!"
        }
        if (preSnapshot.format.supportsParty) {
            val minPartyCount = if (preSnapshot.partyCount >= 1) 1 else 0
            check(postSnapshot.partyCount in minPartyCount..6) {
                "Post-write Party safety check failed (partyCount=${postSnapshot.partyCount})."
            }
            if (preSnapshot.playablePartyCount >= 1) {
                check(postSnapshot.playablePartyCount >= 1) {
                    "Post-write Party safety check failed (0 playable companions left in Party)."
                }
            }
        }
        val preTotal = preSnapshot.partyCount + preSnapshot.totalStoredCount
        val postTotal = postSnapshot.partyCount + postSnapshot.totalStoredCount
        check(postTotal == preTotal + expectedCountDelta) {
            "Post-write companion count check failed (expected ${preTotal + expectedCountDelta}, got $postTotal)."
        }

        AppliedSaveResult(
            mutatedBytes = mutated,
            updatedSnapshot = postSnapshot,
            withdrawnPokemon = withdrawnMons,
            depositedPokemonIds = depositedIds
        )
    }

    private fun extractCoreSaveBytes(rawBytes: ByteArray, fileName: String): ByteArray {
        return when (rawBytes.size) {
            in 0x8001..0x8080 -> rawBytes.copyOfRange(0, 0x8000)
            in 0x10001..0x10080 -> rawBytes.copyOfRange(0, 0x10000)
            in 0x20001..0x20080 -> rawBytes.copyOfRange(0, 0x20000)
            in 0x40001..0x40200 -> rawBytes.copyOfRange(0, 0x40000)
            in 0x80001..0x80200 -> rawBytes.copyOfRange(0, 0x80000)
            else -> {
                if (rawBytes.size > 0x80000 &&
                    rawBytes.copyOfRange(0x80000, rawBytes.size).decodeToString().contains("Snip above here")
                ) {
                    rawBytes.copyOfRange(0, 0x80000)
                } else {
                    rawBytes
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // PKSM Bank (.bnk)
    // -------------------------------------------------------------------------

    private fun parsePksmBank(bytes: ByteArray, fileName: String): ParsedSaveSnapshot {
        val headerSize = 16
        val slotSize = 264
        val declaredBoxes = if (bytes.size >= 16) PkFileParser.readUInt32LE(bytes, 12).toInt().coerceAtLeast(1) else 1
        val maxFitBoxes = ((bytes.size - headerSize) / (30 * slotSize)).coerceAtLeast(1)
        val boxCount = minOf(declaredBoxes, maxFitBoxes)

        val boxes = (0 until boxCount).map { boxIdx ->
            (0 until 30).map { slotIdx ->
                val offset = headerSize + (boxIdx * 30 + slotIdx) * slotSize
                val payload = bytes.copyOfRange(offset + 4, offset + slotSize)
                val species = PkFileParser.readUInt16LE(payload, 0x08)
                val mon = if (species in 1..1025) {
                    PkFileParser.parse(payload, "0000.pk7", "PKSM Bank ($fileName)")
                        .copy(originFormat = PokemonFormat.PKSM_BNK)
                } else {
                    null
                }
                SaveSlotEntry(boxIdx, slotIdx, mon)
            }
        }
        return ParsedSaveSnapshot(
            fileName = fileName,
            format = SaveGameFormat.PKSM_BANK,
            sha256 = sha256Hex(bytes),
            byteSize = bytes.size,
            boxCount = boxCount,
            checksumsValid = bytes.size >= headerSize + boxCount * 30 * slotSize,
            checksumSummary = "PKSMBANK header verified ($boxCount boxes)",
            party = emptyList(),
            boxes = boxes,
            boxNames = (1..boxCount).map { "Bank Box $it" }
        )
    }

    private fun applyToPksmBank(
        bytes: ByteArray,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val headerSize = 16
        val slotSize = 264
        actions.forEach { action ->
            val (boxIdx, slotIdx, incoming) = when (action) {
                is SaveEditAction.WithdrawToPkWalker -> Triple(action.boxIndex, action.slotIndex, null)
                is SaveEditAction.DepositFromPkWalker -> Triple(action.boxIndex, action.slotIndex, action.pokemon)
                is SaveEditAction.SwapWithPkWalker -> Triple(action.boxIndex, action.slotIndex, action.incomingPokemon)
            }
            require(boxIdx >= 0 && slotIdx in 0..29) { "Invalid bank slot." }
            val offset = headerSize + (boxIdx * 30 + slotIdx) * slotSize
            require(offset + slotSize <= bytes.size) { "Bank slot out of bounds." }

            if (action is SaveEditAction.WithdrawToPkWalker || action is SaveEditAction.SwapWithPkWalker) {
                val prevPayload = bytes.copyOfRange(offset + 4, offset + slotSize)
                if (PkFileParser.readUInt16LE(prevPayload, 0x08) in 1..1025) {
                    withdrawnOut += PkFileParser.parse(prevPayload, "0000.pk7", "PKSM Bank")
                        .copy(originFormat = PokemonFormat.PKSM_BNK)
                }
            }
            if (incoming == null) {
                for (i in offset until offset + slotSize) bytes[i] = 0
            } else {
                val payload = PkFileParser.export(incoming, forcePk7 = true)
                PkFileParser.writeUInt32LE(bytes, offset, incoming.generation.toLong())
                payload.copyInto(bytes, offset + 4, 0, payload.size.coerceAtMost(260))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Generation 3 (Ruby / Sapphire / Emerald / FireRed / LeafGreen)
    // -------------------------------------------------------------------------

    private data class Gen3SlotInfo(
        val slotStart: Int,
        val sectorOffsets: IntArray, // sector id 0..13 -> byte offset in bytes
        val allChecksumsValid: Boolean,
        val saveCounter: Long
    )

    private fun inspectGen3Slot(bytes: ByteArray, slotIndex: Int): Gen3SlotInfo? {
        val slotStart = slotIndex * GEN3_SLOT_SIZE
        if (slotStart + GEN3_SLOT_SIZE > bytes.size) return null
        val sectorOffsets = IntArray(GEN3_SECTOR_COUNT) { -1 }
        var allValid = true
        var sector0Counter = 0L

        for (i in 0 until GEN3_SECTOR_COUNT) {
            val ofs = slotStart + i * GEN3_SECTOR_SIZE
            val id = PkFileParser.readUInt16LE(bytes, ofs + 0xFF4)
            val chk = PkFileParser.readUInt16LE(bytes, ofs + 0xFF6)
            val sig = PkFileParser.readUInt32LE(bytes, ofs + 0xFF8)
            if (sig != GEN3_SIGNATURE || id !in 0 until GEN3_SECTOR_COUNT || sectorOffsets[id] != -1) {
                return null
            }
            sectorOffsets[id] = ofs
            val actualChk = SaveCryptoAndChecksums.checkSum32Folded(bytes, ofs, GEN3_SECTOR_USED)
            if (actualChk != chk) allValid = false
            if (id == 0) sector0Counter = PkFileParser.readUInt32LE(bytes, ofs + 0xFFC)
        }
        return Gen3SlotInfo(slotStart, sectorOffsets, allValid, sector0Counter)
    }

    private fun chooseActiveGen3Slot(bytes: ByteArray): Gen3SlotInfo? {
        val s0 = inspectGen3Slot(bytes, 0)
        val s1 = if (bytes.size >= GEN3_SLOT_SIZE * 2) inspectGen3Slot(bytes, 1) else null
        return when {
            s0 != null && s1 != null -> {
                when {
                    s0.allChecksumsValid && !s1.allChecksumsValid -> s0
                    s1.allChecksumsValid && !s0.allChecksumsValid -> s1
                    compareGen4Counters(s0.saveCounter, s1.saveCounter) == 1 -> s1
                    else -> s0
                }
            }
            s0 != null -> s0
            s1 != null -> s1
            else -> null
        }
    }

    private fun detectGen3Format(sector0Data: ByteArray, sector0Offset: Int): SaveGameFormat {
        val gameCode = PkFileParser.readUInt32LE(sector0Data, sector0Offset + 0xAC)
        return when (gameCode) {
            1L -> SaveGameFormat.GEN3_FRLG
            0L -> SaveGameFormat.GEN3_RS
            else -> SaveGameFormat.GEN3_E
        }
    }

    private fun parseGen3(bytes: ByteArray, originalSize: Int, fileName: String, sha: String): ParsedSaveSnapshot? {
        val active = chooseActiveGen3Slot(bytes) ?: return null
        val sec0 = active.sectorOffsets[0]
        val format = detectGen3Format(bytes, sec0)

        val large = ByteArray(4 * GEN3_SECTOR_USED)
        for (id in 1..4) {
            bytes.copyInto(large, (id - 1) * GEN3_SECTOR_USED, active.sectorOffsets[id], active.sectorOffsets[id] + GEN3_SECTOR_USED)
        }
        val storage = ByteArray(9 * GEN3_SECTOR_USED)
        for (id in 5..13) {
            bytes.copyInto(storage, (id - 5) * GEN3_SECTOR_USED, active.sectorOffsets[id], active.sectorOffsets[id] + GEN3_SECTOR_USED)
        }

        val partyCountOfs = if (format == SaveGameFormat.GEN3_FRLG) 0x034 else 0x234
        val partyStartOfs = partyCountOfs + 4
        val rawPartyCount = (large[partyCountOfs].toInt() and 0xFF).coerceIn(0, 6)
        val party = (0 until 6).map { slot ->
            val ofs = partyStartOfs + slot * 100
            val mon = if (slot < rawPartyCount) {
                SaveCryptoAndChecksums.decodeSlot(
                    encryptedSlot = large.copyOfRange(ofs, ofs + 100),
                    gen = 3,
                    isParty = true,
                    sourceLabel = "${format.displayName} Party"
                )
            } else {
                null
            }
            SaveSlotEntry(-1, slot, mon, isEgg = isBit30EggPresent(mon))
        }

        val boxes = (0 until 14).map { box ->
            (0 until 30).map { slot ->
                val ofs = 4 + (box * 30 + slot) * 80
                val rawSlot = storage.copyOfRange(ofs, ofs + 80)
                val mon = if (!SaveCryptoAndChecksums.isSlotAllZero(storage, ofs, 80)) {
                    SaveCryptoAndChecksums.decodeSlot(rawSlot, 3, isParty = false, sourceLabel = "${format.displayName} Box ${box + 1}")
                } else {
                    null
                }
                SaveSlotEntry(box, slot, mon)
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = format,
            sha256 = sha,
            byteSize = originalSize,
            boxCount = 14,
            checksumsValid = active.allChecksumsValid,
            checksumSummary = if (active.allChecksumsValid) "All 14 active Gen 3 sectors valid" else "Gen 3 sector checksum mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..14).map { "Box $it" }
        )
    }

    private fun applyToGen3(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val active = chooseActiveGen3Slot(bytes) ?: error("Could not locate valid active Gen 3 save slot.")
        val large = ByteArray(4 * GEN3_SECTOR_USED)
        for (id in 1..4) {
            bytes.copyInto(large, (id - 1) * GEN3_SECTOR_USED, active.sectorOffsets[id], active.sectorOffsets[id] + GEN3_SECTOR_USED)
        }
        val storage = ByteArray(9 * GEN3_SECTOR_USED)
        for (id in 5..13) {
            bytes.copyInto(storage, (id - 5) * GEN3_SECTOR_USED, active.sectorOffsets[id], active.sectorOffsets[id] + GEN3_SECTOR_USED)
        }

        val partyCountOfs = if (format == SaveGameFormat.GEN3_FRLG) 0x034 else 0x234
        val partyStartOfs = partyCountOfs + 4
        var partyCount = (large[partyCountOfs].toInt() and 0xFF).coerceIn(0, 6)
        val partySlots = MutableList<ByteArray?>(6) { slot ->
            if (slot < partyCount) large.copyOfRange(partyStartOfs + slot * 100, partyStartOfs + (slot + 1) * 100) else null
        }

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        val raw = partySlots.getOrNull(action.slotIndex)
                        if (raw != null) {
                            SaveCryptoAndChecksums.decodeSlot(raw, 3, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                            partySlots[action.slotIndex] = null
                        }
                    } else {
                        val ofs = 4 + (action.boxIndex * 30 + action.slotIndex) * 80
                        val raw = storage.copyOfRange(ofs, ofs + 80)
                        SaveCryptoAndChecksums.decodeSlot(raw, 3, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        for (i in ofs until ofs + 80) storage[i] = 0
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.pokemon, 3, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots[action.slotIndex] = enc
                    } else {
                        val ofs = 4 + (action.boxIndex * 30 + action.slotIndex) * 80
                        enc.copyInto(storage, ofs, 0, 80)
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.incomingPokemon, 3, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        val prev = partySlots.getOrNull(action.slotIndex)
                        if (prev != null) {
                            SaveCryptoAndChecksums.decodeSlot(prev, 3, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                        }
                        partySlots[action.slotIndex] = enc
                    } else {
                        val ofs = 4 + (action.boxIndex * 30 + action.slotIndex) * 80
                        val prev = storage.copyOfRange(ofs, ofs + 80)
                        SaveCryptoAndChecksums.decodeSlot(prev, 3, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        enc.copyInto(storage, ofs, 0, 80)
                    }
                }
            }
        }

        // Compact Party contiguously
        val compacted = partySlots.filterNotNull().take(6)
        partyCount = compacted.size
        large[partyCountOfs] = partyCount.toByte()
        for (i in 0 until 6) {
            val ofs = partyStartOfs + i * 100
            if (i < compacted.size) {
                compacted[i].copyInto(large, ofs, 0, 100)
            } else {
                for (b in ofs until ofs + 100) large[b] = 0
            }
        }

        for (id in 1..4) {
            large.copyInto(bytes, active.sectorOffsets[id], (id - 1) * GEN3_SECTOR_USED, id * GEN3_SECTOR_USED)
        }
        for (id in 5..13) {
            storage.copyInto(bytes, active.sectorOffsets[id], (id - 5) * GEN3_SECTOR_USED, (id - 4) * GEN3_SECTOR_USED)
        }
        for (id in 0 until GEN3_SECTOR_COUNT) {
            val ofs = active.sectorOffsets[id]
            val chk = SaveCryptoAndChecksums.checkSum32Folded(bytes, ofs, GEN3_SECTOR_USED)
            PkFileParser.writeUInt16LE(bytes, ofs + 0xFF6, chk)
        }
    }

    // -------------------------------------------------------------------------
    // Generation 4 (DP / Pt / HGSS)
    // -------------------------------------------------------------------------

    private data class Gen4Layout(
        val format: SaveGameFormat,
        val generalSize: Int,
        val storageStart: Int,
        val storageSize: Int,
        val footerSize: Int,
        val partyOffset: Int,
        val boxStart: Int,
        val boxStride: Int
    )

    private val GEN4_LAYOUTS = listOf(
        Gen4Layout(SaveGameFormat.GEN4_HGSS, 0xF628, 0xF700, 0x12310, 0x10, 0x98, 0, 0x1000),
        Gen4Layout(SaveGameFormat.GEN4_PT, 0xCF2C, 0xCF2C, 0x121E4, 0x14, 0xA0, 4, 30 * 136),
        Gen4Layout(SaveGameFormat.GEN4_DP, 0xC100, 0xC100, 0x121E0, 0x14, 0x98, 4, 30 * 136)
    )

    private fun isValidGen4General(bytes: ByteArray, offset: Int, generalSize: Int): Boolean {
        return isValidGen4BlockFooter(bytes, offset, generalSize)
    }

    private fun isValidGen4BlockFooter(bytes: ByteArray, offset: Int, blockSize: Int): Boolean {
        if (offset + blockSize > bytes.size) return false
        val sizeField = PkFileParser.readUInt32LE(bytes, offset + blockSize - 0x0C)
        val sdkMagic = PkFileParser.readUInt32LE(bytes, offset + blockSize - 0x08)
        return sizeField == blockSize.toLong() && (sdkMagic == GEN4_MAGIC_INTL || sdkMagic == GEN4_MAGIC_KOR)
    }

    private fun compareGen4Counters(c1: Long, c2: Long): Int {
        if (c1 == 0xFFFFFFFFL && c2 != 0xFFFFFFFEL) return 1
        if (c2 == 0xFFFFFFFFL && c1 != 0xFFFFFFFEL) return 0
        return if (c2 > c1) 1 else 0
    }

    private fun chooseGen4Partition(bytes: ByteArray, baseOffset: Int, blockSize: Int, footerSize: Int): Int {
        if (bytes.size < GEN4_PARTITION_SIZE * 2) return 0
        val valid0 = isValidGen4BlockFooter(bytes, baseOffset, blockSize) &&
            isGen4BlockChecksumValid(bytes, baseOffset, blockSize, footerSize)
        val valid1 = isValidGen4BlockFooter(bytes, baseOffset + GEN4_PARTITION_SIZE, blockSize) &&
            isGen4BlockChecksumValid(bytes, baseOffset + GEN4_PARTITION_SIZE, blockSize, footerSize)
        if (valid0 && !valid1) return 0
        if (valid1 && !valid0) return 1

        if (footerSize == 0x10) {
            val c1 = PkFileParser.readUInt32LE(bytes, baseOffset + blockSize - 0x10)
            val c2 = PkFileParser.readUInt32LE(bytes, baseOffset + GEN4_PARTITION_SIZE + blockSize - 0x10)
            return compareGen4Counters(c1, c2)
        }
        val f1 = baseOffset + blockSize - 0x14
        val f2 = f1 + GEN4_PARTITION_SIZE
        val maj1 = PkFileParser.readUInt32LE(bytes, f1)
        val maj2 = PkFileParser.readUInt32LE(bytes, f2)
        if (maj1 != maj2) return compareGen4Counters(maj1, maj2)
        val min1 = PkFileParser.readUInt32LE(bytes, f1 + 4)
        val min2 = PkFileParser.readUInt32LE(bytes, f2 + 4)
        return compareGen4Counters(min1, min2)
    }

    private fun isGen4BlockChecksumValid(bytes: ByteArray, start: Int, size: Int, footerSize: Int): Boolean {
        val calc = SaveCryptoAndChecksums.crc16Ccitt(bytes, start, size - footerSize)
        val stored = PkFileParser.readUInt16LE(bytes, start + size - 2)
        return calc == stored
    }

    private fun detectAndParseGen4(bytes: ByteArray, originalSize: Int, fileName: String, sha: String): ParsedSaveSnapshot? {
        val layout = GEN4_LAYOUTS.firstOrNull { l ->
            isValidGen4General(bytes, GEN4_PARTITION_SIZE, l.generalSize) ||
                isValidGen4General(bytes, 0, l.generalSize)
        } ?: return null

        val gPos = chooseGen4Partition(bytes, 0, layout.generalSize, layout.footerSize)
        val sPos = chooseGen4Partition(bytes, layout.storageStart, layout.storageSize, layout.footerSize)
        val gStart = gPos * GEN4_PARTITION_SIZE
        val sStart = sPos * GEN4_PARTITION_SIZE + layout.storageStart

        val gValid = isGen4BlockChecksumValid(bytes, gStart, layout.generalSize, layout.footerSize)
        val sValid = isGen4BlockChecksumValid(bytes, sStart, layout.storageSize, layout.footerSize)
        val allValid = gValid && sValid

        val partyCount = (bytes[gStart + layout.partyOffset - 4].toInt() and 0xFF).coerceIn(0, 6)
        val party = (0 until 6).map { slot ->
            val ofs = gStart + layout.partyOffset + slot * 236
            val mon = if (slot < partyCount) {
                SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 236), 4, isParty = true, "${layout.format.displayName} Party")
            } else {
                null
            }
            SaveSlotEntry(-1, slot, mon, isEgg = isBit30EggPresent(mon))
        }

        val boxes = (0 until 18).map { box ->
            (0 until 30).map { slot ->
                val ofs = sStart + layout.boxStart + box * layout.boxStride + slot * 136
                val mon = if (!SaveCryptoAndChecksums.isSlotAllZero(bytes, ofs, 136)) {
                    SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 4, isParty = false, "${layout.format.displayName} Box ${box + 1}")
                } else {
                    null
                }
                SaveSlotEntry(box, slot, mon)
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = layout.format,
            sha256 = sha,
            byteSize = originalSize,
            boxCount = 18,
            checksumsValid = allValid,
            checksumSummary = if (allValid) "Gen 4 General & Storage CRC16-CCITT valid" else "Gen 4 CRC16 mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..18).map { "Box $it" }
        )
    }

    private fun applyToGen4(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val layout = GEN4_LAYOUTS.first { it.format == format }
        val gStart = chooseGen4Partition(bytes, 0, layout.generalSize, layout.footerSize) * GEN4_PARTITION_SIZE
        val sStart = chooseGen4Partition(bytes, layout.storageStart, layout.storageSize, layout.footerSize) * GEN4_PARTITION_SIZE + layout.storageStart

        var partyCount = (bytes[gStart + layout.partyOffset - 4].toInt() and 0xFF).coerceIn(0, 6)
        val partySlots = MutableList<ByteArray?>(6) { slot ->
            if (slot < partyCount) {
                val ofs = gStart + layout.partyOffset + slot * 236
                bytes.copyOfRange(ofs, ofs + 236)
            } else {
                null
            }
        }

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { raw ->
                            SaveCryptoAndChecksums.decodeSlot(raw, 4, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                            partySlots[action.slotIndex] = null
                        }
                    } else {
                        val ofs = sStart + layout.boxStart + action.boxIndex * layout.boxStride + action.slotIndex * 136
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 4, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        for (i in ofs until ofs + 136) bytes[i] = 0
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.pokemon, 4, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots[action.slotIndex] = enc
                    } else {
                        val ofs = sStart + layout.boxStart + action.boxIndex * layout.boxStride + action.slotIndex * 136
                        enc.copyInto(bytes, ofs, 0, 136)
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.incomingPokemon, 4, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { prev ->
                            SaveCryptoAndChecksums.decodeSlot(prev, 4, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                        }
                        partySlots[action.slotIndex] = enc
                    } else {
                        val ofs = sStart + layout.boxStart + action.boxIndex * layout.boxStride + action.slotIndex * 136
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 4, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        enc.copyInto(bytes, ofs, 0, 136)
                    }
                }
            }
        }

        val compacted = partySlots.filterNotNull().take(6)
        bytes[gStart + layout.partyOffset - 4] = compacted.size.toByte()
        for (i in 0 until 6) {
            val ofs = gStart + layout.partyOffset + i * 236
            if (i < compacted.size) {
                compacted[i].copyInto(bytes, ofs, 0, 236)
            } else {
                for (b in ofs until ofs + 236) bytes[b] = 0
            }
        }

        val gChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, gStart, layout.generalSize - layout.footerSize)
        PkFileParser.writeUInt16LE(bytes, gStart + layout.generalSize - 2, gChk)
        val sChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, sStart, layout.storageSize - layout.footerSize)
        PkFileParser.writeUInt16LE(bytes, sStart + layout.storageSize - 2, sChk)
    }

    // -------------------------------------------------------------------------
    // Generation 5 (BW / B2W2)
    // -------------------------------------------------------------------------

    private data class Gen5Layout(
        val format: SaveGameFormat,
        val footerOffset: Int,
        val footerLength: Int,
        val footerChkOffset: Int
    )

    private val GEN5_B2W2 = Gen5Layout(SaveGameFormat.GEN5_B2W2, SIZE_G5_B2W2 - 0x100, 0x94, SIZE_G5_B2W2 - 0x100 + 0xA2)
    private val GEN5_BW = Gen5Layout(SaveGameFormat.GEN5_BW, SIZE_G5_BW - 0x100, 0x8C, SIZE_G5_BW - 0x100 + 0x9A)

    private fun validateGen5Checksums(bytes: ByteArray, l: Gen5Layout): Boolean {
        val footerChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, l.footerOffset, l.footerLength)
        if (footerChk != PkFileParser.readUInt16LE(bytes, l.footerChkOffset)) return false
        for (b in 0 until 24) {
            val ofs = 0x0400 + b * 0x1000
            val calc = SaveCryptoAndChecksums.crc16Ccitt(bytes, ofs, 0x0FF0)
            if (calc != PkFileParser.readUInt16LE(bytes, ofs + 0x0FF2)) return false
            if (calc != PkFileParser.readUInt16LE(bytes, l.footerOffset + 2 + b * 2)) return false
        }
        val partyCalc = SaveCryptoAndChecksums.crc16Ccitt(bytes, 0x18E00, 0x0534)
        if (partyCalc != PkFileParser.readUInt16LE(bytes, 0x19336)) return false
        if (partyCalc != PkFileParser.readUInt16LE(bytes, l.footerOffset + 0x34)) return false
        return true
    }

    private fun detectAndParseGen5(bytes: ByteArray, originalSize: Int, fileName: String, sha: String): ParsedSaveSnapshot? {
        val b2FooterOk = SaveCryptoAndChecksums.crc16Ccitt(bytes, GEN5_B2W2.footerOffset, GEN5_B2W2.footerLength) ==
            PkFileParser.readUInt16LE(bytes, GEN5_B2W2.footerChkOffset)
        val bwFooterOk = SaveCryptoAndChecksums.crc16Ccitt(bytes, GEN5_BW.footerOffset, GEN5_BW.footerLength) ==
            PkFileParser.readUInt16LE(bytes, GEN5_BW.footerChkOffset)

        val layout = when {
            b2FooterOk -> GEN5_B2W2
            bwFooterOk -> GEN5_BW
            else -> return null
        }

        val allValid = validateGen5Checksums(bytes, layout)
        val partyCount = (bytes[0x18E04].toInt() and 0xFF).coerceIn(0, 6)
        val party = (0 until 6).map { slot ->
            val ofs = 0x18E08 + slot * 220
            val mon = if (slot < partyCount) {
                SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 220), 5, true, "${layout.format.displayName} Party")
            } else {
                null
            }
            SaveSlotEntry(-1, slot, mon, isEgg = isBit30EggPresent(mon))
        }

        val boxes = (0 until 24).map { box ->
            (0 until 30).map { slot ->
                val ofs = 0x0400 + box * 0x1000 + slot * 136
                val mon = if (!SaveCryptoAndChecksums.isSlotAllZero(bytes, ofs, 136)) {
                    SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 5, false, "${layout.format.displayName} Box ${box + 1}")
                } else {
                    null
                }
                SaveSlotEntry(box, slot, mon)
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = layout.format,
            sha256 = sha,
            byteSize = originalSize,
            boxCount = 24,
            checksumsValid = allValid,
            checksumSummary = if (allValid) "All 24 Box + Party + Footer CRC16s valid" else "Gen 5 block checksum mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..24).map { "Box $it" }
        )
    }

    private fun applyToGen5(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val layout = if (format == SaveGameFormat.GEN5_B2W2) GEN5_B2W2 else GEN5_BW
        var partyCount = (bytes[0x18E04].toInt() and 0xFF).coerceIn(0, 6)
        val partySlots = MutableList<ByteArray?>(6) { slot ->
            if (slot < partyCount) bytes.copyOfRange(0x18E08 + slot * 220, 0x18E08 + (slot + 1) * 220) else null
        }

        val dirtyBoxes = mutableSetOf<Int>()
        var partyDirty = false

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { raw ->
                            SaveCryptoAndChecksums.decodeSlot(raw, 5, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                            partySlots[action.slotIndex] = null
                            partyDirty = true
                        }
                    } else {
                        val ofs = 0x0400 + action.boxIndex * 0x1000 + action.slotIndex * 136
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 5, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        for (i in ofs until ofs + 136) bytes[i] = 0
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.pokemon, 5, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots[action.slotIndex] = enc
                        partyDirty = true
                    } else {
                        val ofs = 0x0400 + action.boxIndex * 0x1000 + action.slotIndex * 136
                        enc.copyInto(bytes, ofs, 0, 136)
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.incomingPokemon, 5, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { prev ->
                            SaveCryptoAndChecksums.decodeSlot(prev, 5, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                        }
                        partySlots[action.slotIndex] = enc
                        partyDirty = true
                    } else {
                        val ofs = 0x0400 + action.boxIndex * 0x1000 + action.slotIndex * 136
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 136), 5, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        enc.copyInto(bytes, ofs, 0, 136)
                        dirtyBoxes += action.boxIndex
                    }
                }
            }
        }

        if (partyDirty) {
            val compacted = partySlots.filterNotNull().take(6)
            bytes[0x18E04] = compacted.size.toByte()
            for (i in 0 until 6) {
                val ofs = 0x18E08 + i * 220
                if (i < compacted.size) {
                    compacted[i].copyInto(bytes, ofs, 0, 220)
                } else {
                    for (b in ofs until ofs + 220) bytes[b] = 0
                }
            }
            val pChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, 0x18E00, 0x0534)
            PkFileParser.writeUInt16LE(bytes, 0x19336, pChk)
            PkFileParser.writeUInt16LE(bytes, layout.footerOffset + 0x34, pChk)
        }

        dirtyBoxes.forEach { b ->
            val ofs = 0x0400 + b * 0x1000
            val bChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, ofs, 0x0FF0)
            PkFileParser.writeUInt16LE(bytes, ofs + 0x0FF2, bChk)
            PkFileParser.writeUInt16LE(bytes, layout.footerOffset + 2 + b * 2, bChk)
        }

        val fChk = SaveCryptoAndChecksums.crc16Ccitt(bytes, layout.footerOffset, layout.footerLength)
        PkFileParser.writeUInt16LE(bytes, layout.footerChkOffset, fChk)
    }

    // -------------------------------------------------------------------------
    // Generation 6 & 7 (XY, ORAS, SM, USUM)
    // -------------------------------------------------------------------------

    private data class Gen67Layout(
        val format: SaveGameFormat,
        val partyId: Int,
        val partyOffset: Int,
        val partyLen: Int,
        val boxId: Int,
        val boxOffset: Int,
        val boxLen: Int
    )

    private fun layoutForGen67(format: SaveGameFormat): Gen67Layout = when (format) {
        SaveGameFormat.GEN6_XY -> Gen67Layout(format, 18, 0x14200, 0x0061C, 53, 0x22600, 0x34AD0)
        SaveGameFormat.GEN6_ORAS -> Gen67Layout(format, 18, 0x14200, 0x0061C, 56, 0x33000, 0x34AD0)
        SaveGameFormat.GEN7_SM -> Gen67Layout(format, 4, 0x01400, 0x0061C, 14, 0x04E00, 0x36600)
        SaveGameFormat.GEN7_USUM -> Gen67Layout(format, 4, 0x01600, 0x0061C, 14, 0x05200, 0x36600)
        else -> error("Not Gen 6/7")
    }

    private fun compute3dsChecksum(bytes: ByteArray, offset: Int, len: Int, gen: Int): Int =
        if (gen == 6) SaveCryptoAndChecksums.crc16Ccitt(bytes, offset, len) else SaveCryptoAndChecksums.crc16Invert(bytes, offset, len)

    private fun parseGen67(bytes: ByteArray, format: SaveGameFormat, fileName: String, sha: String): ParsedSaveSnapshot? {
        val blockInfoOffset = bytes.size - 0x200
        if (blockInfoOffset < 0 || PkFileParser.readUInt32LE(bytes, blockInfoOffset + 0x10) != BEEF_MAGIC) return null

        val l = layoutForGen67(format)
        val gen = format.generation
        val pChkOffset = blockInfoOffset + 0x14 + (l.partyId * 8) + 6
        val bChkOffset = blockInfoOffset + 0x14 + (l.boxId * 8) + 6
        if (pChkOffset + 2 > bytes.size || bChkOffset + 2 > bytes.size) return null

        val pValid = compute3dsChecksum(bytes, l.partyOffset, l.partyLen, gen) == PkFileParser.readUInt16LE(bytes, pChkOffset)
        val bValid = compute3dsChecksum(bytes, l.boxOffset, l.boxLen, gen) == PkFileParser.readUInt16LE(bytes, bChkOffset)
        val allValid = pValid && bValid

        val partyCount = (bytes[l.partyOffset + 6 * 260].toInt() and 0xFF).coerceIn(0, 6)
        val party = (0 until 6).map { slot ->
            val ofs = l.partyOffset + slot * 260
            val mon = if (slot < partyCount) {
                SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 260), gen, true, "${format.displayName} Party")
            } else {
                null
            }
            SaveSlotEntry(-1, slot, mon, isEgg = isBit30EggPresent(mon))
        }

        val boxes = (0 until format.boxCount).map { box ->
            (0 until 30).map { slot ->
                val ofs = l.boxOffset + (box * 30 + slot) * 232
                val mon = if (!SaveCryptoAndChecksums.isSlotAllZero(bytes, ofs, 232)) {
                    SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 232), gen, false, "${format.displayName} Box ${box + 1}")
                } else {
                    null
                }
                SaveSlotEntry(box, slot, mon)
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = format,
            sha256 = sha,
            byteSize = bytes.size,
            boxCount = format.boxCount,
            checksumsValid = allValid,
            checksumSummary = if (allValid) "BEEF Party & Box CRC16s valid" else "3DS BEEF block checksum mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..format.boxCount).map { "Box $it" }
        )
    }

    private fun applyToGen67(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val blockInfoOffset = bytes.size - 0x200
        val l = layoutForGen67(format)
        val gen = format.generation

        var partyCount = (bytes[l.partyOffset + 6 * 260].toInt() and 0xFF).coerceIn(0, 6)
        val partySlots = MutableList<ByteArray?>(6) { slot ->
            if (slot < partyCount) {
                val ofs = l.partyOffset + slot * 260
                bytes.copyOfRange(ofs, ofs + 260)
            } else {
                null
            }
        }
        var partyDirty = false
        var boxDirty = false

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { raw ->
                            SaveCryptoAndChecksums.decodeSlot(raw, gen, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                            partySlots[action.slotIndex] = null
                            partyDirty = true
                        }
                    } else {
                        val ofs = l.boxOffset + (action.boxIndex * 30 + action.slotIndex) * 232
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 232), gen, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        for (i in ofs until ofs + 232) bytes[i] = 0
                        boxDirty = true
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.pokemon, gen, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots[action.slotIndex] = enc
                        partyDirty = true
                    } else {
                        val ofs = l.boxOffset + (action.boxIndex * 30 + action.slotIndex) * 232
                        enc.copyInto(bytes, ofs, 0, 232)
                        boxDirty = true
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    val enc = SaveCryptoAndChecksums.encodeSlot(action.incomingPokemon, gen, isParty = action.boxIndex < 0)
                    if (action.boxIndex < 0) {
                        partySlots.getOrNull(action.slotIndex)?.let { prev ->
                            SaveCryptoAndChecksums.decodeSlot(prev, gen, true, "${format.displayName} Party")?.let { withdrawnOut += it }
                        }
                        partySlots[action.slotIndex] = enc
                        partyDirty = true
                    } else {
                        val ofs = l.boxOffset + (action.boxIndex * 30 + action.slotIndex) * 232
                        SaveCryptoAndChecksums.decodeSlot(bytes.copyOfRange(ofs, ofs + 232), gen, false, "${format.displayName} Box ${action.boxIndex + 1}")?.let { withdrawnOut += it }
                        enc.copyInto(bytes, ofs, 0, 232)
                        boxDirty = true
                    }
                }
            }
        }

        if (partyDirty) {
            val compacted = partySlots.filterNotNull().take(6)
            bytes[l.partyOffset + 6 * 260] = compacted.size.toByte()
            for (i in 0 until 6) {
                val ofs = l.partyOffset + i * 260
                if (i < compacted.size) {
                    compacted[i].copyInto(bytes, ofs, 0, 260)
                } else {
                    for (b in ofs until ofs + 260) bytes[b] = 0
                }
            }
            val pChk = compute3dsChecksum(bytes, l.partyOffset, l.partyLen, gen)
            PkFileParser.writeUInt16LE(bytes, blockInfoOffset + 0x14 + (l.partyId * 8) + 6, pChk)
        }
        if (boxDirty) {
            val bChk = compute3dsChecksum(bytes, l.boxOffset, l.boxLen, gen)
            PkFileParser.writeUInt16LE(bytes, blockInfoOffset + 0x14 + (l.boxId * 8) + 6, bChk)
        }
    }

    // -------------------------------------------------------------------------
    // Generation 1 (Red / Blue / Yellow — International 32KB SRAM)
    // -------------------------------------------------------------------------

    private const val GEN1_PARTY_OFS = 0x2F2C
    private const val GEN1_CURBOX_OFS = 0x30C0
    private const val GEN1_CURBOX_IDX_OFS = 0x284C
    private const val GEN1_CHK_START = 0x2598
    private const val GEN1_CHK_OFS = 0x3523
    private const val GEN1_PIKA_FRIENDSHIP_OFS = 0x271C
    private const val GEN1_BOX_LIST_LEN = 0x462

    private fun isValidGen12List(bytes: ByteArray, offset: Int, maxCount: Int): Boolean {
        if (offset + maxCount + 2 > bytes.size) return false
        val count = bytes[offset].toInt() and 0xFF
        if (count > maxCount) return false
        val endMarker = bytes[offset + 1 + count].toInt() and 0xFF
        return endMarker == 0xFF
    }

    private fun gen1BoxOffset(box: Int): Int =
        if (box < 6) 0x4000 + box * GEN1_BOX_LIST_LEN else 0x6000 + (box - 6) * GEN1_BOX_LIST_LEN

    private fun parsePokeList1(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        boxIndex: Int,
        sourceLabel: String
    ): List<SaveSlotEntry> {
        val bodySize = if (isParty) 44 else 33
        val count = (bytes[offset].toInt() and 0xFF).coerceIn(0, capacity)
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity

        return (0 until capacity).map { slot ->
            val mon = if (slot < count) {
                val bOfs = bodiesStart + slot * bodySize
                val oOfs = otStart + slot * 11
                val nOfs = nickStart + slot * 11
                SaveCryptoAndChecksums.decodeGen1Slot(
                    body = bytes.copyOfRange(bOfs, bOfs + bodySize),
                    otBytes = bytes.copyOfRange(oOfs, oOfs + 11),
                    nickBytes = bytes.copyOfRange(nOfs, nOfs + 11),
                    isParty = isParty,
                    sourceLabel = sourceLabel
                )
            } else {
                null
            }
            SaveSlotEntry(boxIndex, slot, mon, isEgg = false)
        }
    }

    private fun writePokeList1(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        entries: List<Triple<ByteArray, ByteArray, ByteArray>>
    ) {
        val bodySize = if (isParty) 44 else 33
        val totalLen = 1 + (capacity + 1) + (bodySize + 22) * capacity
        for (i in offset until offset + totalLen) bytes[i] = 0
        val count = entries.size.coerceIn(0, capacity)
        bytes[offset] = count.toByte()
        for (i in 0 until capacity + 1) {
            bytes[offset + 1 + i] = 0xFF.toByte()
        }
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity

        for (i in 0 until count) {
            val (body, ot, nick) = entries[i]
            bytes[offset + 1 + i] = body[0]
            body.copyInto(bytes, bodiesStart + i * bodySize, 0, bodySize)
            ot.copyInto(bytes, otStart + i * 11, 0, 11)
            nick.copyInto(bytes, nickStart + i * 11, 0, 11)
        }
        bytes[offset + 1 + count] = 0xFF.toByte()
    }

    private fun detectAndParseGen1(
        bytes: ByteArray,
        originalSize: Int,
        fileName: String,
        sha: String
    ): ParsedSaveSnapshot? {
        if (!isValidGen12List(bytes, GEN1_PARTY_OFS, 6) || !isValidGen12List(bytes, GEN1_CURBOX_OFS, 20)) {
            return null
        }
        val expectedChk = SaveCryptoAndChecksums.rbyChecksum(bytes, GEN1_CHK_START, GEN1_CHK_OFS - GEN1_CHK_START)
        val storedChk = bytes[GEN1_CHK_OFS].toInt() and 0xFF
        val chkValid = expectedChk == storedChk
        val isYellow = (bytes[GEN1_PIKA_FRIENDSHIP_OFS].toInt() and 0xFF) != 0
        val format = if (isYellow) SaveGameFormat.GEN1_YELLOW else SaveGameFormat.GEN1_RB

        val party = parsePokeList1(bytes, GEN1_PARTY_OFS, 6, isParty = true, boxIndex = -1, "${format.displayName} Party")
        val curBox = (bytes[GEN1_CURBOX_IDX_OFS].toInt() and 0x7F).coerceIn(0, 11)
        val boxesInitialized = (bytes[GEN1_CURBOX_IDX_OFS].toInt() and 0x80) != 0

        val boxes = (0 until 12).map { b ->
            when {
                b == curBox -> parsePokeList1(bytes, GEN1_CURBOX_OFS, 20, false, b, "${format.displayName} Box ${b + 1}")
                boxesInitialized && isValidGen12List(bytes, gen1BoxOffset(b), 20) ->
                    parsePokeList1(bytes, gen1BoxOffset(b), 20, false, b, "${format.displayName} Box ${b + 1}")
                else -> (0 until 20).map { s -> SaveSlotEntry(b, s, null) }
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = format,
            sha256 = sha,
            byteSize = originalSize,
            boxCount = 12,
            checksumsValid = chkValid,
            checksumSummary = if (chkValid) "Gen 1 RBY checksum valid" else "Gen 1 RBY checksum mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..12).map { "Box $it" }
        )
    }

    private fun applyToGen1(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val partyCur = parsePokeList1(bytes, GEN1_PARTY_OFS, 6, true, -1, "${format.displayName} Party")
            .map { it.pokemon }
            .toMutableList()

        val curBox = (bytes[GEN1_CURBOX_IDX_OFS].toInt() and 0x7F).coerceIn(0, 11)
        val boxesInitialized = (bytes[GEN1_CURBOX_IDX_OFS].toInt() and 0x80) != 0
        val boxState = Array(12) { b ->
            val entries = when {
                b == curBox -> parsePokeList1(bytes, GEN1_CURBOX_OFS, 20, false, b, "${format.displayName} Box ${b + 1}")
                boxesInitialized && isValidGen12List(bytes, gen1BoxOffset(b), 20) ->
                    parsePokeList1(bytes, gen1BoxOffset(b), 20, false, b, "${format.displayName} Box ${b + 1}")
                else -> (0 until 20).map { s -> SaveSlotEntry(b, s, null) }
            }
            entries.map { it.pokemon }.toMutableList()
        }

        val dirtyBoxes = mutableSetOf<Int>()
        var partyDirty = false

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur.getOrNull(action.slotIndex)?.let { withdrawnOut += it }
                        partyCur[action.slotIndex] = null
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex].getOrNull(action.slotIndex)?.let { withdrawnOut += it }
                        boxState[action.boxIndex][action.slotIndex] = null
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur[action.slotIndex] = action.pokemon
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex][action.slotIndex] = action.pokemon
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur.getOrNull(action.slotIndex)?.let { withdrawnOut += it }
                        partyCur[action.slotIndex] = action.incomingPokemon
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex].getOrNull(action.slotIndex)?.let { withdrawnOut += it }
                        boxState[action.boxIndex][action.slotIndex] = action.incomingPokemon
                        dirtyBoxes += action.boxIndex
                    }
                }
            }
        }

        if (partyDirty) {
            val packed = partyCur.filterNotNull().take(6).map { SaveCryptoAndChecksums.encodeGen1Slot(it, isParty = true) }
            writePokeList1(bytes, GEN1_PARTY_OFS, 6, true, packed)
        }

        if (dirtyBoxes.any { it != curBox }) {
            if (!boxesInitialized) {
                for (b in 0 until 12) {
                    if (b == curBox) {
                        bytes.copyInto(bytes, gen1BoxOffset(b), GEN1_CURBOX_OFS, GEN1_CURBOX_OFS + GEN1_BOX_LIST_LEN)
                    } else if (!isValidGen12List(bytes, gen1BoxOffset(b), 20)) {
                        writePokeList1(bytes, gen1BoxOffset(b), 20, false, emptyList())
                    }
                }
            }
            bytes[GEN1_CURBOX_IDX_OFS] = ((bytes[GEN1_CURBOX_IDX_OFS].toInt() and 0x7F) or 0x80).toByte()
        }

        dirtyBoxes.forEach { b ->
            val packed = boxState[b].filterNotNull().take(20).map { SaveCryptoAndChecksums.encodeGen1Slot(it, isParty = false) }
            writePokeList1(bytes, gen1BoxOffset(b), 20, false, packed)
            if (b == curBox) {
                writePokeList1(bytes, GEN1_CURBOX_OFS, 20, false, packed)
            }
        }

        // Main Bank 1 checksum + Bank 2 / Bank 3 whole-bank & per-box checksums
        bytes[GEN1_CHK_OFS] = SaveCryptoAndChecksums.rbyChecksum(bytes, GEN1_CHK_START, GEN1_CHK_OFS - GEN1_CHK_START).toByte()
        bytes[0x5A4C] = SaveCryptoAndChecksums.rbyChecksum(bytes, 0x4000, 6 * GEN1_BOX_LIST_LEN).toByte()
        bytes[0x7A4C] = SaveCryptoAndChecksums.rbyChecksum(bytes, 0x6000, 6 * GEN1_BOX_LIST_LEN).toByte()
        for (i in 0 until 6) {
            bytes[0x5A4D + i] = SaveCryptoAndChecksums.rbyChecksum(bytes, 0x4000 + i * GEN1_BOX_LIST_LEN, GEN1_BOX_LIST_LEN).toByte()
            bytes[0x7A4D + i] = SaveCryptoAndChecksums.rbyChecksum(bytes, 0x6000 + i * GEN1_BOX_LIST_LEN, GEN1_BOX_LIST_LEN).toByte()
        }
    }

    private fun isBit30EggPresent(mon: WalkerPokemon?): Boolean {
        val rawStr = mon?.rawPayloadBase64 ?: return false
        val raw = runCatching { Base64.getDecoder().decode(rawStr) }.getOrNull() ?: return false
        val ivOfs = when (raw.size) {
            80, 100 -> 0x48
            136, 220, 236 -> 0x38
            232, 260 -> 0x74
            else -> return false
        }
        if (ivOfs + 3 >= raw.size) return false
        return (PkFileParser.readUInt32LE(raw, ivOfs) and 0x40000000L) != 0L
    }

    // -------------------------------------------------------------------------
    // Generation 2 (Gold / Silver / Crystal — International 32KB SRAM)
    // -------------------------------------------------------------------------

    private data class Gen2Layout(
        val format: SaveGameFormat,
        val partyOffset: Int,
        val currentBoxOffset: Int,
        val currentBoxIdxOffset: Int,
        val chkEndOffset: Int,
        val chk1Offset: Int,
        val chk2Offset: Int
    )

    private val GEN2_CRYSTAL = Gen2Layout(SaveGameFormat.GEN2_CRYSTAL, 0x2865, 0x2D10, 0x2700, 0x2B82, 0x2D0D, 0x1F0D)
    private val GEN2_GS = Gen2Layout(SaveGameFormat.GEN2_GS, 0x288A, 0x2D6C, 0x2724, 0x2D68, 0x2D69, 0x7E6D)
    private const val GEN2_BOX_LIST_LEN = 0x44E
    private const val GEN2_BOX_STRIDE = 0x450

    private fun gen2BoxOffset(box: Int): Int =
        if (box < 7) 0x4000 + box * GEN2_BOX_STRIDE else 0x6000 + (box - 7) * GEN2_BOX_STRIDE

    private fun parsePokeList2(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        boxIndex: Int,
        sourceLabel: String
    ): List<SaveSlotEntry> {
        val bodySize = if (isParty) 48 else 32
        val count = (bytes[offset].toInt() and 0xFF).coerceIn(0, capacity)
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity

        return (0 until capacity).map { slot ->
            if (slot < count) {
                val marker = bytes[offset + 1 + slot].toInt() and 0xFF
                val isEgg = marker == 0xFD
                val bOfs = bodiesStart + slot * bodySize
                val oOfs = otStart + slot * 11
                val nOfs = nickStart + slot * 11
                val mon = SaveCryptoAndChecksums.decodeGen2Slot(
                    body = bytes.copyOfRange(bOfs, bOfs + bodySize),
                    otBytes = bytes.copyOfRange(oOfs, oOfs + 11),
                    nickBytes = bytes.copyOfRange(nOfs, nOfs + 11),
                    isParty = isParty,
                    isEgg = isEgg,
                    sourceLabel = sourceLabel
                )
                SaveSlotEntry(boxIndex, slot, mon, isEgg = isEgg)
            } else {
                SaveSlotEntry(boxIndex, slot, null, isEgg = false)
            }
        }
    }

    private fun writePokeList2(
        bytes: ByteArray,
        offset: Int,
        capacity: Int,
        isParty: Boolean,
        entries: List<Pair<Triple<ByteArray, ByteArray, ByteArray>, Boolean>>
    ) {
        val bodySize = if (isParty) 48 else 32
        val totalLen = 1 + (capacity + 1) + (bodySize + 22) * capacity
        for (i in offset until offset + totalLen) bytes[i] = 0
        val count = entries.size.coerceIn(0, capacity)
        bytes[offset] = count.toByte()
        for (i in 0 until capacity + 1) {
            bytes[offset + 1 + i] = 0xFF.toByte()
        }
        val bodiesStart = offset + 1 + (capacity + 1)
        val otStart = bodiesStart + bodySize * capacity
        val nickStart = otStart + 11 * capacity

        for (i in 0 until count) {
            val (triple, isEgg) = entries[i]
            val (body, ot, nick) = triple
            bytes[offset + 1 + i] = if (isEgg) 0xFD.toByte() else body[0]
            body.copyInto(bytes, bodiesStart + i * bodySize, 0, bodySize)
            ot.copyInto(bytes, otStart + i * 11, 0, 11)
            nick.copyInto(bytes, nickStart + i * 11, 0, 11)
        }
        bytes[offset + 1 + count] = 0xFF.toByte()
    }

    private fun isGen2LayoutMatch(bytes: ByteArray, l: Gen2Layout): Boolean =
        isValidGen12List(bytes, l.partyOffset, 6) && isValidGen12List(bytes, l.currentBoxOffset, 20)

    private fun computeGen2Checksum(bytes: ByteArray, l: Gen2Layout): Int =
        SaveCryptoAndChecksums.sum16(bytes, 0x2009, l.chkEndOffset - 0x2009 + 1)

    private fun detectAndParseGen2(
        bytes: ByteArray,
        originalSize: Int,
        fileName: String,
        sha: String
    ): ParsedSaveSnapshot? {
        val crystalValid = isGen2LayoutMatch(bytes, GEN2_CRYSTAL)
        val gsValid = isGen2LayoutMatch(bytes, GEN2_GS)
        val layout = when {
            crystalValid && !gsValid -> GEN2_CRYSTAL
            gsValid && !crystalValid -> GEN2_GS
            crystalValid && gsValid -> {
                val cMatch = computeGen2Checksum(bytes, GEN2_CRYSTAL) == PkFileParser.readUInt16LE(bytes, GEN2_CRYSTAL.chk1Offset)
                val gMatch = computeGen2Checksum(bytes, GEN2_GS) == PkFileParser.readUInt16LE(bytes, GEN2_GS.chk1Offset)
                when {
                    cMatch && !gMatch -> GEN2_CRYSTAL
                    gMatch && !cMatch -> GEN2_GS
                    else -> GEN2_CRYSTAL
                }
            }
            else -> return null
        }

        val expected = computeGen2Checksum(bytes, layout)
        val actual1 = PkFileParser.readUInt16LE(bytes, layout.chk1Offset)
        val chkValid = expected == actual1

        val party = parsePokeList2(bytes, layout.partyOffset, 6, true, -1, "${layout.format.displayName} Party")
        val curBox = (bytes[layout.currentBoxIdxOffset].toInt() and 0x7F).coerceIn(0, 13)
        val boxes = (0 until 14).map { b ->
            val ofs = gen2BoxOffset(b)
            if (b == curBox && isValidGen12List(bytes, layout.currentBoxOffset, 20)) {
                parsePokeList2(bytes, layout.currentBoxOffset, 20, false, b, "${layout.format.displayName} Box ${b + 1}")
            } else if (isValidGen12List(bytes, ofs, 20)) {
                parsePokeList2(bytes, ofs, 20, false, b, "${layout.format.displayName} Box ${b + 1}")
            } else {
                (0 until 20).map { s -> SaveSlotEntry(b, s, null) }
            }
        }

        return ParsedSaveSnapshot(
            fileName = fileName,
            format = layout.format,
            sha256 = sha,
            byteSize = originalSize,
            boxCount = 14,
            checksumsValid = chkValid,
            checksumSummary = if (chkValid) "Gen 2 dual checksums valid" else "Gen 2 checksum mismatch",
            party = party,
            boxes = boxes,
            boxNames = (1..14).map { "Box $it" }
        )
    }

    private fun applyToGen2(
        bytes: ByteArray,
        format: SaveGameFormat,
        actions: List<SaveEditAction>,
        withdrawnOut: MutableList<WalkerPokemon>
    ) {
        val layout = if (format == SaveGameFormat.GEN2_CRYSTAL) GEN2_CRYSTAL else GEN2_GS
        val partyCur = parsePokeList2(bytes, layout.partyOffset, 6, true, -1, "${format.displayName} Party")
            .map { entry -> entry.pokemon?.let { it to entry.isEgg } }
            .toMutableList()

        val curBox = (bytes[layout.currentBoxIdxOffset].toInt() and 0x7F).coerceIn(0, 13)
        val boxState = Array(14) { b ->
            val ofs = gen2BoxOffset(b)
            val entries = if (b == curBox && isValidGen12List(bytes, layout.currentBoxOffset, 20)) {
                parsePokeList2(bytes, layout.currentBoxOffset, 20, false, b, "${format.displayName} Box ${b + 1}")
            } else if (isValidGen12List(bytes, ofs, 20)) {
                parsePokeList2(bytes, ofs, 20, false, b, "${format.displayName} Box ${b + 1}")
            } else {
                (0 until 20).map { s -> SaveSlotEntry(b, s, null) }
            }
            entries.map { e -> e.pokemon?.let { it to e.isEgg } }.toMutableList()
        }

        val dirtyBoxes = mutableSetOf<Int>()
        var partyDirty = false

        actions.forEach { action ->
            when (action) {
                is SaveEditAction.WithdrawToPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur.getOrNull(action.slotIndex)?.first?.let { withdrawnOut += it }
                        partyCur[action.slotIndex] = null
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex].getOrNull(action.slotIndex)?.first?.let { withdrawnOut += it }
                        boxState[action.boxIndex][action.slotIndex] = null
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.DepositFromPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur[action.slotIndex] = action.pokemon to false
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex][action.slotIndex] = action.pokemon to false
                        dirtyBoxes += action.boxIndex
                    }
                }
                is SaveEditAction.SwapWithPkWalker -> {
                    if (action.boxIndex < 0) {
                        partyCur.getOrNull(action.slotIndex)?.first?.let { withdrawnOut += it }
                        partyCur[action.slotIndex] = action.incomingPokemon to false
                        partyDirty = true
                    } else {
                        boxState[action.boxIndex].getOrNull(action.slotIndex)?.first?.let { withdrawnOut += it }
                        boxState[action.boxIndex][action.slotIndex] = action.incomingPokemon to false
                        dirtyBoxes += action.boxIndex
                    }
                }
            }
        }

        if (partyDirty) {
            val packed = partyCur.filterNotNull().take(6).map { (mon, isEgg) ->
                SaveCryptoAndChecksums.encodeGen2Slot(mon, isParty = true) to isEgg
            }
            writePokeList2(bytes, layout.partyOffset, 6, true, packed)
        }

        dirtyBoxes.forEach { b ->
            val packed = boxState[b].filterNotNull().take(20).map { (mon, isEgg) ->
                SaveCryptoAndChecksums.encodeGen2Slot(mon, isParty = false) to isEgg
            }
            val bOfs = gen2BoxOffset(b)
            writePokeList2(bytes, bOfs, 20, false, packed)
            if (b == curBox) {
                bytes.copyInto(bytes, layout.currentBoxOffset, bOfs, bOfs + GEN2_BOX_LIST_LEN)
            }
        }

        val chk = computeGen2Checksum(bytes, layout)
        PkFileParser.writeUInt16LE(bytes, layout.chk1Offset, chk)
        PkFileParser.writeUInt16LE(bytes, layout.chk2Offset, chk)

        // Exact Gen 2 backup mirrors (per PKHeX SAV2.GetFinalData)
        if (format == SaveGameFormat.GEN2_CRYSTAL) {
            bytes.copyInto(bytes, 0x1209, 0x2009, 0x2009 + 0xB7A)
        } else {
            bytes.copyInto(bytes, 0x15C7, 0x2009, 0x222F)
            bytes.copyInto(bytes, 0x3D69, 0x222F, 0x23D9)
            bytes.copyInto(bytes, 0x0C6B, 0x23D9, 0x2856)
            bytes.copyInto(bytes, 0x7E39, 0x2856, 0x288A)
            bytes.copyInto(bytes, 0x10E8, 0x288A, 0x2D69)
        }
    }
}
