package com.pkwalker.shared.achievements

import com.pkwalker.shared.catalog.CourseCatalog
import kotlin.math.max

data class AchievementEvalResult(
    val records: Map<String, AchievementProgressRecord>,
    val newlyUnlocked: List<AchievementDefinition>
)

object AchievementEngine {

    fun evaluate(
        existing: Map<String, AchievementProgressRecord>,
        metrics: AchievementMetrics,
        nowEpochMs: Long = System.currentTimeMillis()
    ): AchievementEvalResult {
        val updated = existing.toMutableMap()
        val newlyUnlocked = mutableListOf<AchievementDefinition>()

        AchievementCatalog.allAchievements.forEach { def ->
            val prev = updated[def.id] ?: AchievementProgressRecord(achievementId = def.id)
            val measured = measureProgress(def, metrics)
            val nextProgress = max(prev.currentProgress, measured).coerceAtMost(def.targetProgress)
            val unlockedNow = nextProgress >= def.targetProgress
            val nextUnlockTime = when {
                prev.unlockedAtEpochMs != null -> prev.unlockedAtEpochMs
                unlockedNow -> nowEpochMs
                else -> null
            }
            if (prev.unlockedAtEpochMs == null && nextUnlockTime != null) {
                newlyUnlocked += def
            }
            updated[def.id] = prev.copy(
                currentProgress = nextProgress,
                unlockedAtEpochMs = nextUnlockTime
            )
        }

        return AchievementEvalResult(records = updated, newlyUnlocked = newlyUnlocked)
    }

    /**
     * Authoritative monotonic merge used by the phone companion hub when receiving
     * local achievement progress from the watch. Preserves earliest unlock timestamp
     * and existing `syncedToPlayGames` flags.
     */
    fun mergeHubRecords(
        phoneRecords: Map<String, AchievementProgressRecord>,
        watchRecords: Map<String, AchievementProgressRecord>
    ): Map<String, AchievementProgressRecord> {
        val allIds = phoneRecords.keys + watchRecords.keys
        return buildMap {
            allIds.forEach { id ->
                val a = phoneRecords[id]
                val b = watchRecords[id]
                val merged = when {
                    a == null -> b!!
                    b == null -> a
                    else -> {
                        val earliestUnlock = listOfNotNull(a.unlockedAtEpochMs, b.unlockedAtEpochMs).minOrNull()
                        AchievementProgressRecord(
                            achievementId = id,
                            currentProgress = max(a.currentProgress, b.currentProgress),
                            unlockedAtEpochMs = earliestUnlock,
                            syncedToPlayGames = a.syncedToPlayGames || b.syncedToPlayGames,
                            rewardClaimed = a.rewardClaimed || b.rewardClaimed
                        )
                    }
                }
                put(id, merged)
            }
        }
    }

    private fun measureProgress(def: AchievementDefinition, metrics: AchievementMetrics): Long {
        if (def.category == AchievementCategory.ROUTES) {
            val courseId = def.id.removePrefix("route_unlock_")
            return if (courseId in metrics.unlockedRouteIds) {
                def.targetProgress
            } else {
                metrics.lifetimeWatts.coerceAtMost(def.targetProgress)
            }
        }

        return when (def.id) {
            "first_steps", "trail_walker", "marathon_stride" -> metrics.lifetimeSteps
            "watt_hoarder" -> metrics.lifetimeWatts
            "first_visitor" -> metrics.visitorsCaughtCount.toLong()
            "first_treasure" -> metrics.itemsFoundCount.toLong()
            "caught_rare" -> metrics.rareVisitorsCaughtCount.toLong()
            "caught_legendary" -> metrics.legendaryCount.toLong()
            "sparkling_find" -> metrics.shinyCount.toLong()
            "thoughtful_gift" -> metrics.giftsReceivedCount.toLong()
            "bond_5h", "bond_10h", "bond_50h", "bond_100h" -> metrics.totalCompanionSeconds
            "first_transfer" -> metrics.transfersCompletedCount.toLong()
            "park_curator" -> metrics.parkResidentsCount.toLong()
            "battle_win_1", "battle_win_10", "battle_win_25", "battle_win_50" -> metrics.routeBattlesWon.toLong()
            "boosted_win_5", "boosted_win_25" -> metrics.boostedBattlesWon.toLong()
            "battle_scout" -> metrics.battleEncountersTriggered.toLong()
            "companion_lv_60", "companion_lv_80", "companion_lv_100" -> metrics.highestCompanionLevel.toLong()
            "full_team_lv_60" -> metrics.teamMembersLv60Plus.toLong()
            "full_team_lv_80" -> metrics.teamMembersLv80Plus.toLong()
            "full_team_lv_100" -> metrics.teamMembersLv100.toLong()
            "first_evolution", "evolution_adept" -> metrics.evolutionsCompleted.toLong()
            "final_form_evolution" -> metrics.finalStageEvolutionsCompleted.toLong()
            "friendship_evolution" -> metrics.friendshipEvolutionsCompleted.toLong()
            "item_evolution" -> metrics.itemEvolutionsCompleted.toLong()
            "pkdex_10", "pkdex_50", "pkdex_150", "pkdex_500", "pkdex_1025" -> metrics.pkDexDiscoveredCount.toLong()
            "pkdex_gen_complete" -> metrics.pkDexCompletedGenerations.toLong()
            else -> 0L
        }
    }

    fun unlockedRouteIdsForWatts(lifetimeWatts: Long, unlockAllCourses: Boolean): Set<String> =
        CourseCatalog.allCourses
            .filter { unlockAllCourses || lifetimeWatts >= it.minWattsToUnlock }
            .map { it.id }
            .toSet()

    /**
     * Computes unclaimed Watt rewards for unlocked achievements that haven't been
     * paid out yet (used for both one-time retroactive v1.5.0 grants and live unlocks).
     */
    fun calculateUnclaimedRewards(
        records: Map<String, AchievementProgressRecord>,
        alreadyClaimedIds: Set<String>
    ): Pair<Int, Set<String>> {
        var totalWatts = 0
        val newlyClaimed = mutableSetOf<String>()
        AchievementCatalog.allAchievements.forEach { def ->
            val rec = records[def.id]
            if (rec != null && rec.isUnlocked && !rec.rewardClaimed && def.id !in alreadyClaimedIds) {
                totalWatts += def.rarity.wattReward
                newlyClaimed += def.id
            }
        }
        return totalWatts to newlyClaimed
    }
}
