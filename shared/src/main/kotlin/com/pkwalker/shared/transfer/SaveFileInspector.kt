package com.pkwalker.shared.transfer

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SaveKind(val label: String) {
    GEN4_NDS("Nintendo DS Gen 4 (.sav 512KB)"),
    GEN5_NDS("Nintendo DS Gen 5 (.sav 512KB)"),
    GEN6_7_3DS("Nintendo 3DS Save (main)"),
    SWITCH_MAIN("Nintendo Switch Save (main)"),
    PKSM_BANK("PKSM Bank (.bnk)"),
    SINGLE_PK("Single Companion (.pk4-.pk9)"),
    UNKNOWN("Unknown Save Format")
}

object SaveFileInspector {

    fun classify(fileName: String, bytes: ByteArray): SaveKind {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".bnk") || PksmBankParser.isPksmBank(bytes) -> SaveKind.PKSM_BANK
            lower.matches(Regex(".*\\.p[kba][4-9]$")) -> SaveKind.SINGLE_PK
            bytes.size == 524_288 && (lower.contains("heart") || lower.contains("soul") || lower.endsWith(".sav")) -> SaveKind.GEN4_NDS
            lower == "main" && bytes.size in 400_000..900_000 -> SaveKind.GEN6_7_3DS
            lower == "main" && bytes.size > 900_000 -> SaveKind.SWITCH_MAIN
            else -> SaveKind.UNKNOWN
        }
    }

    fun buildBackupFileName(originalName: String, nowMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMs))
        return "${originalName}.$stamp.bak"
    }
}
