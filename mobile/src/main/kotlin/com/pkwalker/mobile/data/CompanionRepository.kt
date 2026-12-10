package com.pkwalker.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pkwalker.mobile.transfer.ConsoleConnectionProfile
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementEngine
import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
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
    val achievements: Map<String, AchievementProgressRecord> = emptyMap(),
    val watchMetricsSnapshot: AchievementMetrics = AchievementMetrics(),
    val transfersCompletedCount: Int = 0,
    val rareCaughtCount: Int = 0,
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
            state.copy(
                watchSession = session,
                theme = session.theme,
                selectedCourseId = session.courseId
            )
        }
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
                    caughtVisitors = emptyList(),
                    foundItems = emptyList(),
                    watts = payload.wattsRemaining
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
