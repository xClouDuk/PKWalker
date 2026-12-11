package com.pkwalker.shared.update

/**
 * Semantic version parser and comparator for GitHub release tags (e.g. "v1.2.2" vs "1.2.3").
 */
object AppVersionComparator {

    fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { segment ->
            segment.toIntOrNull()?.coerceAtLeast(0) ?: 0
        }
    }

    fun compareVersions(a: String, b: String): Int {
        val partsA = parseVersionParts(a)
        val partsB = parseVersionParts(b)
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val segA = partsA.getOrElse(i) { 0 }
            val segB = partsB.getOrElse(i) { 0 }
            if (segA != segB) return segA.compareTo(segB)
        }
        return 0
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean =
        compareVersions(latestTag, currentVersion) > 0

    fun normalizeDisplayVersion(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        return if (trimmed.isBlank()) "v0.0.0" else "v$trimmed"
    }
}
