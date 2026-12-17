package com.pkwalker.shared.engine

import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.TmHmCatalog
import com.pkwalker.shared.progression.EmblemCatalog
import com.pkwalker.shared.model.Course
import com.pkwalker.shared.model.PokemonType
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerMood
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState
import kotlin.math.abs
import kotlin.random.Random

data class StepUpdateResult(
    val session: StrollSession,
    val wattsGained: Int,
    val xpGained: Long
)

sealed interface WakeGiftResult {
    val session: StrollSession

    data class ItemGift(
        val item: WalkerItem,
        val tableIndex: Int,
        override val session: StrollSession
    ) : WakeGiftResult

    data class WattsGift(
        val wattsAwarded: Int,
        val fromFullBagFallback: Boolean,
        override val session: StrollSession
    ) : WakeGiftResult

    data class BoredComment(
        val message: String,
        override val session: StrollSession
    ) : WakeGiftResult

    data class Cooldown(
        val remainingMinutes: Int,
        override val session: StrollSession
    ) : WakeGiftResult

    data class NoEvent(
        override val session: StrollSession,
        val message: String = ""
    ) : WakeGiftResult
}

enum class RadarBattleAction {
    ATTACK,
    EVADE,
    THROW_BALL
}

enum class WildRadarMove {
    ATTACK,
    EVADE,
    FLEE
}

data class PokeRadarBattleState(
    val wildPokemon: WalkerPokemon,
    val wildHp: Int = 4,
    val maxWildHp: Int = 4,
    val partnerHp: Int = 4,
    val maxPartnerHp: Int = 4,
    val weatherBoosted: Boolean = false,
    val finished: Boolean = false,
    val caught: Boolean = false,
    val message: String = "A wild visitor appeared!"
)

sealed interface RadarStartResult {
    data class Ready(
        val updatedSession: StrollSession,
        val targetPatchIndex: Int,
        val battle: PokeRadarBattleState
    ) : RadarStartResult

    data class Unavailable(val reason: String) : RadarStartResult
}

data class DowsingState(
    val patchCount: Int = 6,
    val hiddenPatchIndex: Int,
    val triesRemaining: Int = 2,
    val candidateItem: WalkerItem,
    val finished: Boolean = false,
    val won: Boolean = false,
    val feedback: String = "Select a grass patch!"
)

sealed interface DowsingStartResult {
    data class Ready(
        val updatedSession: StrollSession,
        val state: DowsingState
    ) : DowsingStartResult

    data class Unavailable(val reason: String) : DowsingStartResult
}

data class StrollRewardSummary(
    val updatedPartner: WalkerPokemon?,
    val caughtVisitors: List<WalkerPokemon>,
    val foundItems: List<WalkerItem>,
    val stepsWalked: Int,
    val xpApplied: Long,
    val levelsGained: Int
)

object PkWalkerEngine {
    const val STEPS_PER_WATT = 20
    const val RADAR_COST_WATTS = 10
    const val DOWSING_COST_WATTS = 3
    const val MAX_CAUGHT_VISITORS = 3
    const val MAX_FOUND_ITEMS = 3

    const val ONE_HOUR_MS = 60L * 60L * 1000L
    const val GIFT_TRIGGER_CHANCE_PERCENT = 40
    const val FULL_BAG_GIFT_WATTS = 50
    const val MIN_STEPS_FOR_ITEM_GIFT = 500
    const val BORED_STEP_THRESHOLD = 50

    const val SHINY_ODDS_BASE = 4096
    const val SHINY_ODDS_HIGH_STEPS = 1024
    const val SHINY_BOOST_STEP_THRESHOLD = 10_000
    const val INCENSE_BOOST_CHANCE_PERCENT = 60

    fun maxVisitorsFor(session: StrollSession): Int =
        EmblemCatalog.strollCapacityFor(session.unlockedEmblemsCount)

    fun maxItemsFor(session: StrollSession): Int =
        EmblemCatalog.strollCapacityFor(session.unlockedEmblemsCount)

    private fun effectiveGiftAnchorMs(session: StrollSession): Long =
        maxOf(session.lastGiftOrBoredEpochMs, session.strollStartedAtEpochMs)

    private fun isGiftCooldownActive(anchorMs: Long, nowEpochMs: Long): Boolean {
        if (anchorMs <= 0L) return false
        val elapsed = nowEpochMs - anchorMs
        // Any elapsed < 60m (including small negative values from phone/watch clock skew) stays on cooldown.
        return elapsed < ONE_HOUR_MS && elapsed > -(24L * ONE_HOUR_MS)
    }

    fun isGiftCheckReady(
        session: StrollSession,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (session.activePokemon == null) return false
        val anchor = effectiveGiftAnchorMs(session)
        if (anchor <= 0L) return true
        return !isGiftCooldownActive(anchor, nowEpochMs)
    }

    fun giftCooldownRemainingMinutes(
        session: StrollSession,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Int {
        if (session.activePokemon == null) return 0
        val anchor = effectiveGiftAnchorMs(session)
        if (!isGiftCooldownActive(anchor, nowEpochMs)) return 0
        val elapsed = (nowEpochMs - anchor).coerceAtLeast(0L)
        return (((ONE_HOUR_MS - elapsed) + 59_999L) / 60_000L).toInt().coerceIn(1, 60)
    }

    fun applySteps(
        session: StrollSession,
        deltaSteps: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): StepUpdateResult {
        if (deltaSteps <= 0) {
            return StepUpdateResult(session = session, wattsGained = 0, xpGained = 0L)
        }

        val previousTotalForWatts = session.stepsThisStroll
        val newStepsThisStroll = previousTotalForWatts + deltaSteps
        val wattsBefore = previousTotalForWatts / STEPS_PER_WATT
        val wattsAfter = newStepsThisStroll / STEPS_PER_WATT
        val wattsGained = (wattsAfter - wattsBefore).coerceAtLeast(0)

        val partner = session.activePokemon
        val xpGained = if (partner != null) deltaSteps.toLong() else 0L
        val newXpEarned = session.xpEarnedThisStroll + xpGained

        val pendingLevels = if (partner != null) {
            computePendingLevelUps(
                partner = partner,
                xpEarnedThisStroll = newXpEarned,
                uncapped = session.uncappedXpMode
            )
        } else {
            0
        }

        val hourBucket = nowEpochMs / ONE_HOUR_MS
        val newHourSteps = if (session.currentHourBucket == hourBucket) {
            session.stepsInCurrentHour + deltaSteps
        } else {
            deltaSteps
        }
        val startedAt = if (session.strollStartedAtEpochMs > 0L) session.strollStartedAtEpochMs else nowEpochMs

        val weatherAligned = partner != null &&
            session.weather.enabled &&
            isWeatherAligned(session.weather, partner.types)

        val newMood = when {
            weatherAligned -> WalkerMood.ENERGETIC
            deltaSteps >= 250 -> WalkerMood.HAPPY
            newStepsThisStroll % 1000 < deltaSteps -> WalkerMood.CURIOUS
            else -> session.mood
        }

        val eventMessage = when {
            weatherAligned -> "${partner?.nickname ?: "Partner"} loves the ${session.weather.condition.label}!"
            wattsGained > 0 -> "+$wattsGained W earned ($newStepsThisStroll steps)"
            else -> session.lastEventText
        }

        // Friendship never increases mid-stroll (only when returning from a stroll).
        val updated = session.copy(
            stepsThisStroll = newStepsThisStroll,
            totalStepsToday = session.totalStepsToday + deltaSteps,
            lifetimeSteps = session.lifetimeSteps + deltaSteps,
            watts = session.watts + wattsGained,
            lifetimeWatts = session.lifetimeWatts + wattsGained,
            xpEarnedThisStroll = newXpEarned,
            pendingLevelUps = pendingLevels,
            mood = newMood,
            lastEventText = eventMessage,
            strollStartedAtEpochMs = startedAt,
            currentHourBucket = hourBucket,
            stepsInCurrentHour = newHourSteps,
            updatedAtEpochMs = nowEpochMs
        )

        return StepUpdateResult(
            session = updated,
            wattsGained = wattsGained,
            xpGained = xpGained
        )
    }

    /**
     * Evaluates the authentic wake-up Gift / Bored mechanic:
     * - Enforces a 60-minute cooldown since the last gift or bored comment.
     * - Has a 40% chance of triggering when woken.
     * - If >= 500 steps in the current hour: gifts an item from index 0..8 of the current route's
     *   10-item table (sorted descending by step requirement; index 9 is never gifted; Dowsing
     *   step thresholds are ignored). If the player already holds 3 items, awards +50 Watts instead.
     * - Otherwise checks partner friendship (>= 250 -> 50W, >= 200 -> 30W, >= 150 -> 20W,
     *   >= 100 -> 10W; wild-caught visitors have 70 friendship so they do not qualify).
     * - If strolling >= 1 hour and < 50 steps in the current hour (and no friendship gift),
     *   triggers a bored comment and applies the 60-minute cooldown.
     */
    fun evaluateWakeGift(
        session: StrollSession,
        nowEpochMs: Long = System.currentTimeMillis(),
        rng: Random = Random.Default
    ): WakeGiftResult {
        val partner = session.activePokemon ?: return WakeGiftResult.NoEvent(
            session = session,
            message = "Send a companion on a stroll first."
        )

        val anchor = effectiveGiftAnchorMs(session)
        if (isGiftCooldownActive(anchor, nowEpochMs)) {
            val elapsed = (nowEpochMs - anchor).coerceAtLeast(0L)
            val remainingMin = (((ONE_HOUR_MS - elapsed) + 59_999L) / 60_000L).toInt().coerceIn(1, 60)
            return WakeGiftResult.Cooldown(remainingMin, session)
        }

        if (rng.nextInt(100) >= GIFT_TRIGGER_CHANCE_PERCENT) {
            val msg = "${partner.nickname} looked around, but didn't find a gift this time."
            val updated = session.copy(
                lastGiftOrBoredEpochMs = nowEpochMs,
                lastGiftSummary = msg,
                lastEventText = msg,
                updatedAtEpochMs = nowEpochMs
            )
            return WakeGiftResult.NoEvent(updated, msg)
        }

        val currentBucket = nowEpochMs / ONE_HOUR_MS
        val stepsThisHour = if (session.currentHourBucket == currentBucket) session.stepsInCurrentHour else 0
        val strolledAtLeastHour = session.strollStartedAtEpochMs > 0L &&
            (nowEpochMs - session.strollStartedAtEpochMs) >= ONE_HOUR_MS

        if (stepsThisHour >= MIN_STEPS_FOR_ITEM_GIFT) {
            val maxItems = maxItemsFor(session)
            if (session.foundItems.size >= maxItems) {
                val msg = "Bag full! ${partner.nickname} gave +$FULL_BAG_GIFT_WATTS W!"
                val updated = session.copy(
                    watts = session.watts + FULL_BAG_GIFT_WATTS,
                    lifetimeWatts = session.lifetimeWatts + FULL_BAG_GIFT_WATTS,
                    lastGiftOrBoredEpochMs = nowEpochMs,
                    lastGiftSummary = msg,
                    mood = WalkerMood.HAPPY,
                    lastEventText = msg,
                    updatedAtEpochMs = nowEpochMs
                )
                return WakeGiftResult.WattsGift(FULL_BAG_GIFT_WATTS, fromFullBagFallback = true, updated)
            }

            val course = CourseCatalog.findById(session.courseId)
            val orderedTable = course.itemPool.sortedByDescending { it.minSteps }
            val index = giftTableIndexForHourlySteps(stepsThisHour)
                .coerceIn(0, (orderedTable.size - 2).coerceAtLeast(0)) // index 9 (last) never gifted
            val tmRoll = rng.nextInt(100)
            val giftedItem = if (tmRoll in 80..99) {
                TmHmCatalog.pickGiftTmHm(course, stepsThisHour, rng)
            } else {
                val drop = orderedTable[index]
                WalkerItem(drop.itemId, drop.name, drop.category, 1)
            }
            val msg = "${partner.nickname} gifted ${giftedItem.name}!"
            val updated = session.copy(
                foundItems = session.foundItems + giftedItem,
                lastGiftOrBoredEpochMs = nowEpochMs,
                lastGiftSummary = msg,
                mood = WalkerMood.HAPPY,
                lastEventText = msg,
                updatedAtEpochMs = nowEpochMs
            )
            return WakeGiftResult.ItemGift(giftedItem, index, updated)
        }

        // Under 500 steps this hour -> check friendship thresholds (>= 100) before bored comment
        val friendshipWatts = wattsForFriendship(partner.friendship)
        if (friendshipWatts > 0) {
            val msg = "${partner.nickname} shared +$friendshipWatts W!"
            val updated = session.copy(
                watts = session.watts + friendshipWatts,
                lifetimeWatts = session.lifetimeWatts + friendshipWatts,
                lastGiftOrBoredEpochMs = nowEpochMs,
                lastGiftSummary = msg,
                mood = WalkerMood.HAPPY,
                lastEventText = msg,
                updatedAtEpochMs = nowEpochMs
            )
            return WakeGiftResult.WattsGift(friendshipWatts, fromFullBagFallback = false, updated)
        }

        if (strolledAtLeastHour && stepsThisHour < BORED_STEP_THRESHOLD) {
            val msg = "${partner.nickname} looks bored..."
            val updated = session.copy(
                lastGiftOrBoredEpochMs = nowEpochMs,
                lastGiftSummary = msg,
                mood = WalkerMood.SLEEPY,
                lastEventText = msg,
                updatedAtEpochMs = nowEpochMs
            )
            return WakeGiftResult.BoredComment(msg, updated)
        }

        val noGiftMsg = "${partner.nickname} didn't find a gift yet — walk 500+ steps/hr or build bond!"
        val updatedNoEvent = session.copy(
            lastGiftOrBoredEpochMs = nowEpochMs,
            lastGiftSummary = noGiftMsg,
            lastEventText = noGiftMsg,
            updatedAtEpochMs = nowEpochMs
        )
        return WakeGiftResult.NoEvent(updatedNoEvent, noGiftMsg)
    }

    fun giftTableIndexForHourlySteps(stepsInCurrentHour: Int): Int = when {
        stepsInCurrentHour >= 5000 -> 0
        stepsInCurrentHour >= 4000 -> 1
        stepsInCurrentHour >= 3000 -> 2
        stepsInCurrentHour >= 2500 -> 3
        stepsInCurrentHour >= 2000 -> 4
        stepsInCurrentHour >= 1500 -> 5
        stepsInCurrentHour >= 1000 -> 6
        stepsInCurrentHour >= 750 -> 7
        else -> 8
    }

    fun wattsForFriendship(friendship: Int): Int = when {
        friendship >= 250 -> 50
        friendship >= 200 -> 30
        friendship >= 150 -> 20
        friendship >= 100 -> 10
        else -> 0
    }

    fun startPokeRadar(
        session: StrollSession,
        rng: Random = Random.Default
    ): RadarStartResult {
        if (session.activePokemon == null) {
            return RadarStartResult.Unavailable("Send a companion on a stroll first before using PK Radar.")
        }
        if (session.watts < RADAR_COST_WATTS) {
            return RadarStartResult.Unavailable("Need $RADAR_COST_WATTS W for PK Radar.")
        }
        val maxVisitors = maxVisitorsFor(session)
        if (session.caughtVisitors.size >= maxVisitors) {
            return RadarStartResult.Unavailable("Visitor slots full (max $maxVisitors). Return stroll first.")
        }

        val course = CourseCatalog.findById(session.courseId)
        val pool = CourseCatalog.effectiveWildPool(course)
        val incenseTarget = if (session.activeIncenseSpeciesId != null && session.activeIncenseCourseId == course.id) {
            pool.firstOrNull { it.speciesId == session.activeIncenseSpeciesId }
        } else {
            null
        }
        val incenseTriggered = incenseTarget != null && rng.nextInt(100) < INCENSE_BOOST_CHANCE_PERCENT
        val encounter = if (incenseTriggered) {
            incenseTarget!!
        } else {
            pickWeightedEncounter(
                course = course,
                steps = session.stepsThisStroll,
                weather = session.weather,
                lastSpeciesId = session.caughtVisitors.lastOrNull()?.speciesId,
                rng = rng
            )
        }
        val shinyDenominator = if (session.stepsThisStroll >= SHINY_BOOST_STEP_THRESHOLD) {
            SHINY_ODDS_HIGH_STEPS
        } else {
            SHINY_ODDS_BASE
        }
        val shinyRoll = rng.nextInt(shinyDenominator) == 0
        // Wild visitors caught on a route always join with 70 friendship and user's current OT.
        val wild = NationalDexCatalog.createPokemon(
            dexNumber = encounter.speciesId,
            level = encounter.level,
            isShiny = shinyRoll,
            source = "PK Radar (${course.name})",
            otName = session.trainerOtName,
            otId = session.trainerTid,
            otSecretId = session.trainerSid,
            rng = rng
        ).copy(friendship = 70)
        val weatherBoosted = session.weather.enabled && isWeatherAligned(session.weather, wild.types)
        val shinyPrefix = if (shinyRoll) "★ Sparkling " else ""
        val incensePrefix = if (incenseTriggered) "Incense lured " else ""

        val updatedSession = session.copy(
            watts = session.watts - RADAR_COST_WATTS,
            mood = WalkerMood.CURIOUS,
            seenSpeciesIds = session.seenSpeciesIds + wild.speciesId,
            lastEventText = if (incenseTriggered) {
                "Incense lured ${if (shinyRoll) "★ shiny " else ""}${wild.speciesName}!"
            } else {
                "Spotted ${if (shinyRoll) "★ shiny " else "wild "}${wild.speciesName}!"
            }
        )

        return RadarStartResult.Ready(
            updatedSession = updatedSession,
            targetPatchIndex = rng.nextInt(4),
            battle = PokeRadarBattleState(
                wildPokemon = wild,
                weatherBoosted = weatherBoosted,
                message = if (weatherBoosted) {
                    "${incensePrefix}${shinyPrefix}${wild.speciesName} boosted by ${session.weather.condition.label}!"
                } else {
                    "${incensePrefix}${shinyPrefix}Wild ${wild.speciesName} (Lv.${wild.level}) appeared!"
                }
            )
        )
    }

    fun catchChanceForHp(wildHp: Int): Double = when (wildHp.coerceIn(1, 4)) {
        4 -> 0.1756
        3 -> 0.2875
        2 -> 0.4930
        else -> 0.9127
    }

    fun stepRadarBattle(
        state: PokeRadarBattleState,
        action: RadarBattleAction,
        rng: Random = Random.Default,
        forcedWildMove: WildRadarMove? = null
    ): PokeRadarBattleState {
        if (state.finished) return state

        if (action == RadarBattleAction.THROW_BALL) {
            val catchChance = catchChanceForHp(state.wildHp)
            val caught = rng.nextDouble() < catchChance
            return if (caught) {
                state.copy(
                    finished = true,
                    caught = true,
                    message = "Gotcha! ${state.wildPokemon.speciesName} joined!"
                )
            } else {
                val flee = rng.nextInt(100) < 30
                if (flee) {
                    state.copy(
                        finished = true,
                        caught = false,
                        message = "Oh no! ${state.wildPokemon.speciesName} broke free & fled!"
                    )
                } else {
                    state.copy(
                        message = "${state.wildPokemon.speciesName} broke free! Try weakening it."
                    )
                }
            }
        }

        val wildMove = forcedWildMove ?: when (val roll = rng.nextInt(100)) {
            in 0..49 -> WildRadarMove.ATTACK
            in 50..79 -> WildRadarMove.EVADE
            else -> WildRadarMove.FLEE
        }

        return when (action) {
            RadarBattleAction.ATTACK -> when (wildMove) {
                WildRadarMove.ATTACK -> {
                    // Both Attack: your companion hits first for 1 HP.
                    val newWildHp = (state.wildHp - 1).coerceAtLeast(0)
                    if (newWildHp == 0) {
                        state.copy(
                            wildHp = 0,
                            finished = true,
                            caught = false,
                            message = "Wild ${state.wildPokemon.speciesName} fainted!"
                        )
                    } else {
                        val newPartnerHp = (state.partnerHp - 1).coerceAtLeast(0)
                        if (newPartnerHp == 0) {
                            state.copy(
                                wildHp = newWildHp,
                                partnerHp = 0,
                                finished = true,
                                caught = false,
                                message = "Both attacked! Partner got tired & ${state.wildPokemon.speciesName} fled."
                            )
                        } else {
                            state.copy(
                                wildHp = newWildHp,
                                partnerHp = newPartnerHp,
                                message = "Both attacked (-1 HP each)! Wild HP $newWildHp/${state.maxWildHp}"
                            )
                        }
                    }
                }

                WildRadarMove.EVADE -> {
                    // You Attack, Wild Evades: your attack misses and the wild counterattacks for 1 HP.
                    val newPartnerHp = (state.partnerHp - 1).coerceAtLeast(0)
                    if (newPartnerHp == 0) {
                        state.copy(
                            partnerHp = 0,
                            finished = true,
                            caught = false,
                            message = "Wild evaded & countered! Partner got tired & ${state.wildPokemon.speciesName} fled."
                        )
                    } else {
                        state.copy(
                            partnerHp = newPartnerHp,
                            message = "${state.wildPokemon.speciesName} evaded & countered (-1 HP)!"
                        )
                    }
                }

                WildRadarMove.FLEE -> {
                    // You Attack, Wild Flees: critical chase for 2 HP, while wild hits you for 1 HP.
                    val newWildHp = (state.wildHp - 2).coerceAtLeast(0)
                    val newPartnerHp = (state.partnerHp - 1).coerceAtLeast(0)
                    when {
                        newWildHp == 0 -> state.copy(
                            wildHp = 0,
                            partnerHp = newPartnerHp,
                            finished = true,
                            caught = false,
                            message = "Critical chase (-2 HP)! Wild ${state.wildPokemon.speciesName} fainted!"
                        )
                        newPartnerHp == 0 -> state.copy(
                            wildHp = newWildHp,
                            partnerHp = 0,
                            finished = true,
                            caught = false,
                            message = "Chased (-2 HP), took -1 HP! Partner got tired & wild fled."
                        )
                        else -> state.copy(
                            wildHp = newWildHp,
                            partnerHp = newPartnerHp,
                            message = "Wild tried to flee! Chased for -2 HP (took -1 HP). Wild HP $newWildHp/${state.maxWildHp}"
                        )
                    }
                }
            }

            RadarBattleAction.EVADE -> when (wildMove) {
                WildRadarMove.ATTACK -> {
                    // You Evade, Wild Attacks: dodge and counterattack for 1 HP without taking damage.
                    val newWildHp = (state.wildHp - 1).coerceAtLeast(0)
                    if (newWildHp == 0) {
                        state.copy(
                            wildHp = 0,
                            finished = true,
                            caught = false,
                            message = "Evaded & countered! Wild ${state.wildPokemon.speciesName} fainted!"
                        )
                    } else {
                        state.copy(
                            wildHp = newWildHp,
                            message = "Evaded & countered (-1 HP)! Wild HP $newWildHp/${state.maxWildHp}"
                        )
                    }
                }

                WildRadarMove.EVADE -> {
                    // Both Evade: staredown with 0 HP damage dealt.
                    state.copy(message = "Staredown! Neither side took damage.")
                }

                WildRadarMove.FLEE -> {
                    state.copy(
                        finished = true,
                        caught = false,
                        message = "You evaded and ${state.wildPokemon.speciesName} slipped away!"
                    )
                }
            }

            RadarBattleAction.THROW_BALL -> state
        }
    }

    fun commitCaughtVisitor(session: StrollSession, visitor: WalkerPokemon): StrollSession {
        if (session.caughtVisitors.size >= maxVisitorsFor(session)) return session
        val incenseDone = session.activeIncenseSpeciesId != null && visitor.speciesId == session.activeIncenseSpeciesId
        return session.copy(
            caughtVisitors = session.caughtVisitors + visitor.copy(friendship = 70),
            caughtCourseSpeciesIds = session.caughtCourseSpeciesIds + visitor.speciesId,
            activeIncenseSpeciesId = if (incenseDone) null else session.activeIncenseSpeciesId,
            activeIncenseCourseId = if (incenseDone) null else session.activeIncenseCourseId,
            mood = WalkerMood.HAPPY,
            lastEventText = if (incenseDone) {
                "Befriended ${visitor.speciesName}! Route Incense complete!"
            } else {
                "Befriended ${visitor.speciesName}!"
            }
        )
    }

    fun startDowsing(
        session: StrollSession,
        rng: Random = Random.Default
    ): DowsingStartResult {
        if (session.watts < DOWSING_COST_WATTS) {
            return DowsingStartResult.Unavailable("Need $DOWSING_COST_WATTS W for Dowsing.")
        }
        val maxItems = maxItemsFor(session)
        if (session.foundItems.size >= maxItems) {
            return DowsingStartResult.Unavailable("Item bag full (max $maxItems). Return stroll first.")
        }

        val course = CourseCatalog.findById(session.courseId)
        val bucket = rng.nextInt(100)
        val drop = when {
            bucket < 45 -> pickWeightedItem(course, session.stepsThisStroll, rng)
            bucket < 80 -> {
                val heldPool = ItemCatalog.dowsingBonusDrops(course, session.stepsThisStroll)
                pickWeightedFromList(heldPool, rng)
            }
            else -> {
                val tmPool = TmHmCatalog.dowsingDrops(course, session.stepsThisStroll)
                pickWeightedFromList(tmPool, rng)
            }
        }
        val item = WalkerItem(drop.itemId, drop.name, drop.category, 1)
        val updated = session.copy(
            watts = session.watts - DOWSING_COST_WATTS,
            mood = WalkerMood.CURIOUS,
            lastEventText = "Dowsing for treasure..."
        )

        return DowsingStartResult.Ready(
            updatedSession = updated,
            state = DowsingState(
                hiddenPatchIndex = rng.nextInt(6),
                candidateItem = item
            )
        )
    }

    fun probeDowsingPatch(state: DowsingState, chosenIndex: Int): DowsingState {
        if (state.finished || state.triesRemaining <= 0) return state

        if (chosenIndex == state.hiddenPatchIndex) {
            return state.copy(
                finished = true,
                won = true,
                triesRemaining = state.triesRemaining - 1,
                feedback = "Found ${state.candidateItem.name}!"
            )
        }

        val remaining = state.triesRemaining - 1
        if (remaining <= 0) {
            return state.copy(
                finished = true,
                won = false,
                triesRemaining = 0,
                feedback = "Nothing found this time."
            )
        }

        val distance = abs(chosenIndex - state.hiddenPatchIndex)
        val hint = if (distance == 1) "It's near!" else "It's far away..."
        return state.copy(
            triesRemaining = remaining,
            feedback = hint
        )
    }

    fun commitFoundItem(session: StrollSession, item: WalkerItem): StrollSession {
        if (session.foundItems.size >= maxItemsFor(session)) return session
        return session.copy(
            foundItems = session.foundItems + item,
            mood = WalkerMood.HAPPY,
            lastEventText = "Found ${item.name}!"
        )
    }

    fun completeStroll(session: StrollSession): StrollRewardSummary {
        val partner = session.activePokemon
        val levelsApplied: Int
        val updatedPartner: WalkerPokemon?

        if (partner != null) {
            val meta = NationalDexCatalog.lookup(partner.speciesId)
            val maxAllowedLevel = if (session.uncappedXpMode) 100 else (partner.level + 1).coerceAtMost(100)
            val totalExp = partner.experience + session.xpEarnedThisStroll
            var computedLevel = partner.level
            while (computedLevel < maxAllowedLevel &&
                totalExp >= NationalDexCatalog.expForLevel(computedLevel + 1, meta.growthRate)
            ) {
                computedLevel++
            }
            val cappedExp = if (!session.uncappedXpMode && computedLevel >= maxAllowedLevel) {
                val nextCeiling = NationalDexCatalog.expForLevel((maxAllowedLevel + 1).coerceAtMost(100), meta.growthRate)
                totalExp.coerceAtMost((nextCeiling - 1L).coerceAtLeast(partner.experience))
            } else {
                totalExp
            }
            levelsApplied = (computedLevel - partner.level).coerceAtLeast(0)
            // Friendship increases only when returning from a stroll.
            val friendshipGain = (session.stepsThisStroll / 200).coerceIn(0, 60)
            updatedPartner = partner.copy(
                level = computedLevel,
                experience = cappedExp,
                friendship = (partner.friendship + friendshipGain).coerceAtMost(255),
                stepsWalkedWith = partner.stepsWalkedWith + session.stepsThisStroll.toLong()
            )
        } else {
            levelsApplied = 0
            updatedPartner = null
        }

        return StrollRewardSummary(
            updatedPartner = updatedPartner,
            caughtVisitors = session.caughtVisitors,
            foundItems = session.foundItems,
            stepsWalked = session.stepsThisStroll,
            xpApplied = session.xpEarnedThisStroll,
            levelsGained = levelsApplied
        )
    }

    fun isWeatherAligned(weather: WeatherState, types: List<PokemonType>): Boolean {
        if (!weather.enabled) return false
        val favoredTypes = when (weather.condition) {
            WeatherCondition.CLEAR -> setOf(PokemonType.FIRE, PokemonType.GRASS, PokemonType.GROUND)
            WeatherCondition.CLOUDY -> setOf(PokemonType.NORMAL, PokemonType.FAIRY, PokemonType.FIGHTING)
            WeatherCondition.RAIN -> setOf(PokemonType.WATER, PokemonType.ELECTRIC, PokemonType.BUG)
            WeatherCondition.STORM -> setOf(PokemonType.ELECTRIC, PokemonType.DRAGON, PokemonType.FLYING)
            WeatherCondition.SNOW -> setOf(PokemonType.ICE, PokemonType.STEEL)
            WeatherCondition.FOG -> setOf(PokemonType.GHOST, PokemonType.DARK, PokemonType.PSYCHIC)
            WeatherCondition.NIGHT_CLEAR -> setOf(PokemonType.DARK, PokemonType.GHOST, PokemonType.PSYCHIC)
        }
        return types.any { it in favoredTypes }
    }

    /**
     * Merges a local and incoming synced [StrollSession] without ping-pong loops.
     * Active stroll state comes from whichever snapshot has the newer timestamp,
     * while lifetime and discovery counters remain monotonically non-decreasing.
     */
    fun mergeSyncedSession(local: StrollSession, incoming: StrollSession): StrollSession {
        val base = if (incoming.updatedAtEpochMs >= local.updatedAtEpochMs) incoming else local
        val (mergedHealthDay, mergedHealthDaily) = when {
            local.lastHealthEpochDay > incoming.lastHealthEpochDay ->
                local.lastHealthEpochDay to local.lastHealthDailySteps
            incoming.lastHealthEpochDay > local.lastHealthEpochDay ->
                incoming.lastHealthEpochDay to incoming.lastHealthDailySteps
            else ->
                local.lastHealthEpochDay to maxOf(local.lastHealthDailySteps, incoming.lastHealthDailySteps)
        }
        val maxPhoneEarned = maxOf(local.phoneWattsEarned, incoming.phoneWattsEarned)
        val maxPhoneSpent = maxOf(local.phoneWattsSpent, incoming.phoneWattsSpent)
        val missingPhoneEarned = (maxPhoneEarned - base.phoneWattsEarned).coerceAtLeast(0L)
        val missingPhoneSpent = (maxPhoneSpent - base.phoneWattsSpent).coerceAtLeast(0L)
        val reconciledWatts = (base.watts.toLong() + missingPhoneEarned - missingPhoneSpent)
            .coerceAtLeast(0L)
            .toInt()
        val mergedLastGiftMs = maxOf(local.lastGiftOrBoredEpochMs, incoming.lastGiftOrBoredEpochMs)
        val mergedLastGiftSummary = when {
            local.lastGiftOrBoredEpochMs > incoming.lastGiftOrBoredEpochMs -> local.lastGiftSummary
            incoming.lastGiftOrBoredEpochMs > local.lastGiftOrBoredEpochMs -> incoming.lastGiftSummary
            else -> base.lastGiftSummary
        }
        val mergedCaughtIds = local.caughtCourseSpeciesIds + incoming.caughtCourseSpeciesIds +
            base.caughtVisitors.map { it.speciesId }
        val incenseSatisfied = base.activeIncenseSpeciesId != null && (
            base.activeIncenseCourseId != base.courseId ||
                base.caughtVisitors.any { it.speciesId == base.activeIncenseSpeciesId }
            )
        return base.copy(
            watts = reconciledWatts,
            phoneWattsEarned = maxPhoneEarned,
            phoneWattsSpent = maxPhoneSpent,
            lastGiftOrBoredEpochMs = mergedLastGiftMs,
            lastGiftSummary = mergedLastGiftSummary,
            lifetimeSteps = maxOf(local.lifetimeSteps, incoming.lifetimeSteps),
            lifetimeWatts = maxOf(local.lifetimeWatts, incoming.lifetimeWatts),
            totalCompanionSeconds = maxOf(local.totalCompanionSeconds, incoming.totalCompanionSeconds),
            totalVisitorsCaught = maxOf(local.totalVisitorsCaught, incoming.totalVisitorsCaught),
            rareVisitorsCaught = maxOf(local.rareVisitorsCaught, incoming.rareVisitorsCaught),
            legendaryEncountered = maxOf(local.legendaryEncountered, incoming.legendaryEncountered),
            shinyEncountered = maxOf(local.shinyEncountered, incoming.shinyEncountered),
            totalItemsFound = maxOf(local.totalItemsFound, incoming.totalItemsFound),
            totalGiftsReceived = maxOf(local.totalGiftsReceived, incoming.totalGiftsReceived),
            unlockedEmblemsCount = maxOf(local.unlockedEmblemsCount, incoming.unlockedEmblemsCount),
            seenSpeciesIds = local.seenSpeciesIds + incoming.seenSpeciesIds,
            caughtCourseSpeciesIds = mergedCaughtIds,
            activeIncenseSpeciesId = if (incenseSatisfied) null else base.activeIncenseSpeciesId,
            activeIncenseCourseId = if (incenseSatisfied) null else base.activeIncenseCourseId,
            lastHealthDailySteps = mergedHealthDaily,
            lastHealthEpochDay = mergedHealthDay,
            updatedAtEpochMs = maxOf(local.updatedAtEpochMs, incoming.updatedAtEpochMs)
        )
    }

    private fun computePendingLevelUps(
        partner: WalkerPokemon,
        xpEarnedThisStroll: Long,
        uncapped: Boolean
    ): Int {
        val meta = NationalDexCatalog.lookup(partner.speciesId)
        val totalExp = partner.experience + xpEarnedThisStroll
        var level = partner.level
        val cap = if (uncapped) 100 else (partner.level + 1).coerceAtMost(100)
        while (level < cap && totalExp >= NationalDexCatalog.expForLevel(level + 1, meta.growthRate)) {
            level++
        }
        return (level - partner.level).coerceAtLeast(0)
    }

    private fun pickWeightedEncounter(
        course: Course,
        steps: Int,
        weather: WeatherState,
        lastSpeciesId: Int?,
        rng: Random
    ) = run {
        val pool = CourseCatalog.effectiveWildPool(course)
        val eligible = pool.filter { steps >= it.minSteps }
            .ifEmpty { pool }
        val weighted = eligible.map { enc ->
            val meta = NationalDexCatalog.lookup(enc.speciesId)
            val bonus = if (weather.enabled && isWeatherAligned(weather, meta.types)) 10 else 0
            val baseWeight = enc.weight + bonus
            val adjusted = if (eligible.size > 1 && enc.speciesId == lastSpeciesId) {
                (baseWeight / 2).coerceAtLeast(1)
            } else {
                baseWeight
            }
            enc to adjusted
        }
        val total = weighted.sumOf { it.second }.coerceAtLeast(1)
        var roll = rng.nextInt(total)
        for ((enc, w) in weighted) {
            roll -= w
            if (roll < 0) return@run enc
        }
        eligible.first()
    }

    private fun pickWeightedItem(
        course: Course,
        steps: Int,
        rng: Random
    ) = run {
        val eligible = course.itemPool.filter { steps >= it.minSteps }
            .ifEmpty { course.itemPool }
        pickWeightedFromList(eligible, rng)
    }

    private fun pickWeightedFromList(
        eligible: List<com.pkwalker.shared.model.CourseItemDrop>,
        rng: Random
    ): com.pkwalker.shared.model.CourseItemDrop {
        val total = eligible.sumOf { it.weight }.coerceAtLeast(1)
        var roll = rng.nextInt(total)
        for (drop in eligible) {
            roll -= drop.weight
            if (roll < 0) return drop
        }
        return eligible.first()
    }
}
