package com.pkwalker.shared.events

import kotlinx.serialization.Serializable

@Serializable
enum class EventPassStatus {
    ACTIVE,
    UPCOMING,
    ARCHIVED
}

@Serializable
enum class EventRewardKind {
    WATTS,
    ITEM,
    COMPANION,
    PARK_HABITAT,
    BADGE
}

@Serializable
data class EventRewardSpec(
    val kind: EventRewardKind,
    val label: String,
    val watts: Int = 0,
    val itemName: String = "",
    val itemQuantity: Int = 1,
    val speciesId: Int = 0,
    val speciesLevel: Int = 15,
    val isShiny: Boolean = false,
    val nature: String = "Hardy",
    val heldItemName: String? = null,
    val moves: List<String> = emptyList(),
    val minIv: Int = 24,
    val habitatId: String = "",
    val badgeTitle: String = ""
)

@Serializable
data class EventHabitatPreset(
    val id: String,
    val label: String,
    val grassPrimaryHex: Long,
    val grassAltHex: Long,
    val treeOuterHex: Long,
    val treeInnerHex: Long,
    val pathHex: Long,
    val waterHex: Long,
    val waterShimmerHex: Long,
    val particleStyle: String = "SNOW"
)

@Serializable
data class EventTierDefinition(
    val tier: Int,
    val requiredPoints: Int,
    val title: String,
    val rewards: List<EventRewardSpec>
)

@Serializable
data class EventPassDefinition(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val status: EventPassStatus,
    val seasonTag: String,
    val artworkTheme: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val featuredSpeciesId: Int,
    val featuredShiny: Boolean = false,
    val featuredCaption: String = "",
    val minAppVersion: String = "1.6.0",
    val bannerImageUrl: String? = null,
    val habitatPreset: EventHabitatPreset? = null,
    val tiers: List<EventTierDefinition> = emptyList()
)

@Serializable
data class EventCatalogManifest(
    val schemaVersion: Int = 1,
    val updatedAtIso: String = "",
    val events: List<EventPassDefinition> = emptyList()
)

@Serializable
data class EventProgressState(
    val eventId: String,
    val points: Int = 0,
    val stepsEarned: Long = 0L,
    val visitorsCaught: Int = 0,
    val dowsingFinds: Int = 0,
    val giftsChecked: Int = 0,
    val battlesWon: Int = 0,
    val evolutionsCompleted: Int = 0,
    val claimedTiers: Set<Int> = emptySet()
)
