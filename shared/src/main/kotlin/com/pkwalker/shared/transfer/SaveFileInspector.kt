package com.pkwalker.shared.transfer

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SaveKind(val label: String) {
    GEN1_2_GB("Game Boy / GBC Save (.sav/.srm)"),
    GEN3_GBA("Game Boy Advance Save (.sav/.srm)"),
    GEN4_NDS("Nintendo DS Gen 4 (.sav/.dsv)"),
    GEN5_NDS("Nintendo DS Gen 5 (.sav/.dsv)"),
    GEN6_7_3DS("Nintendo 3DS Save (main/.dat/.bin/.sav)"),
    SWITCH_MAIN("Nintendo Switch Save (main)"),
    PKSM_BANK("PKSM Bank (.bnk)"),
    SINGLE_PK("Single Companion (.pk4-.pk9)"),
    UNKNOWN("Unknown Save Format")
}

object SaveFileInspector {

    fun classify(fileName: String, bytes: ByteArray): SaveKind {
        val lower = fileName.lowercase()
        if (lower.endsWith(".bnk") || PksmBankParser.isPksmBank(bytes)) return SaveKind.PKSM_BANK
        if (lower.matches(Regex(".*\\.p[kba][4-9]$"))) return SaveKind.SINGLE_PK

        GameSaveBridge.parseSave(bytes, fileName).getOrNull()?.format?.let { fmt ->
            return when (fmt.generation) {
                1, 2 -> SaveKind.GEN1_2_GB
                3 -> SaveKind.GEN3_GBA
                4 -> SaveKind.GEN4_NDS
                5 -> SaveKind.GEN5_NDS
                6, 7 -> if (fmt == SaveGameFormat.PKSM_BANK) SaveKind.PKSM_BANK else SaveKind.GEN6_7_3DS
                else -> SaveKind.UNKNOWN
            }
        }

        return when {
            bytes.size in 0x8000..0x8080 && (lower.endsWith(".sav") || lower.endsWith(".srm")) -> SaveKind.GEN1_2_GB
            bytes.size in 0x10000..0x20080 && (lower.endsWith(".sav") || lower.endsWith(".srm")) -> SaveKind.GEN3_GBA
            (bytes.size in 0x40000..0x40200 || bytes.size >= 0x80000) && (lower.endsWith(".sav") || lower.endsWith(".dsv")) -> SaveKind.GEN4_NDS
            bytes.size in 0x60000..0x80000 &&
                (lower == "main" || lower.endsWith(".dat") || lower.endsWith(".bin") || lower.endsWith(".sav")) -> SaveKind.GEN6_7_3DS
            lower == "main" && bytes.size > 900_000 -> SaveKind.SWITCH_MAIN
            else -> SaveKind.UNKNOWN
        }
    }

    fun buildBackupFileName(originalName: String, nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMs))
        return "${originalName}.$stamp.bak"
    }
}
