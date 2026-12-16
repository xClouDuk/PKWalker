package com.pkwalker.shared.progression

import kotlinx.serialization.Serializable

@Serializable
enum class EmblemShape {
    SHIELD,
    COMPASS,
    CRYSTAL,
    LEAF_CREST,
    STAR,
    HEXAGON,
    DIAMOND,
    CROWN
}

@Serializable
data class EmblemRequirement(
    val id: String,
    val label: String,
    val target: Long,
    val isHours: Boolean = false
)

@Serializable
data class EmblemRequirementProgress(
    val requirement: EmblemRequirement,
    val current: Long,
    val met: Boolean
)

@Serializable
data class EmblemDefinition(
    val id: String,
    val tier: Int,
    val name: String,
    val areaLabel: String,
    val description: String,
    val requirements: List<EmblemRequirement>,
    val accentColorHex: Long,
    val shape: EmblemShape
) {
    /** Primary single-metric target kept for compact badges/tests. */
    val targetProgress: Long
        get() = requirements.firstOrNull()?.target ?: 1L
}

@Serializable
data class EmblemProgress(
    val definition: EmblemDefinition,
    val requirements: List<EmblemRequirementProgress>,
    val unlocked: Boolean
) {
    val currentProgress: Long
        get() = requirements.firstOrNull()?.current ?: 0L

    val overallFraction: Float
        get() {
            if (requirements.isEmpty()) return if (unlocked) 1f else 0f
            val sum = requirements.sumOf { req ->
                val target = req.requirement.target.coerceAtLeast(1L)
                (req.current.coerceAtLeast(0L).toDouble() / target.toDouble()).coerceIn(0.0, 1.0)
            }
            return (sum / requirements.size.toDouble()).toFloat().coerceIn(0f, 1f)
        }
}
