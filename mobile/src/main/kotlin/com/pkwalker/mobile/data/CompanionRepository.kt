package com.pkwalker.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pkwalker.mobile.transfer.ConsoleConnectionProfile
import com.pkwalker.mobile.widget.PkWalkerWidgetProvider
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementEngine
import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarBattleAction
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.StepCounterDeltaCalculator
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.AchievementSyncPayload
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.ReturnStrollPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlin.math.max

private val Context.mobileDataStore: DataStore<Preferences> by preferencesDataStore(name = "pkwalker_mobile")

@Serializable
enum class AppColorSchemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Auto")
}

@Serializable
data class CompanionState(
    val pcBox: List<WalkerPokemon> = NationalDexCatalog.defaultStarterBox(),
    val bagItems: List<WalkerItem> = emptyList(),
    val watchSession: StrollSession = StrollSession(),
    val weather: WeatherState = WeatherState(enabled = false),
    val theme: DisplayTheme = DisplayTheme.FULL_COLOR,
    val appColorSchemeMode: AppColorSchemeMode = AppColorSchemeMode.DARK,
    val selectedCourseId: String = "refreshing_field",
    val unlockAllCourses: Boolean = false,
    val parkResidentIds: List<String> = emptyList(),
    val parkHabitatId: String = "sunlit_meadow",
    val ftpProfile: ConsoleConnectionProfile = ConsoleConnectionProfile(),
    val importedSpriteCount: Int = 0,
    val spritePackVersion: Int = 0,
    val achievements: Map<String, AchievementProgressRecord> = emptyMap(),
    val watchMetricsSnapshot: AchievementMetrics = AchievementMetrics(),
    val transfersCompletedCount: Int = 0,
    val rareCaughtCount: Int = 0,
    val phoneWalkerModeEnabled: Boolean = false,
    val lastPhoneStepCounterValue: Long = -1L,
    val lastPhoneBootCount: Int = -1,
    val lastPhoneStepTimestampMs: Long = 0L,
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckEpochMs: Long = 0L,
    val latestKnownReleaseTag: String? = null,
    val lastStatusBanner: String = "Checking watch connection..."
)

class CompanionRepository(private val context: Context) {

    private object Keys {
        val STATE_JSON = stringPreferencesKey("companion_state_json")
    }

    val stateFlow: Flow<CompanionState> = context.mobileDataStore.data.map { prefs ->
        val raw = prefs[Keys.STATE_JSON]
        if (raw != null) {
            runCatching { PkWalkerJson.decode<CompanionState>(raw) }.getOrElse { CompanionState() }
        } else {
            CompanionState()
        }
    }

    suspend fun current(): CompanionState = stateFlow.first()

    suspend fun update(transform: (CompanionState) -> CompanionState) {
        context.mobileDataStore.edit { prefs ->
            val current = prefs[Keys.STATE_JSON]?.let {
                runCatching { PkWalkerJson.decode<CompanionState>(it) }.getOrNull()
            } ?: CompanionState()
            val next = evaluateHubAchievements(transform(current))
            prefs[Keys.STATE_JSON] = PkWalkerJson.encode(next)
        }
        PkWalkerWidgetProvider.requestUpdate(context)
    }

    suspend fun addPokemonToBox(pokemon: List<WalkerPokemon>, banner: String) {
        update { state ->
            state.copy(
                pcBox = pokemon + state.pcBox,
                lastStatusBanner = banner
            )
        }
    }

    suspend fun recordTransferEvent(pokemon: List<WalkerPokemon> = emptyList(), banner: String? = null) {
        update { state ->
            val rareBoost = pokemon.count { it.isShiny || it.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS }
            state.copy(
                transfersCompletedCount = state.transfersCompletedCount + 1,
                rareCaughtCount = state.rareCaughtCount + rareBoost,
                lastStatusBanner = banner ?: state.lastStatusBanner
            )
        }
    }

    suspend fun removePokemonFromBox(pokemonId: String) {
        update { state ->
            state.copy(
                pcBox = state.pcBox.filterNot { it.id == pokemonId },
                parkResidentIds = state.parkResidentIds.filterNot { it == pokemonId }
            )
        }
    }

    suspend fun toggleParkResident(pokemon: WalkerPokemon) {
        update { state ->
            val current = state.parkResidentIds
            if (pokemon.id in current) {
                state.copy(
                    parkResidentIds = current.filterNot { it == pokemon.id },
                    lastStatusBanner = "Removed ${pokemon.nickname} from PKPark."
                )
            } else if (current.size >= 30) {
                state.copy(lastStatusBanner = "PKPark is full (30/30 residents). Remove one first.")
            } else {
                state.copy(
                    parkResidentIds = current + pokemon.id,
                    lastStatusBanner = "Added ${pokemon.nickname} to PKPark (${current.size + 1}/30)!"
                )
            }
        }
    }

    suspend fun setParkHabitat(habitatId: String) {
        update { state -> state.copy(parkHabitatId = habitatId) }
    }

    suspend fun updateWatchMirrorSession(session: StrollSession) {
        update { state ->
            val merged = PkWalkerEngine.mergeSyncedSession(state.watchSession, session)
            state.copy(
                watchSession = merged,
                theme = merged.theme,
                selectedCourseId = merged.courseId
            )
        }
    }

    suspend fun setPhoneWalkerMode(enabled: Boolean) {
        update { state ->
            state.copy(
                phoneWalkerModeEnabled = enabled,
                lastPhoneStepCounterValue = -1L,
                lastPhoneBootCount = -1,
                lastPhoneStepTimestampMs = 0L,
                lastStatusBanner = if (enabled) {
                    "Phone Walker Mode ON — steps now track directly on your phone & sync to watch."
                } else {
                    "Phone Walker Mode OFF — Watch is your primary step tracker."
                }
            )
        }
    }

    suspend fun applyPhoneStepCounterReading(
        sensorTotal: Long,
        bootCount: Int
    ): Pair<StrollSession?, Boolean> {
        var pushedSession: StrollSession? = null
        var wattsChanged = false
        update { state ->
            if (!state.phoneWalkerModeEnabled) return@update state
            val now = System.currentTimeMillis()
            val outcome = StepCounterDeltaCalculator.computeDelta(
                previousReading = state.lastPhoneStepCounterValue,
                currentReading = sensorTotal,
                previousBootCount = state.lastPhoneBootCount,
                currentBootCount = bootCount,
                previousTimestampMs = state.lastPhoneStepTimestampMs,
                nowMs = now
            )
            if (outcome.deltaSteps == 0) {
                if (outcome.newBaselineReading == state.lastPhoneStepCounterValue &&
                    outcome.newBootCount == state.lastPhoneBootCount &&
                    outcome.newTimestampMs == state.lastPhoneStepTimestampMs
                ) {
                    return@update state
                }
                return@update state.copy(
                    lastPhoneStepCounterValue = outcome.newBaselineReading,
                    lastPhoneBootCount = outcome.newBootCount,
                    lastPhoneStepTimestampMs = outcome.newTimestampMs
                )
            }
            val timed = accumulateCompanionTime(state.watchSession, now)
            val stepped = PkWalkerEngine.applySteps(timed, outcome.deltaSteps, nowEpochMs = now)
                .session
                .copy(updatedAtEpochMs = now)
            wattsChanged = stepped.watts != state.watchSession.watts
            pushedSession = stepped
            state.copy(
                watchSession = stepped,
                lastPhoneStepCounterValue = outcome.newBaselineReading,
                lastPhoneBootCount = outcome.newBootCount,
                lastPhoneStepTimestampMs = outcome.newTimestampMs
            )
        }
        return pushedSession to wattsChanged
    }

    suspend fun startLocalStroll(pokemon: WalkerPokemon, statusBanner: String): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val current = state.watchSession
            val isLegendary = pokemon.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS
            val nextSession = current.copy(
                activePokemon = pokemon,
                courseId = state.selectedCourseId,
                theme = state.theme,
                weather = state.weather,
                unlockAllCourses = state.unlockAllCourses,
                stepsThisStroll = 0,
                xpEarnedThisStroll = 0L,
                pendingLevelUps = 0,
                caughtVisitors = emptyList(),
                foundItems = emptyList(),
                strollStartedAtEpochMs = now,
                lastCompanionTickEpochMs = now,
                currentHourBucket = now / PkWalkerEngine.ONE_HOUR_MS,
                stepsInCurrentHour = 0,
                lastGiftOrBoredEpochMs = 0L,
                lastGiftSummary = null,
                legendaryEncountered = current.legendaryEncountered + if (isLegendary) 1 else 0,
                shinyEncountered = current.shinyEncountered + if (pokemon.isShiny) 1 else 0,
                lastEventText = "${pokemon.nickname} joined the stroll!",
                updatedAtEpochMs = now
            )
            state.copy(
                watchSession = nextSession,
                lastStatusBanner = statusBanner
            )
        }
        return current().watchSession
    }

    suspend fun checkPhoneWakeGift(nowEpochMs: Long = System.currentTimeMillis()): WakeGiftResult {
        val currentState = current()
        val timed = accumulateCompanionTime(currentState.watchSession, nowEpochMs)
        val result = PkWalkerEngine.evaluateWakeGift(timed, nowEpochMs = nowEpochMs)
        val partnerName = timed.activePokemon?.nickname ?: "Partner"
        val incremented = when (result) {
            is WakeGiftResult.ItemGift -> result.session.copy(
                totalItemsFound = result.session.totalItemsFound + 1,
                totalGiftsReceived = result.session.totalGiftsReceived + 1,
                updatedAtEpochMs = nowEpochMs
            )
            is WakeGiftResult.WattsGift -> result.session.copy(
                totalGiftsReceived = result.session.totalGiftsReceived + 1,
                updatedAtEpochMs = nowEpochMs
            )
            is WakeGiftResult.BoredComment -> result.session.copy(updatedAtEpochMs = nowEpochMs)
            else -> timed.copy(updatedAtEpochMs = nowEpochMs)
        }
        val banner = when (result) {
            is WakeGiftResult.ItemGift -> incremented.lastEventText
            is WakeGiftResult.WattsGift -> incremented.lastEventText
            is WakeGiftResult.BoredComment -> result.message
            is WakeGiftResult.Cooldown -> "Next gift check ready in ~${result.remainingMinutes}m."
            is WakeGiftResult.NoEvent -> "$partnerName is strolling happily!"
        }
        update { state ->
            state.copy(
                watchSession = incremented,
                lastStatusBanner = banner
            )
        }
        val latest = current().watchSession
        return when (result) {
            is WakeGiftResult.ItemGift -> result.copy(session = latest)
            is WakeGiftResult.WattsGift -> result.copy(session = latest)
            is WakeGiftResult.BoredComment -> result.copy(session = latest)
            is WakeGiftResult.Cooldown -> result.copy(session = latest)
            is WakeGiftResult.NoEvent -> result.copy(session = latest)
        }
    }

    suspend fun startPhoneRadar(): RadarStartResult {
        val now = System.currentTimeMillis()
        val currentSession = accumulateCompanionTime(current().watchSession, now)
        val result = PkWalkerEngine.startPokeRadar(currentSession)
        if (result is RadarStartResult.Ready) {
            val stamped = result.updatedSession.copy(updatedAtEpochMs = now)
            update { state ->
                state.copy(
                    watchSession = stamped,
                    lastStatusBanner = stamped.lastEventText
                )
            }
            return result.copy(updatedSession = current().watchSession)
        }
        return result
    }

    suspend fun resolvePhoneRadarCapture(battle: PokeRadarBattleState): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val current = accumulateCompanionTime(state.watchSession, now)
            val next = if (battle.caught) {
                val committed = PkWalkerEngine.commitCaughtVisitor(current, battle.wildPokemon)
                val course = CourseCatalog.findById(current.courseId)
                val encMinSteps = CourseCatalog.effectiveWildPool(course)
                    .firstOrNull { it.speciesId == battle.wildPokemon.speciesId }?.minSteps ?: 0
                val isRare = battle.wildPokemon.isShiny || encMinSteps >= 3000 || battle.wildPokemon.level >= 15
                val isLegendary = battle.wildPokemon.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS
                committed.copy(
                    totalVisitorsCaught = current.totalVisitorsCaught + 1,
                    rareVisitorsCaught = current.rareVisitorsCaught + if (isRare) 1 else 0,
                    legendaryEncountered = current.legendaryEncountered + if (isLegendary) 1 else 0,
                    shinyEncountered = current.shinyEncountered + if (battle.wildPokemon.isShiny) 1 else 0,
                    updatedAtEpochMs = now
                )
            } else {
                current.copy(lastEventText = battle.message, updatedAtEpochMs = now)
            }
            state.copy(
                watchSession = next,
                lastStatusBanner = next.lastEventText
            )
        }
        return current().watchSession
    }

    suspend fun startPhoneDowsing(): DowsingStartResult {
        val now = System.currentTimeMillis()
        val currentSession = accumulateCompanionTime(current().watchSession, now)
        val result = PkWalkerEngine.startDowsing(currentSession)
        if (result is DowsingStartResult.Ready) {
            val stamped = result.updatedSession.copy(updatedAtEpochMs = now)
            update { state ->
                state.copy(
                    watchSession = stamped,
                    lastStatusBanner = stamped.lastEventText
                )
            }
            return result.copy(updatedSession = current().watchSession)
        }
        return result
    }

    suspend fun finishPhoneDowsing(dowsingState: DowsingState): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val current = accumulateCompanionTime(state.watchSession, now)
            val next = if (dowsingState.won) {
                PkWalkerEngine.commitFoundItem(current, dowsingState.candidateItem).copy(
                    totalItemsFound = current.totalItemsFound + 1,
                    updatedAtEpochMs = now
                )
            } else {
                current.copy(lastEventText = dowsingState.feedback, updatedAtEpochMs = now)
            }
            state.copy(
                watchSession = next,
                lastStatusBanner = next.lastEventText
            )
        }
        return current().watchSession
    }

    suspend fun togglePhoneUncappedXp(enabled: Boolean): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val next = accumulateCompanionTime(state.watchSession, now).copy(
                uncappedXpMode = enabled,
                updatedAtEpochMs = now
            )
            state.copy(
                watchSession = next,
                lastStatusBanner = if (enabled) "Uncapped XP Mode ON." else "Classic +1 Level/stroll cap active."
            )
        }
        return current().watchSession
    }

    suspend fun setShowDailyStepsOnWatchFace(showDaily: Boolean): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val next = accumulateCompanionTime(state.watchSession, now).copy(
                showDailyStepsOnWatchFace = showDaily,
                updatedAtEpochMs = now
            )
            state.copy(
                watchSession = next,
                lastStatusBanner = if (showDaily) {
                    "Watch face set to Today's Daily Steps."
                } else {
                    "Watch face set to PKWalker Stroll Steps (1:1)."
                }
            )
        }
        return current().watchSession
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val next = accumulateCompanionTime(state.watchSession, now).copy(
                temperatureUnit = unit,
                temperatureUnitManuallySet = true,
                updatedAtEpochMs = now
            )
            state.copy(
                watchSession = next,
                lastStatusBanner = "Temperature unit -> ${unit.label} (synced)"
            )
        }
        return current().watchSession
    }

    suspend fun applyLocaleDefaultTemperatureUnitIfUnset(countryCode: String?): StrollSession? {
        val currentState = current()
        if (currentState.watchSession.temperatureUnitManuallySet) return null
        val targetUnit = TemperatureFormatter.defaultUnitForCountry(countryCode)
        if (currentState.watchSession.temperatureUnit == targetUnit) return null
        val now = System.currentTimeMillis()
        update { state ->
            if (state.watchSession.temperatureUnitManuallySet) return@update state
            val next = state.watchSession.copy(
                temperatureUnit = targetUnit,
                temperatureUnitManuallySet = false,
                updatedAtEpochMs = now
            )
            state.copy(watchSession = next)
        }
        return current().watchSession
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        update { state ->
            state.copy(
                autoCheckUpdates = enabled,
                lastStatusBanner = if (enabled) {
                    "Automatic GitHub update check enabled."
                } else {
                    "Automatic update check disabled (manual check still available)."
                }
            )
        }
    }

    suspend fun recordUpdateCheck(
        latestTag: String?,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        update { state ->
            state.copy(
                lastUpdateCheckEpochMs = nowEpochMs,
                latestKnownReleaseTag = latestTag ?: state.latestKnownReleaseTag
            )
        }
    }

    suspend fun returnPhoneStroll(): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val timed = accumulateCompanionTime(state.watchSession, now)
            val summary = PkWalkerEngine.completeStroll(timed)
            val updatedBox = buildList {
                summary.updatedPartner?.let { add(it) }
                addAll(summary.caughtVisitors)
                addAll(state.pcBox.filterNot { it.id == summary.updatedPartner?.id })
            }
            val mergedItems = (state.bagItems + summary.foundItems)
                .groupBy { it.name }
                .map { (_, group) ->
                    group.first().copy(quantity = group.sumOf { it.quantity })
                }
            val clearedSession = timed.copy(
                activePokemon = null,
                stepsThisStroll = 0,
                xpEarnedThisStroll = 0L,
                pendingLevelUps = 0,
                caughtVisitors = emptyList(),
                foundItems = emptyList(),
                lastCompanionTickEpochMs = 0L,
                lastEventText = "Returned from stroll!",
                updatedAtEpochMs = now
            )
            state.copy(
                pcBox = updatedBox,
                bagItems = mergedItems,
                transfersCompletedCount = state.transfersCompletedCount + 1,
                watchSession = clearedSession,
                lastStatusBanner = "Returned stroll: +${summary.xpApplied} XP (+${summary.levelsGained} Lv), ${summary.caughtVisitors.size} visitors, ${summary.foundItems.size} items!"
            )
        }
        return current().watchSession
    }

    private fun accumulateCompanionTime(session: StrollSession, nowEpochMs: Long): StrollSession {
        if (session.activePokemon == null) {
            return session.copy(lastCompanionTickEpochMs = 0L)
        }
        val prevTick = session.lastCompanionTickEpochMs
        if (prevTick <= 0L || nowEpochMs <= prevTick) {
            return session.copy(lastCompanionTickEpochMs = nowEpochMs)
        }
        val deltaSec = ((nowEpochMs - prevTick) / 1000L).coerceIn(0L, 6L * 3600L)
        return session.copy(
            totalCompanionSeconds = session.totalCompanionSeconds + deltaSec,
            lastCompanionTickEpochMs = nowEpochMs
        )
    }

    suspend fun mergeWatchAchievements(payload: AchievementSyncPayload) {
        update { state ->
            val mergedRecords = AchievementEngine.mergeHubRecords(state.achievements, payload.records)
            val prev = state.watchMetricsSnapshot
            val inc = payload.metrics
            val mergedMetrics = AchievementMetrics(
                lifetimeSteps = max(prev.lifetimeSteps, inc.lifetimeSteps),
                lifetimeWatts = max(prev.lifetimeWatts, inc.lifetimeWatts),
                totalCompanionSeconds = max(prev.totalCompanionSeconds, inc.totalCompanionSeconds),
                visitorsCaughtCount = max(prev.visitorsCaughtCount, inc.visitorsCaughtCount),
                rareVisitorsCaughtCount = max(prev.rareVisitorsCaughtCount, inc.rareVisitorsCaughtCount),
                legendaryCount = max(prev.legendaryCount, inc.legendaryCount),
                shinyCount = max(prev.shinyCount, inc.shinyCount),
                itemsFoundCount = max(prev.itemsFoundCount, inc.itemsFoundCount),
                giftsReceivedCount = max(prev.giftsReceivedCount, inc.giftsReceivedCount),
                transfersCompletedCount = max(prev.transfersCompletedCount, inc.transfersCompletedCount),
                parkResidentsCount = max(prev.parkResidentsCount, inc.parkResidentsCount),
                unlockedRouteIds = prev.unlockedRouteIds + inc.unlockedRouteIds
            )
            state.copy(
                achievements = mergedRecords,
                watchMetricsSnapshot = mergedMetrics
            )
        }
    }

    suspend fun applyReturnedStroll(payload: ReturnStrollPayload) {
        update { state ->
            val updatedBox = buildList {
                payload.updatedPartner?.let { add(it) }
                addAll(payload.caughtVisitors)
                addAll(state.pcBox.filterNot { it.id == payload.updatedPartner?.id })
            }
            val mergedItems = (state.bagItems + payload.foundItems)
                .groupBy { it.name }
                .map { (_, group) ->
                    group.first().copy(quantity = group.sumOf { it.quantity })
                }

            state.copy(
                pcBox = updatedBox,
                bagItems = mergedItems,
                transfersCompletedCount = state.transfersCompletedCount + 1,
                watchSession = state.watchSession.copy(
                    activePokemon = null,
                    stepsThisStroll = 0,
                    xpEarnedThisStroll = 0L,
                    pendingLevelUps = 0,
                    caughtVisitors = emptyList(),
                    foundItems = emptyList(),
                    watts = payload.wattsRemaining,
                    lastCompanionTickEpochMs = 0L,
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Returned stroll: +${payload.xpApplied} XP, ${payload.caughtVisitors.size} visitors, ${payload.foundItems.size} items!"
            )
        }
    }

    private fun evaluateHubAchievements(state: CompanionState): CompanionState {
        val boxLegendary = state.pcBox.count { it.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS }
        val boxShiny = state.pcBox.count { it.isShiny }
        val watch = state.watchSession
        val snap = state.watchMetricsSnapshot

        val lifetimeWatts = maxOf(watch.lifetimeWatts, snap.lifetimeWatts)
        val combinedMetrics = AchievementMetrics(
            lifetimeSteps = maxOf(watch.lifetimeSteps, snap.lifetimeSteps),
            lifetimeWatts = lifetimeWatts,
            totalCompanionSeconds = maxOf(watch.totalCompanionSeconds, snap.totalCompanionSeconds),
            visitorsCaughtCount = maxOf(watch.totalVisitorsCaught, snap.visitorsCaughtCount),
            rareVisitorsCaughtCount = maxOf(watch.rareVisitorsCaught, snap.rareVisitorsCaughtCount, state.rareCaughtCount),
            legendaryCount = maxOf(boxLegendary, watch.legendaryEncountered, snap.legendaryCount),
            shinyCount = maxOf(boxShiny, watch.shinyEncountered, snap.shinyCount),
            itemsFoundCount = maxOf(watch.totalItemsFound, snap.itemsFoundCount, state.bagItems.sumOf { it.quantity }),
            giftsReceivedCount = maxOf(watch.totalGiftsReceived, snap.giftsReceivedCount),
            transfersCompletedCount = maxOf(state.transfersCompletedCount, snap.transfersCompletedCount),
            parkResidentsCount = state.parkResidentIds.size,
            unlockedRouteIds = snap.unlockedRouteIds + AchievementEngine.unlockedRouteIdsForWatts(
                lifetimeWatts = lifetimeWatts,
                unlockAllCourses = false
            )
        )

        val eval = AchievementEngine.evaluate(
            existing = state.achievements,
            metrics = combinedMetrics
        )
        return state.copy(achievements = eval.records)
    }
}
