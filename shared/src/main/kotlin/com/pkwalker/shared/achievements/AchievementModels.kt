package com.pkwalker.shared.achievements

import kotlinx.serialization.Serializable

@Serializable
enum class AchievementCategory(val label: String) {
    STEPS("Steps"),
    DISCOVERY("Discovery"),
    BOND("Bond"),
    BATTLES("Battles"),
    MASTERY("Mastery"),
    TRANSFERS("Transfers"),
    PARK("PKPark"),
    ROUTES("Routes")
}

@Serializable
enum class AchievementRarity(val label: String, val wattReward: Int) {
    COMMON("Common", 25),
    UNCOMMON("Uncommon", 50),
    RARE("Rare", 100),
    EPIC("Epic", 200),
    LEGENDARY("Legendary", 500)
}

@Serializable
data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val rarity: AchievementRarity,
    val targetProgress: Long,
    val playGamesAchievementId: String? = null
)

@Serializable
data class AchievementProgressRecord(
    val achievementId: String,
    val currentProgress: Long = 0L,
    val unlockedAtEpochMs: Long? = null,
    val syncedToPlayGames: Boolean = false,
    val rewardClaimed: Boolean = false
) {
    val isUnlocked: Boolean
        get() = unlockedAtEpochMs != null
}

@Serializable
data class AchievementMetrics(
    val lifetimeSteps: Long = 0L,
    val lifetimeWatts: Long = 0L,
    val totalCompanionSeconds: Long = 0L,
    val visitorsCaughtCount: Int = 0,
    val rareVisitorsCaughtCount: Int = 0,
    val legendaryCount: Int = 0,
    val shinyCount: Int = 0,
    val itemsFoundCount: Int = 0,
    val giftsReceivedCount: Int = 0,
    val transfersCompletedCount: Int = 0,
    val parkResidentsCount: Int = 0,
    val unlockedRouteIds: Set<String> = emptySet(),
    val routeBattlesWon: Int = 0,
    val boostedBattlesWon: Int = 0,
    val battleEncountersTriggered: Int = 0,
    val highestCompanionLevel: Int = 0,
    val teamMembersLv60Plus: Int = 0,
    val teamMembersLv80Plus: Int = 0,
    val teamMembersLv100: Int = 0,
    val evolutionsCompleted: Int = 0,
    val finalStageEvolutionsCompleted: Int = 0,
    val friendshipEvolutionsCompleted: Int = 0,
    val itemEvolutionsCompleted: Int = 0,
    val pkDexDiscoveredCount: Int = 0,
    val pkDexCompletedGenerations: Int = 0
)

/**
 * Adapter contract for future Google Play Games Services integration.
 * Unlocks already earned locally (with `syncedToPlayGames = false`) can be
 * pushed retroactively once a developer account & Play Games client are linked.
 */
interface PlayGamesAchievementSyncAdapter {
    suspend fun syncUnlockedRetroactively(records: List<AchievementProgressRecord>): Set<String>
}
