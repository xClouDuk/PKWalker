package com.pkwalker.mobile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pkwalker.mobile.health.HealthConnectStepClient
import com.pkwalker.mobile.transfer.ConsoleConnectionProfile
import com.pkwalker.mobile.transfer.LinkedSaveProfile
import com.pkwalker.mobile.widget.PkWalkerWidgetProvider
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementEngine
import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.catalog.BattleDataCatalog
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.EvolutionCatalog
import com.pkwalker.shared.catalog.ItemCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.catalog.PkDexEntryCatalog
import com.pkwalker.shared.catalog.TmHmCatalog
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.HealthDailyStepCalculator
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarBattleAction
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.StepCounterDeltaCalculator
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.events.EventCatalogManifest
import com.pkwalker.shared.events.EventEngine
import com.pkwalker.shared.events.EventHabitatPreset
import com.pkwalker.shared.events.EventPassDefinition
import com.pkwalker.shared.events.EventPassStatus
import com.pkwalker.shared.events.EventProgressState
import com.pkwalker.shared.events.EventRewardKind
import com.pkwalker.shared.gamecorner.VoltorbFlipBoardState
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.progression.EmblemCatalog
import com.pkwalker.shared.shop.PkShopCatalog
import com.pkwalker.shared.shop.PkShopOffer
import com.pkwalker.shared.sync.AchievementSyncPayload
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.ReturnStrollPayload
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.shared.sync.WatchVersionInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.security.SecureRandom
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

private val Context.mobileDataStore: DataStore<Preferences> by preferencesDataStore(name = "pkwalker_mobile")

@Serializable
enum class AppColorSchemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Auto")
}

@Serializable
data class DexDiscoveryRecord(
    val dexNumber: Int,
    val discoveredRouteName: String,
    val discoveredAtEpochMs: Long = 0L,
    val timesSeen: Int = 1,
    val caught: Boolean = false
)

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
    val battleTeamIds: List<String> = emptyList(),
    val trainerOtName: String = "",
    val trainerTid: Int = 12345,
    val trainerSid: Int = 54321,
    val pendingRouteEncounter: WalkerPokemon? = null,
    val healthConnectOriginFilter: String? = null,
    val detectedHealthConnectSources: Map<String, String> = emptyMap(),
    val routeBattlesWon: Int = 0,
    val boostedBattlesWon: Int = 0,
    val battleEncountersTriggered: Int = 0,
    val discoveredDex: Map<Int, DexDiscoveryRecord> = emptyMap(),
    val evolutionsCompleted: Int = 0,
    val finalStageEvolutionsCompleted: Int = 0,
    val friendshipEvolutionsCompleted: Int = 0,
    val itemEvolutionsCompleted: Int = 0,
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
    val optInAutoUpdate: Boolean = false,
    val optInPushWatchUpdates: Boolean = false,
    val lastAdbWatchHost: String = "",
    val adbWatchPaired: Boolean = false,
    val lastUpdateCheckEpochMs: Long = 0L,
    val latestKnownReleaseTag: String? = null,
    val watchVersionInfo: WatchVersionInfo? = null,
    val watchLastContactEpochMs: Long = 0L,
    val watchUpdateStatus: WatchUpdateStatusPayload? = null,
    val saveSyncEnabled: Boolean = false,
    val linkedSaves: List<LinkedSaveProfile> = emptyList(),
    val activeLinkedSaveUri: String? = null,
    val claimedAchievementRewardIds: Set<String> = emptySet(),
    val retroactiveAchievementGrantApplied: Boolean = false,
    val v151AchievementWattRecoveryApplied: Boolean = false,
    val lastRetroactiveGrantWatts: Int = 0,
    val lastRetroactiveGrantCount: Int = 0,
    val gameCornerAgeVerified: Boolean? = null,
    val voltorbFlipLevel: Int = 1,
    val voltorbFlipConsecutiveHighWins: Int = 0,
    val activeVoltorbBoard: VoltorbFlipBoardState? = null,
    val pkShopUserSalt: Long = 0L,
    val uiScalePercent: Int = 100,
    val cachedEvents: List<EventPassDefinition> = emptyList(),
    val activeEventId: String? = "winter_solstice",
    val eventProgressById: Map<String, EventProgressState> = emptyMap(),
    val unlockedParkHabitats: List<EventHabitatPreset> = emptyList(),
    val earnedEventBadges: List<String> = emptyList(),
    val lastEventsSyncEpochMs: Long = 0L,
    val lastStatusBanner: String = "Checking watch connection..."
)

class CompanionRepository(private val context: Context) {

    private object Keys {
        val STATE_JSON = stringPreferencesKey("companion_state_json")
    }

    val stateFlow: Flow<CompanionState> = context.mobileDataStore.data.map { prefs ->
        val raw = prefs[Keys.STATE_JSON]
        val decoded = if (raw != null) {
            runCatching { PkWalkerJson.decode<CompanionState>(raw) }.getOrElse { CompanionState() }
        } else {
            CompanionState()
        }
        ensureHydratedState(decoded)
    }

    suspend fun current(): CompanionState = stateFlow.first()

    suspend fun update(transform: (CompanionState) -> CompanionState) {
        context.mobileDataStore.edit { prefs ->
            val current = prefs[Keys.STATE_JSON]?.let {
                runCatching { PkWalkerJson.decode<CompanionState>(it) }.getOrNull()
            } ?: CompanionState()
            val hydrated = ensureHydratedState(current)
            val next = evaluateHubAchievements(ensureHydratedState(transform(hydrated)))
            prefs[Keys.STATE_JSON] = PkWalkerJson.encode(next)
        }
        PkWalkerWidgetProvider.requestUpdate(context)
    }

    suspend fun setInitialTrainerOt(rawName: String) {
        val ot = rawName.trim().take(12).ifBlank { "Walker" }
        val h = abs(ot.hashCode())
        val tid = (h and 0xFFFF).coerceAtLeast(1)
        val sid = ((h ushr 16) and 0xFFFF).coerceAtLeast(1)
        update { state ->
            val updatedBox = state.pcBox.map { mon ->
                val hydrated = NationalDexCatalog.hydrateCompanion(mon, ot, tid, sid)
                if (hydrated.otName.isBlank()) {
                    hydrated.copy(otName = ot, otId = tid, otSecretId = sid)
                } else {
                    hydrated
                }
            }
            val updatedActive = state.watchSession.activePokemon?.let { mon ->
                val hydrated = NationalDexCatalog.hydrateCompanion(mon, ot, tid, sid)
                if (hydrated.otName.isBlank()) {
                    hydrated.copy(otName = ot, otId = tid, otSecretId = sid)
                } else {
                    hydrated
                }
            }
            state.copy(
                trainerOtName = ot,
                trainerTid = tid,
                trainerSid = sid,
                pcBox = updatedBox,
                watchSession = state.watchSession.copy(
                    activePokemon = updatedActive,
                    trainerOtName = ot,
                    trainerTid = tid,
                    trainerSid = sid
                ),
                lastStatusBanner = "Trainer OT set to $ot! Existing companions updated."
            )
        }
    }

    suspend fun updateTrainerOt(rawName: String): StrollSession {
        val ot = rawName.trim().take(12).ifBlank { return current().watchSession }
        val h = abs(ot.hashCode() * 31 + ot.length)
        val tid = (h and 0xFFFF).coerceAtLeast(1)
        val sid = ((h ushr 16) and 0xFFFF).coerceAtLeast(1)
        update { state ->
            state.copy(
                trainerOtName = ot,
                trainerTid = tid,
                trainerSid = sid,
                watchSession = state.watchSession.copy(
                    trainerOtName = ot,
                    trainerTid = tid,
                    trainerSid = sid,
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Trainer OT updated to $ot (applies to newly caught companions)."
            )
        }
        return current().watchSession
    }

    suspend fun runStartupAchievementMigration(): Triple<Int, Int, Boolean> {
        var grantedWatts = 0
        var grantedCount = 0
        var wasRecovery = false
        update { state ->
            val wasApplied = state.retroactiveAchievementGrantApplied
            val wasRecovered = state.v151AchievementWattRecoveryApplied
            val updated = evaluateHubAchievements(state)
            if ((!wasApplied || !wasRecovered) && updated.lastRetroactiveGrantWatts > 0) {
                grantedWatts = updated.lastRetroactiveGrantWatts
                grantedCount = updated.lastRetroactiveGrantCount
                wasRecovery = wasApplied && !wasRecovered
            }
            updated
        }
        return Triple(grantedWatts, grantedCount, wasRecovery)
    }

    suspend fun teachTmHmMove(
        pokemonId: String,
        slotIndex: Int,
        tmItemName: String
    ): Boolean {
        val tmDef = TmHmCatalog.findByItemName(tmItemName) ?: return false
        var taught = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull {
                it.name.equals(tmDef.itemName, ignoreCase = true) ||
                    it.name.equals(tmItemName, ignoreCase = true)
            }?.quantity ?: 0
            if (owned <= 0) return@update state
            if (target.moves.any { it.equals(tmDef.moveName, ignoreCase = true) }) {
                return@update state.copy(
                    lastStatusBanner = "${target.nickname} already knows ${tmDef.moveName}!"
                )
            }
            val currentMoves = target.moves.toMutableList()
            val idx = slotIndex.coerceIn(0, 3)
            val updatedMoves = if (idx < currentMoves.size) {
                currentMoves[idx] = tmDef.moveName
                currentMoves.distinct().take(4)
            } else {
                (currentMoves + tmDef.moveName).distinct().take(4)
            }
            val updatedMon = target.copy(
                moves = updatedMoves,
                customMovesModified = true
            )
            fun applyMoves(mon: WalkerPokemon): WalkerPokemon =
                if (mon.id == pokemonId) updatedMon else mon
            val nextBag = if (tmDef.isHm) {
                state.bagItems
            } else {
                decrementBagItem(state.bagItems, tmDef.itemName)
            }
            taught = true
            state.copy(
                pcBox = state.pcBox.map(::applyMoves),
                bagItems = nextBag,
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::applyMoves),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "${target.nickname} learned ${tmDef.moveName} via ${tmDef.code}!" +
                    if (tmDef.isHm) " (HM kept)" else ""
            )
        }
        return taught
    }

    suspend fun useNatureMint(pokemonId: String, mintItemName: String): Boolean {
        val targetNature = ItemCatalog.mintTargetNature(mintItemName) ?: return false
        var used = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull {
                it.name.equals(mintItemName, ignoreCase = true)
            }?.quantity ?: 0
            if (owned <= 0) return@update state
            if (target.nature.equals(targetNature, ignoreCase = true)) {
                return@update state.copy(
                    lastStatusBanner = "${target.nickname} already has the $targetNature Nature!"
                )
            }
            val updatedMon = target.copy(nature = targetNature)
            fun replaceMon(mon: WalkerPokemon): WalkerPokemon = if (mon.id == pokemonId) updatedMon else mon
            used = true
            state.copy(
                pcBox = state.pcBox.map(::replaceMon),
                bagItems = decrementBagItem(state.bagItems, mintItemName),
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::replaceMon),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Used $mintItemName on ${target.nickname}! Nature changed to $targetNature."
            )
        }
        return used
    }

    suspend fun useEvVitamin(pokemonId: String, vitaminItemName: String): Boolean {
        val statKey = ItemCatalog.vitaminStatKey(vitaminItemName) ?: return false
        var used = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull {
                it.name.equals(vitaminItemName, ignoreCase = true)
            }?.quantity ?: 0
            if (owned <= 0) return@update state
            val evs = target.evs
            val totalEvs = evs.hp + evs.atk + evs.def + evs.spAtk + evs.spDef + evs.speed
            val remTotal = (510 - totalEvs).coerceAtLeast(0)
            val currentStatEv = when (statKey) {
                "hp" -> evs.hp
                "atk" -> evs.atk
                "def" -> evs.def
                "spAtk" -> evs.spAtk
                "spDef" -> evs.spDef
                else -> evs.speed
            }
            val delta = 10.coerceAtMost(252 - currentStatEv).coerceAtMost(remTotal)
            if (delta <= 0) {
                return@update state.copy(
                    lastStatusBanner = "${target.nickname}'s EVs for that stat (or 510 total cap) are already maxed!"
                )
            }
            val nextEvs = when (statKey) {
                "hp" -> evs.copy(hp = evs.hp + delta)
                "atk" -> evs.copy(atk = evs.atk + delta)
                "def" -> evs.copy(def = evs.def + delta)
                "spAtk" -> evs.copy(spAtk = evs.spAtk + delta)
                "spDef" -> evs.copy(spDef = evs.spDef + delta)
                else -> evs.copy(speed = evs.speed + delta)
            }
            val updatedMon = target.copy(evs = nextEvs)
            fun replaceMon(mon: WalkerPokemon): WalkerPokemon = if (mon.id == pokemonId) updatedMon else mon
            used = true
            state.copy(
                pcBox = state.pcBox.map(::replaceMon),
                bagItems = decrementBagItem(state.bagItems, vitaminItemName),
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::replaceMon),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Used $vitaminItemName on ${target.nickname}! +$delta EVs."
            )
        }
        return used
    }

    suspend fun useAbilityModifier(
        pokemonId: String,
        modifierItemName: String,
        chosenAbility: String
    ): Boolean {
        if (!ItemCatalog.isAbilityModifier(modifierItemName)) return false
        val cleanAbility = chosenAbility.trim()
        if (cleanAbility.isBlank()) return false
        var used = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull {
                it.name.equals(modifierItemName, ignoreCase = true)
            }?.quantity ?: 0
            if (owned <= 0) return@update state
            if (target.ability.equals(cleanAbility, ignoreCase = true)) {
                return@update state.copy(
                    lastStatusBanner = "${target.nickname} already has $cleanAbility!"
                )
            }
            val updatedMon = target.copy(ability = cleanAbility)
            fun replaceMon(mon: WalkerPokemon): WalkerPokemon = if (mon.id == pokemonId) updatedMon else mon
            used = true
            state.copy(
                pcBox = state.pcBox.map(::replaceMon),
                bagItems = decrementBagItem(state.bagItems, modifierItemName),
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::replaceMon),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Used $modifierItemName on ${target.nickname}! Ability is now $cleanAbility."
            )
        }
        return used
    }

    suspend fun purchaseShopItem(offer: PkShopOffer): Boolean {
        if (offer.isSpecialLegendaryLure) return false
        var bought = false
        val now = System.currentTimeMillis()
        update { state ->
            if (state.watchSession.watts < offer.priceWatts) {
                return@update state.copy(
                    lastStatusBanner = "Need ${offer.priceWatts}W to buy ${offer.itemName}."
                )
            }
            val nextBag = incrementBagItem(state.bagItems, offer.itemName)
            bought = true
            state.copy(
                bagItems = nextBag,
                watchSession = state.watchSession.copy(
                    watts = state.watchSession.watts - offer.priceWatts,
                    phoneWattsSpent = state.watchSession.phoneWattsSpent + offer.priceWatts.toLong(),
                    totalItemsFound = state.watchSession.totalItemsFound + 1,
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = "Purchased ${offer.itemName} for ${offer.priceWatts}W!"
            )
        }
        return bought
    }

    suspend fun purchaseAstralBeaconAndSpawn(priceWatts: Int = PkShopCatalog.ASTRAL_BEACON_PRICE_WATTS): Result<WalkerPokemon> {
        var result: Result<WalkerPokemon> = Result.failure(IllegalStateException("Purchase failed."))
        val now = System.currentTimeMillis()
        update { state ->
            val session = state.watchSession
            val partner = session.activePokemon
            if (partner == null) {
                result = Result.failure(IllegalStateException("Send a companion on a stroll first before using Astral Beacon!"))
                return@update state.copy(lastStatusBanner = "Send a companion on a stroll before activating Astral Beacon.")
            }
            val maxVisitors = PkWalkerEngine.maxVisitorsFor(session)
            if (session.caughtVisitors.size >= maxVisitors) {
                result = Result.failure(IllegalStateException("Visitor slots full ($maxVisitors/$maxVisitors). Return stroll first!"))
                return@update state.copy(lastStatusBanner = "Visitor slots full ($maxVisitors/$maxVisitors)! Return stroll first.")
            }
            if (session.watts < priceWatts) {
                result = Result.failure(IllegalStateException("Need ${priceWatts}W for Astral Beacon."))
                return@update state.copy(lastStatusBanner = "Need ${priceWatts}W for Astral Beacon.")
            }
            val course = CourseCatalog.findById(session.courseId.ifBlank { state.selectedCourseId })
            val spawned = PkShopCatalog.rollLegendaryForCourse(
                course = course,
                partnerLevel = partner.level,
                otName = state.trainerOtName,
                otId = state.trainerTid,
                otSid = state.trainerSid
            )
            val nextDex = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = listOf(spawned.speciesId to course.name),
                now = now,
                markCaught = false
            )
            result = Result.success(spawned)
            state.copy(
                discoveredDex = nextDex,
                pendingRouteEncounter = spawned,
                battleEncountersTriggered = state.battleEncountersTriggered + 1,
                watchSession = session.copy(
                    watts = session.watts - priceWatts,
                    phoneWattsSpent = session.phoneWattsSpent + priceWatts.toLong(),
                    legendaryEncountered = session.legendaryEncountered + 1,
                    shinyEncountered = session.shinyEncountered + if (spawned.isShiny) 1 else 0,
                    lastEventText = "Astral Beacon summoned ${spawned.speciesName}!",
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = "Astral Beacon summoned ${spawned.speciesName} in ${course.name}! Check Handheld Walker!"
            )
        }
        return result
    }

    suspend fun setGameCornerAgeVerified(isAdult: Boolean) {
        update { state ->
            state.copy(
                gameCornerAgeVerified = isAdult,
                lastStatusBanner = if (isAdult) {
                    "PKGameCorner unlocked: Voltorb Flip & PKSlots ready."
                } else {
                    "PKGameCorner ready: Voltorb Flip unlocked."
                }
            )
        }
    }

    suspend fun saveVoltorbFlipState(
        board: VoltorbFlipBoardState?,
        nextLevel: Int,
        nextStreak: Int,
        wattsDelta: Int,
        banner: String? = null
    ): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val currentWatts = state.watchSession.watts
            val updatedWatts = (currentWatts + wattsDelta).coerceAtLeast(0)
            state.copy(
                voltorbFlipLevel = nextLevel.coerceIn(1, 8),
                voltorbFlipConsecutiveHighWins = nextStreak.coerceAtLeast(0),
                activeVoltorbBoard = board,
                watchSession = state.watchSession.copy(
                    watts = updatedWatts,
                    lifetimeWatts = state.watchSession.lifetimeWatts + wattsDelta.coerceAtLeast(0),
                    phoneWattsEarned = state.watchSession.phoneWattsEarned + wattsDelta.coerceAtLeast(0).toLong(),
                    phoneWattsSpent = state.watchSession.phoneWattsSpent + (-wattsDelta).coerceAtLeast(0).toLong(),
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = banner ?: state.lastStatusBanner
            )
        }
        return current().watchSession
    }

    suspend fun applySlotWattsDelta(wattsDelta: Int, banner: String? = null): Boolean {
        if (wattsDelta == 0) return true
        var ok = false
        val now = System.currentTimeMillis()
        update { state ->
            val nextWatts = state.watchSession.watts + wattsDelta
            if (nextWatts < 0) return@update state
            ok = true
            state.copy(
                watchSession = state.watchSession.copy(
                    watts = nextWatts,
                    lifetimeWatts = state.watchSession.lifetimeWatts + wattsDelta.coerceAtLeast(0),
                    phoneWattsEarned = state.watchSession.phoneWattsEarned + wattsDelta.coerceAtLeast(0).toLong(),
                    phoneWattsSpent = state.watchSession.phoneWattsSpent + (-wattsDelta).coerceAtLeast(0).toLong(),
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = banner ?: state.lastStatusBanner
            )
        }
        return ok
    }

    suspend fun renameCompanion(pokemonId: String, newNickname: String) {
        update { state ->
            val boxMon = state.pcBox.firstOrNull { it.id == pokemonId } ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
            val fallbackName = boxMon?.speciesName ?: "Partner"
            val cleaned = newNickname.trim().take(12).ifBlank { fallbackName }
            val nextBox = state.pcBox.map { mon ->
                if (mon.id == pokemonId) mon.copy(nickname = cleaned) else mon
            }
            val nextActive = state.watchSession.activePokemon?.let { active ->
                if (active.id == pokemonId) active.copy(nickname = cleaned) else active
            }
            state.copy(
                pcBox = nextBox,
                watchSession = state.watchSession.copy(activePokemon = nextActive),
                lastStatusBanner = "Renamed companion to $cleaned."
            )
        }
    }

    suspend fun swapCompanionMove(pokemonId: String, slotIndex: Int, newMoveName: String) {
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val legalMoves = BattleDataCatalog.legalMovesFor(target.speciesId, target.level).map { it.moveName }
            if (newMoveName !in legalMoves) return@update state
            val currentMoves = target.moves.toMutableList()
            val idx = slotIndex.coerceIn(0, 3)
            while (currentMoves.size <= idx) {
                currentMoves += newMoveName
            }
            val existingPos = currentMoves.indexOf(newMoveName)
            if (existingPos >= 0 && existingPos != idx) {
                val old = currentMoves[idx]
                currentMoves[idx] = newMoveName
                currentMoves[existingPos] = old
            } else {
                currentMoves[idx] = newMoveName
            }
            val updatedMoves = currentMoves.distinct().take(4)
            fun applyMoves(mon: WalkerPokemon): WalkerPokemon =
                if (mon.id == pokemonId) mon.copy(moves = updatedMoves, customMovesModified = true) else mon
            state.copy(
                pcBox = state.pcBox.map(::applyMoves),
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::applyMoves)
                ),
                lastStatusBanner = "${target.nickname} learned $newMoveName! Verify legality before exporting."
            )
        }
    }

    suspend fun evolveCompanion(
        pokemonId: String,
        targetDex: Int,
        consumedItemName: String? = null
    ): Boolean {
        var evolved = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            if (!consumedItemName.isNullOrBlank()) {
                val owned = state.bagItems.firstOrNull { it.name.equals(consumedItemName, ignoreCase = true) }?.quantity ?: 0
                if (owned <= 0) return@update state
            }
            val nextBag = if (!consumedItemName.isNullOrBlank()) {
                decrementBagItem(state.bagItems, consumedItemName)
            } else {
                state.bagItems
            }
            val nextMon = EvolutionCatalog.evolveCompanion(target, targetDex)
            val matchedRule = EvolutionCatalog.rules.firstOrNull { rule ->
                rule.fromDex == target.speciesId &&
                    rule.toDex == targetDex &&
                    (consumedItemName.isNullOrBlank() || rule.requiredItem.equals(consumedItemName, ignoreCase = true))
            }
            val isFinalStage = !EvolutionCatalog.canEverEvolve(targetDex)
            val isFriendshipEvo = matchedRule?.minFriendship != null
            val isItemEvo = !consumedItemName.isNullOrBlank() || matchedRule?.requiredItem != null
            val now = System.currentTimeMillis()
            val updatedDex = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = listOf(targetDex to "Evolved from ${target.speciesName}"),
                now = now,
                markCaught = true
            )
            fun replaceMon(mon: WalkerPokemon): WalkerPokemon = if (mon.id == pokemonId) nextMon else mon
            evolved = true
            val nextState = state.copy(
                pcBox = state.pcBox.map(::replaceMon),
                bagItems = nextBag,
                discoveredDex = updatedDex,
                evolutionsCompleted = state.evolutionsCompleted + 1,
                finalStageEvolutionsCompleted = state.finalStageEvolutionsCompleted + if (isFinalStage) 1 else 0,
                friendshipEvolutionsCompleted = state.friendshipEvolutionsCompleted + if (isFriendshipEvo) 1 else 0,
                itemEvolutionsCompleted = state.itemEvolutionsCompleted + if (isItemEvo) 1 else 0,
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::replaceMon),
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = "Congratulations! ${target.nickname} evolved into ${nextMon.speciesName}!"
            )
            creditActiveEvent(nextState, evolutions = 1)
        }
        return evolved
    }

    suspend fun useRareCandy(pokemonId: String): Boolean {
        var used = false
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull {
                it.name.equals("Rare Candy", ignoreCase = true)
            }?.quantity ?: 0
            if (owned <= 0) return@update state
            if (target.level >= 100) {
                return@update state.copy(
                    lastStatusBanner = "${target.nickname} is already at Lv.100 (max level)!"
                )
            }
            val newLevel = (target.level + 1).coerceAtMost(100)
            val meta = NationalDexCatalog.lookup(target.speciesId)
            val minExp = NationalDexCatalog.expForLevel(newLevel, meta.growthRate)
            val updatedMoves = if (target.moves.size < 4) {
                (target.moves + BattleDataCatalog.defaultMovesFor(target.speciesId, newLevel))
                    .distinct()
                    .take(4)
            } else {
                target.moves
            }
            val leveledMon = target.copy(
                level = newLevel,
                experience = maxOf(target.experience, minExp),
                moves = updatedMoves
            )
            fun replaceMon(mon: WalkerPokemon): WalkerPokemon = if (mon.id == pokemonId) leveledMon else mon
            val nextBag = decrementBagItem(state.bagItems, "Rare Candy")
            used = true
            state.copy(
                pcBox = state.pcBox.map(::replaceMon),
                bagItems = nextBag,
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::replaceMon),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Used Rare Candy on ${target.nickname}! Grew to Lv.$newLevel!"
            )
        }
        return used
    }

    suspend fun giveHeldItem(pokemonId: String, itemName: String) {
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val owned = state.bagItems.firstOrNull { it.name.equals(itemName, ignoreCase = true) }?.quantity ?: 0
            if (owned <= 0) return@update state
            var updatedBag = decrementBagItem(state.bagItems, itemName)
            val prevItem = target.heldItemName?.takeIf { it.isNotBlank() }
            if (prevItem != null) {
                updatedBag = incrementBagItem(updatedBag, prevItem)
            }
            val canonicalName = ItemCatalog.findByName(itemName)?.name ?: itemName
            fun applyItem(mon: WalkerPokemon): WalkerPokemon =
                if (mon.id == pokemonId) mon.copy(heldItemName = canonicalName) else mon
            state.copy(
                pcBox = state.pcBox.map(::applyItem),
                bagItems = updatedBag,
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::applyItem),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "${target.nickname} is now holding $canonicalName."
            )
        }
    }

    suspend fun takeHeldItem(pokemonId: String) {
        update { state ->
            val target = state.pcBox.firstOrNull { it.id == pokemonId }
                ?: state.watchSession.activePokemon?.takeIf { it.id == pokemonId }
                ?: return@update state
            val prevItem = target.heldItemName?.takeIf { it.isNotBlank() } ?: return@update state
            val updatedBag = incrementBagItem(state.bagItems, prevItem)
            fun clearItem(mon: WalkerPokemon): WalkerPokemon =
                if (mon.id == pokemonId) mon.copy(heldItemName = null) else mon
            state.copy(
                pcBox = state.pcBox.map(::clearItem),
                bagItems = updatedBag,
                watchSession = state.watchSession.copy(
                    activePokemon = state.watchSession.activePokemon?.let(::clearItem),
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Returned $prevItem from ${target.nickname} to your Bag."
            )
        }
    }

    private fun decrementBagItem(bag: List<WalkerItem>, itemName: String): List<WalkerItem> =
        bag.mapNotNull { item ->
            if (!item.name.equals(itemName, ignoreCase = true)) {
                item
            } else if (item.quantity > 1) {
                item.copy(quantity = item.quantity - 1)
            } else {
                null
            }
        }

    private fun incrementBagItem(bag: List<WalkerItem>, itemName: String): List<WalkerItem> {
        val existing = bag.firstOrNull { it.name.equals(itemName, ignoreCase = true) }
        return if (existing != null) {
            bag.map { if (it.name.equals(itemName, ignoreCase = true)) it.copy(quantity = it.quantity + 1) else it }
        } else {
            bag + ItemCatalog.toWalkerItem(itemName, 1)
        }
    }

    suspend fun toggleBattleTeamMember(pokemonId: String) {
        update { state ->
            val validIds = state.pcBox.map { it.id }.toSet()
            val cleaned = state.battleTeamIds.filter { it in validIds }
            val next = if (pokemonId in cleaned) {
                cleaned.filterNot { it == pokemonId }
            } else if (cleaned.size >= 3) {
                cleaned.drop(1) + pokemonId
            } else {
                cleaned + pokemonId
            }
            val name = state.pcBox.firstOrNull { it.id == pokemonId }?.nickname ?: "Companion"
            state.copy(
                battleTeamIds = next,
                lastStatusBanner = if (pokemonId in next) {
                    "$name added to 3v3 Battle Team (${next.size}/3)."
                } else {
                    "$name removed from 3v3 Battle Team (${next.size}/3)."
                }
            )
        }
    }

    suspend fun deductBattleWatts(amount: Int): Boolean {
        if (amount <= 0) return true
        var ok = false
        update { state ->
            if (state.watchSession.watts < amount) return@update state
            ok = true
            state.copy(
                watchSession = state.watchSession.copy(
                    watts = state.watchSession.watts - amount,
                    phoneWattsSpent = state.watchSession.phoneWattsSpent + amount.toLong(),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        return ok
    }

    suspend fun commitRouteBattleOutcome(
        updatedTeam: List<WalkerPokemon>,
        wattsReward: Int,
        encounteredWild: WalkerPokemon?,
        banner: String,
        playerWon: Boolean = false,
        wasBoosted: Boolean = false
    ): StrollSession {
        val byId = updatedTeam.associateBy { it.id }
        val now = System.currentTimeMillis()
        update { state ->
            val nextBox = state.pcBox.map { mon -> byId[mon.id] ?: mon }
            val nextActive = state.watchSession.activePokemon?.let { active -> byId[active.id] ?: active }
            val newWatts = state.watchSession.watts + wattsReward.coerceAtLeast(0)
            val newLifetimeWatts = state.watchSession.lifetimeWatts + wattsReward.coerceAtLeast(0)
            val courseName = CourseCatalog.findById(state.selectedCourseId).name
            val nextDex = if (encounteredWild != null) {
                recordDiscoveries(
                    current = state.discoveredDex,
                    speciesWithLocation = listOf(encounteredWild.speciesId to courseName),
                    now = now,
                    markCaught = false
                )
            } else {
                state.discoveredDex
            }
            val baseNext = state.copy(
                pcBox = nextBox,
                discoveredDex = nextDex,
                pendingRouteEncounter = encounteredWild ?: state.pendingRouteEncounter,
                routeBattlesWon = state.routeBattlesWon + if (playerWon) 1 else 0,
                boostedBattlesWon = state.boostedBattlesWon + if (playerWon && wasBoosted) 1 else 0,
                battleEncountersTriggered = state.battleEncountersTriggered + if (encounteredWild != null) 1 else 0,
                watchSession = state.watchSession.copy(
                    activePokemon = nextActive,
                    watts = newWatts,
                    lifetimeWatts = newLifetimeWatts,
                    phoneWattsEarned = state.watchSession.phoneWattsEarned + wattsReward.coerceAtLeast(0).toLong(),
                    lastEventText = banner,
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = banner
            )
            if (playerWon) {
                creditActiveEvent(
                    baseNext,
                    routeBattlesWon = if (!wasBoosted) 1 else 0,
                    boostedBattlesWon = if (wasBoosted) 1 else 0
                )
            } else {
                baseNext
            }
        }
        return current().watchSession
    }

    suspend fun setHealthConnectOriginFilter(packageName: String?) {
        val normalized = packageName?.trim()?.takeIf { it.isNotEmpty() }
        update { state ->
            state.copy(
                healthConnectOriginFilter = normalized,
                watchSession = state.watchSession.copy(
                    lastHealthDailySteps = -1,
                    lastHealthEpochDay = 0L
                ),
                lastStatusBanner = if (normalized == null) {
                    "Health Connect step source -> All Sources (Merged)."
                } else {
                    val label = state.detectedHealthConnectSources[normalized] ?: normalized
                    "Health Connect step source -> $label only."
                }
            )
        }
    }

    suspend fun updateDetectedHealthConnectSources(sources: Map<String, String>) {
        update { state ->
            if (state.detectedHealthConnectSources == sources) {
                state
            } else {
                state.copy(detectedHealthConnectSources = sources)
            }
        }
    }

    suspend fun consumePendingRouteEncounter(): WalkerPokemon? {
        var found: WalkerPokemon? = null
        update { state ->
            found = state.pendingRouteEncounter
            if (found == null) state else state.copy(pendingRouteEncounter = null)
        }
        return found
    }

    private fun ensureHydratedState(state: CompanionState): CompanionState {
        val ot = state.trainerOtName
        val tid = state.trainerTid
        val sid = state.trainerSid
        val hydratedBox = state.pcBox.map {
            NationalDexCatalog.hydrateCompanion(it, defaultOt = ot, defaultTid = tid, defaultSid = sid)
        }
        val hydratedActive = state.watchSession.activePokemon?.let {
            NationalDexCatalog.hydrateCompanion(it, defaultOt = ot, defaultTid = tid, defaultSid = sid)
        }
        val validIds = hydratedBox.map { it.id }.toSet()
        val hydratedTeam = state.battleTeamIds.filter { it in validIds }
        val sanitizedSources = state.detectedHealthConnectSources.mapValues { (pkg, label) ->
            if (HealthConnectStepClient.isSuspiciousRawLabel(label)) {
                HealthConnectStepClient.friendlySourceName(context, pkg)
            } else {
                label
            }
        }
        val hydratedSession = state.watchSession.copy(
            activePokemon = hydratedActive,
            trainerOtName = state.watchSession.trainerOtName.ifBlank { ot },
            trainerTid = if (state.watchSession.trainerOtName.isBlank()) tid else state.watchSession.trainerTid,
            trainerSid = if (state.watchSession.trainerOtName.isBlank()) sid else state.watchSession.trainerSid
        )
        val backfilledDex = backfillDiscoveries(
            current = state.discoveredDex,
            box = hydratedBox,
            session = hydratedSession
        )
        val caughtIds = backfilledDex.filterValues { it.caught }.keys
        val courseCaughtIds = CourseCatalog.effectiveWildPool(CourseCatalog.findById(hydratedSession.courseId))
            .map { it.speciesId }
            .filter { it in caughtIds }
            .toSet()
        val finalHydratedSession = hydratedSession.copy(
            caughtCourseSpeciesIds = hydratedSession.caughtCourseSpeciesIds + courseCaughtIds
        )
        val ensuredSalt = if (state.pkShopUserSalt == 0L) {
            SecureRandom().nextLong().let { if (it == 0L) 1L else it }
        } else {
            state.pkShopUserSalt
        }
        val ensuredEvents = if (state.cachedEvents.isEmpty()) {
            EventEngine.bundledManifest().events
        } else {
            state.cachedEvents
        }
        return if (
            hydratedBox == state.pcBox &&
            finalHydratedSession == state.watchSession &&
            hydratedTeam == state.battleTeamIds &&
            sanitizedSources == state.detectedHealthConnectSources &&
            backfilledDex == state.discoveredDex &&
            ensuredSalt == state.pkShopUserSalt &&
            ensuredEvents == state.cachedEvents
        ) {
            state
        } else {
            state.copy(
                pcBox = hydratedBox,
                battleTeamIds = hydratedTeam,
                detectedHealthConnectSources = sanitizedSources,
                discoveredDex = backfilledDex,
                watchSession = finalHydratedSession,
                pkShopUserSalt = ensuredSalt,
                cachedEvents = ensuredEvents
            )
        }
    }

    private fun backfillDiscoveries(
        current: Map<Int, DexDiscoveryRecord>,
        box: List<WalkerPokemon>,
        session: StrollSession
    ): Map<Int, DexDiscoveryRecord> {
        val activeCourseName = CourseCatalog.findById(session.courseId).name
        var next: MutableMap<Int, DexDiscoveryRecord>? = null
        fun ensureEntry(dex: Int, routeLabel: String, caught: Boolean) {
            val map = next ?: current
            val existing = map[dex]
            if (existing == null) {
                val mutable = next ?: current.toMutableMap().also { next = it }
                mutable[dex] = DexDiscoveryRecord(
                    dexNumber = dex,
                    discoveredRouteName = routeLabel,
                    discoveredAtEpochMs = 0L,
                    timesSeen = 1,
                    caught = caught
                )
            } else if (caught && !existing.caught) {
                val mutable = next ?: current.toMutableMap().also { next = it }
                mutable[dex] = existing.copy(caught = true)
            }
        }
        // Upgrade legacy pre-v1.5.1 caught entries that originated from owned box/transfers/evolutions
        current.values.forEach { rec ->
            if (!rec.caught) {
                val route = rec.discoveredRouteName
                val looksOwned = route.startsWith("Evolved from") ||
                    route == "Companion Box" ||
                    route == "Transfer Hub" ||
                    route == "Save-Sync" ||
                    route.contains("PKForge", ignoreCase = true)
                if (looksOwned) {
                    ensureEntry(rec.dexNumber, route, caught = true)
                }
            }
        }
        box.forEach { mon ->
            ensureEntry(mon.speciesId, mon.originSource.ifBlank { "Companion Box" }, caught = true)
        }
        session.activePokemon?.let { mon ->
            ensureEntry(mon.speciesId, mon.originSource.ifBlank { activeCourseName }, caught = true)
        }
        session.caughtVisitors.forEach { mon ->
            ensureEntry(mon.speciesId, activeCourseName, caught = true)
        }
        session.seenSpeciesIds.forEach { dex ->
            ensureEntry(dex, activeCourseName, caught = false)
        }
        return next ?: current
    }

    private fun recordDiscoveries(
        current: Map<Int, DexDiscoveryRecord>,
        speciesWithLocation: List<Pair<Int, String>>,
        now: Long = System.currentTimeMillis(),
        markCaught: Boolean = false
    ): Map<Int, DexDiscoveryRecord> {
        if (speciesWithLocation.isEmpty()) return current
        val next = current.toMutableMap()
        speciesWithLocation.forEach { (dex, routeLabel) ->
            val cleanRoute = routeLabel.ifBlank { "PKWalker Trail" }
            val existing = next[dex]
            if (existing == null) {
                next[dex] = DexDiscoveryRecord(
                    dexNumber = dex,
                    discoveredRouteName = cleanRoute,
                    discoveredAtEpochMs = now,
                    timesSeen = 1,
                    caught = markCaught
                )
            } else {
                next[dex] = existing.copy(
                    discoveredRouteName = existing.discoveredRouteName.ifBlank { cleanRoute },
                    discoveredAtEpochMs = if (existing.discoveredAtEpochMs > 0L) existing.discoveredAtEpochMs else now,
                    timesSeen = existing.timesSeen + 1,
                    caught = existing.caught || markCaught
                )
            }
        }
        return next
    }

    suspend fun recordSeenSpecies(speciesIds: List<Int>, locationLabel: String) {
        val cleanIds = speciesIds.filter { it > 0 }.distinct()
        if (cleanIds.isEmpty()) return
        val now = System.currentTimeMillis()
        update { state ->
            val nextDex = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = cleanIds.map { it to locationLabel },
                now = now,
                markCaught = false
            )
            state.copy(discoveredDex = nextDex)
        }
    }

    suspend fun addPokemonToBox(pokemon: List<WalkerPokemon>, banner: String) {
        val now = System.currentTimeMillis()
        update { state ->
            val nextDex = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = pokemon.map { it.speciesId to it.originSource.ifBlank { "Transfer Hub" } },
                now = now,
                markCaught = true
            )
            state.copy(
                pcBox = pokemon + state.pcBox,
                discoveredDex = nextDex,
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
                parkResidentIds = state.parkResidentIds.filterNot { it == pokemonId },
                battleTeamIds = state.battleTeamIds.filterNot { it == pokemonId }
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
        val now = System.currentTimeMillis()
        update { state ->
            val merged = PkWalkerEngine.mergeSyncedSession(state.watchSession, session)
            val routeName = CourseCatalog.findById(merged.courseId).name
            var nextDex = state.discoveredDex
            merged.activePokemon?.let { mon ->
                if (nextDex[mon.speciesId]?.caught != true) {
                    nextDex = recordDiscoveries(nextDex, listOf(mon.speciesId to routeName), now, markCaught = true)
                }
            }
            merged.caughtVisitors.forEach { visitor ->
                if (nextDex[visitor.speciesId]?.caught != true) {
                    nextDex = recordDiscoveries(nextDex, listOf(visitor.speciesId to routeName), now, markCaught = true)
                }
            }
            merged.seenSpeciesIds.forEach { dex ->
                if (dex !in nextDex) {
                    nextDex = recordDiscoveries(nextDex, listOf(dex to routeName), now, markCaught = false)
                }
            }
            val nextState = state.copy(
                watchSession = merged,
                discoveredDex = nextDex,
                theme = merged.theme,
                selectedCourseId = merged.courseId,
                watchLastContactEpochMs = now
            )
            val deltaSteps = (merged.lifetimeSteps - state.watchSession.lifetimeSteps).coerceAtLeast(0L).toInt()
            val deltaVisitors = (merged.totalVisitorsCaught - state.watchSession.totalVisitorsCaught).coerceAtLeast(0)
            val deltaDowsing = ((merged.totalItemsFound - state.watchSession.totalItemsFound) -
                (merged.totalGiftsReceived - state.watchSession.totalGiftsReceived)).coerceAtLeast(0)
            val deltaGifts = (merged.totalGiftsReceived - state.watchSession.totalGiftsReceived).coerceAtLeast(0)
            creditActiveEvent(
                nextState,
                deltaSteps = deltaSteps,
                visitors = deltaVisitors,
                dowsing = deltaDowsing,
                gifts = deltaGifts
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
            if (state.watchSession.stepTrackingSource == StepTrackingSource.HEALTH_APP) return@update state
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
            val nextState = state.copy(
                watchSession = stepped,
                lastPhoneStepCounterValue = outcome.newBaselineReading,
                lastPhoneBootCount = outcome.newBootCount,
                lastPhoneStepTimestampMs = outcome.newTimestampMs
            )
            creditActiveEvent(nextState, deltaSteps = outcome.deltaSteps)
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
                trainerOtName = state.trainerOtName,
                trainerTid = state.trainerTid,
                trainerSid = state.trainerSid,
                stepsThisStroll = 0,
                xpEarnedThisStroll = 0L,
                pendingLevelUps = 0,
                caughtVisitors = emptyList(),
                foundItems = emptyList(),
                strollStartedAtEpochMs = now,
                lastCompanionTickEpochMs = now,
                currentHourBucket = now / PkWalkerEngine.ONE_HOUR_MS,
                stepsInCurrentHour = 0,
                lastGiftOrBoredEpochMs = maxOf(current.lastGiftOrBoredEpochMs, now),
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
                phoneWattsEarned = result.session.phoneWattsEarned + result.wattsAwarded.toLong(),
                updatedAtEpochMs = nowEpochMs
            )
            is WakeGiftResult.BoredComment -> result.session.copy(updatedAtEpochMs = nowEpochMs)
            is WakeGiftResult.NoEvent -> result.session.copy(updatedAtEpochMs = nowEpochMs)
            is WakeGiftResult.Cooldown -> timed.copy(updatedAtEpochMs = nowEpochMs)
        }
        val banner = when (result) {
            is WakeGiftResult.ItemGift -> incremented.lastEventText
            is WakeGiftResult.WattsGift -> incremented.lastEventText
            is WakeGiftResult.BoredComment -> result.message
            is WakeGiftResult.Cooldown -> "Next gift check ready in ~${result.remainingMinutes}m."
            is WakeGiftResult.NoEvent -> result.message.ifBlank { "$partnerName didn't find a gift this time." }
        }
        update { state ->
            val nextState = state.copy(
                watchSession = incremented,
                lastStatusBanner = banner
            )
            if (result is WakeGiftResult.ItemGift || result is WakeGiftResult.WattsGift) {
                creditActiveEvent(nextState, gifts = 1)
            } else {
                nextState
            }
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
            val stamped = result.updatedSession.copy(
                phoneWattsSpent = result.updatedSession.phoneWattsSpent + PkWalkerEngine.RADAR_COST_WATTS.toLong(),
                updatedAtEpochMs = now
            )
            val routeName = CourseCatalog.findById(stamped.courseId).name
            update { state ->
                val nextDex = recordDiscoveries(
                    current = state.discoveredDex,
                    speciesWithLocation = listOf(result.battle.wildPokemon.speciesId to routeName),
                    now = now,
                    markCaught = false
                )
                state.copy(
                    watchSession = stamped,
                    discoveredDex = nextDex,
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
            var nextDex = state.discoveredDex
            val next = if (battle.caught) {
                val maxVisitors = PkWalkerEngine.maxVisitorsFor(current)
                if (current.caughtVisitors.size >= maxVisitors) {
                    current.copy(
                        lastEventText = "Visitor bag full ($maxVisitors/$maxVisitors)! Return Stroll to Box first.",
                        updatedAtEpochMs = now
                    )
                } else {
                    val committed = PkWalkerEngine.commitCaughtVisitor(current, battle.wildPokemon)
                    val course = CourseCatalog.findById(current.courseId)
                    val encMinSteps = CourseCatalog.effectiveWildPool(course)
                        .firstOrNull { it.speciesId == battle.wildPokemon.speciesId }?.minSteps ?: 0
                    val isRare = battle.wildPokemon.isShiny || encMinSteps >= 3000 || battle.wildPokemon.level >= 15
                    val isLegendary = battle.wildPokemon.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS
                    nextDex = recordDiscoveries(
                        current = nextDex,
                        speciesWithLocation = listOf(battle.wildPokemon.speciesId to course.name),
                        now = now,
                        markCaught = true
                    )
                    committed.copy(
                        totalVisitorsCaught = current.totalVisitorsCaught + 1,
                        rareVisitorsCaught = current.rareVisitorsCaught + if (isRare) 1 else 0,
                        legendaryEncountered = current.legendaryEncountered + if (isLegendary) 1 else 0,
                        shinyEncountered = current.shinyEncountered + if (battle.wildPokemon.isShiny) 1 else 0,
                        updatedAtEpochMs = now
                    )
                }
            } else {
                current.copy(lastEventText = battle.message, updatedAtEpochMs = now)
            }
            val nextState = state.copy(
                watchSession = next,
                discoveredDex = nextDex,
                lastStatusBanner = next.lastEventText
            )
            if (battle.caught && next.totalVisitorsCaught > current.totalVisitorsCaught) {
                creditActiveEvent(nextState, visitors = 1)
            } else {
                nextState
            }
        }
        return current().watchSession
    }

    suspend fun startPhoneDowsing(): DowsingStartResult {
        val now = System.currentTimeMillis()
        val currentSession = accumulateCompanionTime(current().watchSession, now)
        val result = PkWalkerEngine.startDowsing(currentSession)
        if (result is DowsingStartResult.Ready) {
            val stamped = result.updatedSession.copy(
                phoneWattsSpent = result.updatedSession.phoneWattsSpent + PkWalkerEngine.DOWSING_COST_WATTS.toLong(),
                updatedAtEpochMs = now
            )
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
            val nextState = state.copy(
                watchSession = next,
                lastStatusBanner = next.lastEventText
            )
            if (dowsingState.won) {
                creditActiveEvent(nextState, dowsing = 1)
            } else {
                nextState
            }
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

    suspend fun setSyncPerformanceMode(mode: SyncPerformanceMode): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val next = accumulateCompanionTime(state.watchSession, now).copy(
                syncPerformanceMode = mode,
                updatedAtEpochMs = now
            )
            state.copy(
                watchSession = next,
                lastStatusBanner = if (mode == SyncPerformanceMode.BATTERY_SAVER) {
                    "Sync Mode -> Battery Saver (batched updates for longer battery life)."
                } else {
                    "Sync Mode -> Responsive Sync (fast watch-phone updates)."
                }
            )
        }
        return current().watchSession
    }

    suspend fun setStepTrackingSource(source: StepTrackingSource): StrollSession {
        val now = System.currentTimeMillis()
        update { state ->
            val timed = accumulateCompanionTime(state.watchSession, now)
            val next = if (source == StepTrackingSource.HEALTH_APP) {
                timed.copy(
                    stepTrackingSource = source,
                    lastHealthDailySteps = -1,
                    lastHealthEpochDay = 0L,
                    updatedAtEpochMs = now
                )
            } else {
                timed.copy(
                    stepTrackingSource = source,
                    updatedAtEpochMs = now
                )
            }
            state.copy(
                watchSession = next,
                lastPhoneStepCounterValue = if (source == StepTrackingSource.BUILT_IN_SENSOR) -1L else state.lastPhoneStepCounterValue,
                lastPhoneBootCount = if (source == StepTrackingSource.BUILT_IN_SENSOR) -1 else state.lastPhoneBootCount,
                lastPhoneStepTimestampMs = if (source == StepTrackingSource.BUILT_IN_SENSOR) 0L else state.lastPhoneStepTimestampMs,
                lastStatusBanner = if (source == StepTrackingSource.HEALTH_APP) {
                    "Step Source -> Health App (Health Connect + Watch Health Services)."
                } else {
                    "Step Source -> Built-in Sensor (works standalone without Health Connect)."
                }
            )
        }
        return current().watchSession
    }

    suspend fun applyHealthConnectTodaySteps(todayTotal: Long): Pair<StrollSession?, Boolean> {
        var updatedToPush: StrollSession? = null
        var wattsChanged = false
        val today = LocalDate.now().toEpochDay()
        val now = System.currentTimeMillis()
        update { state ->
            val currentSession = state.watchSession
            if (currentSession.stepTrackingSource != StepTrackingSource.HEALTH_APP) {
                return@update state
            }
            val outcome = HealthDailyStepCalculator.computeDelta(
                previousHealthDailySteps = currentSession.lastHealthDailySteps,
                previousHealthEpochDay = currentSession.lastHealthEpochDay,
                reportedDailySteps = todayTotal.toInt(),
                todayEpochDay = today
            )
            val hasUpdatedDayOrCount =
                outcome.newHealthDailySteps != currentSession.lastHealthDailySteps ||
                    outcome.newHealthEpochDay != currentSession.lastHealthEpochDay ||
                    outcome.newTotalStepsToday > currentSession.totalStepsToday

            if (outcome.deltaSteps == 0 && !hasUpdatedDayOrCount) {
                return@update state
            }

            val baseWithHealth = currentSession.copy(
                lastHealthDailySteps = outcome.newHealthDailySteps,
                lastHealthEpochDay = outcome.newHealthEpochDay,
                totalStepsToday = maxOf(currentSession.totalStepsToday, outcome.newTotalStepsToday)
            )
            val nextSession = if (outcome.deltaSteps > 0) {
                val timed = accumulateCompanionTime(baseWithHealth, now)
                PkWalkerEngine.applySteps(timed, outcome.deltaSteps, nowEpochMs = now).session
                    .copy(
                        totalStepsToday = maxOf(timed.totalStepsToday, outcome.newTotalStepsToday),
                        updatedAtEpochMs = now
                    )
            } else {
                baseWithHealth.copy(updatedAtEpochMs = now)
            }
            wattsChanged = nextSession.watts != currentSession.watts
            updatedToPush = nextSession
            val nextState = state.copy(watchSession = nextSession)
            if (outcome.deltaSteps > 0) {
                creditActiveEvent(nextState, deltaSteps = outcome.deltaSteps)
            } else {
                nextState
            }
        }
        return updatedToPush to wattsChanged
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

    suspend fun setOptInAutoUpdate(enabled: Boolean) {
        update { state ->
            state.copy(
                optInAutoUpdate = enabled,
                lastStatusBanner = if (enabled) {
                    "Opt-in automatic phone update download & installer enabled."
                } else {
                    "Automatic update downloads turned OFF (prompt-only checks active)."
                }
            )
        }
    }

    suspend fun setOptInPushWatchUpdates(enabled: Boolean) {
        update { state ->
            state.copy(
                optInPushWatchUpdates = enabled,
                lastStatusBanner = if (enabled) {
                    "Built-in Wireless ADB Watch Updater enabled."
                } else {
                    "Built-in Wireless ADB Watch Updater disabled."
                }
            )
        }
    }

    suspend fun setSaveSyncEnabled(enabled: Boolean) {
        update { state ->
            state.copy(
                saveSyncEnabled = enabled,
                lastStatusBanner = if (enabled) {
                    "Local Save-Sync enabled (read-only auto-refresh on launch)."
                } else {
                    "Local Save-Sync auto-read disabled."
                }
            )
        }
    }

    suspend fun addOrUpdateLinkedSave(profile: LinkedSaveProfile, makeActive: Boolean = true) {
        update { state ->
            val updatedList = (state.linkedSaves.filterNot { it.uriString == profile.uriString } + profile)
                .sortedByDescending { it.lastReadEpochMs }
            state.copy(
                linkedSaves = updatedList,
                activeLinkedSaveUri = if (makeActive || state.activeLinkedSaveUri == null) profile.uriString else state.activeLinkedSaveUri
            )
        }
    }

    suspend fun setActiveLinkedSave(uriString: String?) {
        update { state ->
            state.copy(activeLinkedSaveUri = uriString)
        }
    }

    suspend fun removeLinkedSave(uriString: String) {
        update { state ->
            val remaining = state.linkedSaves.filterNot { it.uriString == uriString }
            val nextActive = if (state.activeLinkedSaveUri == uriString) {
                remaining.firstOrNull()?.uriString
            } else {
                state.activeLinkedSaveUri
            }
            state.copy(
                linkedSaves = remaining,
                activeLinkedSaveUri = nextActive,
                lastStatusBanner = "Removed linked save profile."
            )
        }
    }

    suspend fun applySaveTransferToBox(
        added: List<WalkerPokemon>,
        removedIds: Set<String>,
        statusBanner: String
    ) {
        val now = System.currentTimeMillis()
        update { state ->
            val filtered = state.pcBox.filterNot { it.id in removedIds }
            val updatedBox = added + filtered
            val validIds = updatedBox.map { it.id }.toSet()
            val nextDex = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = added.map { it.speciesId to it.originSource.ifBlank { "Save-Sync" } },
                now = now,
                markCaught = true
            )
            state.copy(
                pcBox = updatedBox,
                parkResidentIds = state.parkResidentIds.filter { it in validIds },
                battleTeamIds = state.battleTeamIds.filter { it in validIds },
                discoveredDex = nextDex,
                transfersCompletedCount = state.transfersCompletedCount + if (added.isNotEmpty() || removedIds.isNotEmpty()) 1 else 0,
                lastStatusBanner = statusBanner
            )
        }
    }

    suspend fun recordAdbWatchInfo(host: String, paired: Boolean) {
        val clean = host.trim()
        update { state ->
            state.copy(
                lastAdbWatchHost = clean.ifBlank { state.lastAdbWatchHost },
                adbWatchPaired = state.adbWatchPaired || paired
            )
        }
    }

    suspend fun recordWatchVersionInfo(info: WatchVersionInfo) {
        val now = System.currentTimeMillis()
        update { state ->
            state.copy(
                watchVersionInfo = info.copy(
                    reportedAtEpochMs = if (info.reportedAtEpochMs > 0L) info.reportedAtEpochMs else now
                ),
                watchLastContactEpochMs = now
            )
        }
    }

    suspend fun recordWatchUpdateStatus(status: WatchUpdateStatusPayload) {
        val now = System.currentTimeMillis()
        update { state ->
            state.copy(
                watchUpdateStatus = status.copy(
                    timestampEpochMs = if (status.timestampEpochMs > 0L) status.timestampEpochMs else now
                ),
                watchLastContactEpochMs = now,
                lastStatusBanner = "Watch (${status.target}): ${status.message}"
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
                seenSpeciesIds = emptySet(),
                lastCompanionTickEpochMs = 0L,
                lastEventText = "Returned from stroll!",
                updatedAtEpochMs = now
            )
            val routeName = CourseCatalog.findById(timed.courseId).name
            val unseenSeenIds = timed.seenSpeciesIds.filter { it !in state.discoveredDex }
            val withSeen = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = unseenSeenIds.map { it to routeName },
                now = now,
                markCaught = false
            )
            val nextDex = recordDiscoveries(
                current = withSeen,
                speciesWithLocation = summary.caughtVisitors.map { it.speciesId to routeName },
                now = now,
                markCaught = true
            )
            state.copy(
                pcBox = updatedBox,
                bagItems = mergedItems,
                discoveredDex = nextDex,
                transfersCompletedCount = state.transfersCompletedCount + 1,
                watchSession = clearedSession,
                lastStatusBanner = "Returned stroll: +${summary.xpApplied} XP (+${summary.levelsGained} Lv), ${summary.caughtVisitors.size} visitors, ${summary.foundItems.size} items!"
            )
        }
        return current().watchSession
    }

    suspend fun setUiScalePercent(percent: Int) {
        val clamped = percent.coerceIn(75, 120)
        update { state ->
            state.copy(uiScalePercent = clamped)
        }
    }

    suspend fun selectCourse(courseId: String): StrollSession {
        val now = System.currentTimeMillis()
        val course = CourseCatalog.findById(courseId)
        update { state ->
            val current = state.watchSession
            val clearingIncense = current.activeIncenseSpeciesId != null && courseId != current.activeIncenseCourseId
            val caughtIds = state.discoveredDex.filterValues { it.caught }.keys
            val routeCaught = CourseCatalog.effectiveWildPool(course)
                .map { it.speciesId }
                .filter { it in caughtIds }
                .toSet()
            state.copy(
                selectedCourseId = courseId,
                watchSession = current.copy(
                    courseId = courseId,
                    activeIncenseSpeciesId = if (clearingIncense) null else current.activeIncenseSpeciesId,
                    activeIncenseCourseId = if (clearingIncense) null else current.activeIncenseCourseId,
                    caughtCourseSpeciesIds = routeCaught,
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = if (clearingIncense) {
                    "Route -> ${course.name} (Route Incense wore off)."
                } else {
                    "Route -> ${course.name}"
                }
            )
        }
        return current().watchSession
    }

    suspend fun activateRouteIncense(speciesId: Int): Boolean {
        val now = System.currentTimeMillis()
        var activated = false
        update { state ->
            val courseId = state.watchSession.courseId.ifBlank { state.selectedCourseId }
            val course = CourseCatalog.findById(courseId)
            val validTarget = CourseCatalog.effectiveWildPool(course).any { it.speciesId == speciesId }
            val owned = state.bagItems.firstOrNull { ItemCatalog.isIncense(it.name) }?.quantity ?: 0
            if (!validTarget || owned <= 0) {
                return@update state
            }
            val meta = NationalDexCatalog.lookup(speciesId)
            activated = true
            state.copy(
                bagItems = decrementBagItem(state.bagItems, "Route Incense"),
                watchSession = state.watchSession.copy(
                    activeIncenseSpeciesId = speciesId,
                    activeIncenseCourseId = courseId,
                    lastEventText = "Route Incense active: ${meta.name} (60%) on ${course.name}!",
                    updatedAtEpochMs = now
                ),
                lastStatusBanner = "Route Incense active for ${meta.name} on ${course.name}! Boosted (60%) until caught or route changed."
            )
        }
        return activated
    }

    suspend fun updateEventsCatalog(manifest: EventCatalogManifest, fromRemote: Boolean) {
        val now = System.currentTimeMillis()
        update { state ->
            val incoming = manifest.events
            if (incoming.isEmpty()) return@update state
            val playableIds = incoming.filter { EventEngine.isPlayable(it) }.map { it.id }.toSet()
            val nextActiveId = when {
                state.activeEventId != null && state.activeEventId in playableIds -> state.activeEventId
                else -> incoming.firstOrNull { it.status == EventPassStatus.ACTIVE }?.id
                    ?: incoming.firstOrNull { EventEngine.isPlayable(it) }?.id
            }
            state.copy(
                cachedEvents = incoming,
                activeEventId = nextActiveId,
                lastEventsSyncEpochMs = if (fromRemote) now else state.lastEventsSyncEpochMs,
                lastStatusBanner = if (fromRemote) {
                    "Synced ${incoming.size} event pass(es) from GitHub!"
                } else {
                    state.lastStatusBanner
                }
            )
        }
    }

    suspend fun setActiveEvent(eventId: String) {
        update { state ->
            val def = state.cachedEvents.firstOrNull { it.id == eventId } ?: return@update state
            if (!EventEngine.isPlayable(def)) {
                return@update state.copy(lastStatusBanner = "${def.title} is upcoming and cannot be activated yet.")
            }
            state.copy(
                activeEventId = eventId,
                lastStatusBanner = "Active Event Pass -> ${def.title}"
            )
        }
    }

    suspend fun claimEventTier(eventId: String, tierNumber: Int): Boolean {
        var claimed = false
        val now = System.currentTimeMillis()
        update { state ->
            val def = state.cachedEvents.firstOrNull { it.id == eventId } ?: return@update state
            val prog = state.eventProgressById[eventId] ?: EventProgressState(eventId = eventId)
            val tierDef = def.tiers.firstOrNull { it.tier == tierNumber } ?: return@update state
            if (prog.points < tierDef.requiredPoints || tierNumber in prog.claimedTiers) {
                return@update state
            }

            var nextWattsAdded = 0
            var nextBag = state.bagItems
            val addedCompanions = mutableListOf<WalkerPokemon>()
            var nextHabitats = state.unlockedParkHabitats
            var nextBadges = state.earnedEventBadges
            var nextDex = state.discoveredDex

            tierDef.rewards.forEach { reward ->
                when (reward.kind) {
                    EventRewardKind.WATTS -> nextWattsAdded += reward.watts.coerceAtLeast(0)
                    EventRewardKind.ITEM -> if (reward.itemName.isNotBlank()) {
                        repeat(reward.itemQuantity.coerceAtLeast(1)) {
                            nextBag = incrementBagItem(nextBag, reward.itemName)
                        }
                    }
                    EventRewardKind.COMPANION -> if (reward.speciesId in 1..NationalDexCatalog.MAX_DEX) {
                        val companion = EventEngine.materializeCompanion(
                            reward = reward,
                            eventTitle = def.title,
                            otName = state.trainerOtName,
                            otId = state.trainerTid,
                            otSid = state.trainerSid
                        )
                        addedCompanions += companion
                        nextDex = recordDiscoveries(
                            current = nextDex,
                            speciesWithLocation = listOf(companion.speciesId to def.title),
                            now = now,
                            markCaught = true
                        )
                    }
                    EventRewardKind.PARK_HABITAT -> {
                        val preset = def.habitatPreset
                        if (preset != null && nextHabitats.none { it.id == preset.id }) {
                            nextHabitats = nextHabitats + preset
                        }
                    }
                    EventRewardKind.BADGE -> {
                        val badge = reward.badgeTitle.ifBlank { reward.label }
                        if (badge.isNotBlank() && badge !in nextBadges) {
                            nextBadges = nextBadges + badge
                        }
                    }
                }
            }

            val updatedProg = prog.copy(claimedTiers = prog.claimedTiers + tierNumber)
            val nextSession = state.watchSession.copy(
                watts = state.watchSession.watts + nextWattsAdded,
                lifetimeWatts = state.watchSession.lifetimeWatts + nextWattsAdded.toLong(),
                phoneWattsEarned = state.watchSession.phoneWattsEarned + nextWattsAdded.toLong(),
                updatedAtEpochMs = if (nextWattsAdded > 0) now else state.watchSession.updatedAtEpochMs
            )
            claimed = true
            state.copy(
                pcBox = addedCompanions + state.pcBox,
                bagItems = nextBag,
                discoveredDex = nextDex,
                unlockedParkHabitats = nextHabitats,
                earnedEventBadges = nextBadges,
                eventProgressById = state.eventProgressById + (eventId to updatedProg),
                watchSession = nextSession,
                lastStatusBanner = "Claimed Tier ${tierDef.tier} (${tierDef.title}) from ${def.title}!"
            )
        }
        return claimed
    }

    private fun creditActiveEvent(
        state: CompanionState,
        deltaSteps: Int = 0,
        visitors: Int = 0,
        dowsing: Int = 0,
        gifts: Int = 0,
        routeBattlesWon: Int = 0,
        boostedBattlesWon: Int = 0,
        evolutions: Int = 0
    ): CompanionState {
        val activeId = state.activeEventId ?: return state
        val activeDef = state.cachedEvents.firstOrNull { it.id == activeId } ?: return state
        if (!EventEngine.isPlayable(activeDef)) return state
        if (deltaSteps <= 0 && visitors <= 0 && dowsing <= 0 && gifts <= 0 &&
            routeBattlesWon <= 0 && boostedBattlesWon <= 0 && evolutions <= 0
        ) {
            return state
        }
        val prev = state.eventProgressById[activeId] ?: EventProgressState(eventId = activeId)
        val updated = EventEngine.applyActivity(
            progress = prev,
            deltaSteps = deltaSteps,
            visitorsCaught = visitors,
            dowsingFinds = dowsing,
            giftsChecked = gifts,
            routeBattlesWon = routeBattlesWon,
            boostedBattlesWon = boostedBattlesWon,
            evolutionsCompleted = evolutions
        )
        return state.copy(eventProgressById = state.eventProgressById + (activeId to updated))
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
        val now = System.currentTimeMillis()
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
            val routeName = CourseCatalog.findById(state.watchSession.courseId).name
            val unseenSeenIds = state.watchSession.seenSpeciesIds.filter { it !in state.discoveredDex }
            val withSeen = recordDiscoveries(
                current = state.discoveredDex,
                speciesWithLocation = unseenSeenIds.map { it to routeName },
                now = now,
                markCaught = false
            )
            val nextDex = recordDiscoveries(
                current = withSeen,
                speciesWithLocation = payload.caughtVisitors.map { it.speciesId to routeName },
                now = now,
                markCaught = true
            )

            state.copy(
                pcBox = updatedBox,
                bagItems = mergedItems,
                discoveredDex = nextDex,
                transfersCompletedCount = state.transfersCompletedCount + 1,
                watchLastContactEpochMs = now,
                watchSession = state.watchSession.copy(
                    activePokemon = null,
                    stepsThisStroll = 0,
                    xpEarnedThisStroll = 0L,
                    pendingLevelUps = 0,
                    caughtVisitors = emptyList(),
                    foundItems = emptyList(),
                    seenSpeciesIds = emptySet(),
                    watts = payload.wattsRemaining,
                    lastCompanionTickEpochMs = 0L,
                    updatedAtEpochMs = System.currentTimeMillis()
                ),
                lastStatusBanner = "Returned stroll: +${payload.xpApplied} XP, ${payload.caughtVisitors.size} visitors, ${payload.foundItems.size} items!"
            )
        }
    }

    private fun evaluateHubAchievements(state: CompanionState): CompanionState {
        val allOwned = state.pcBox + listOfNotNull(state.watchSession.activePokemon)
        val combinedMetrics = buildHubMetrics(state)

        val eval = AchievementEngine.evaluate(
            existing = state.achievements,
            metrics = combinedMetrics
        )
        val unlockedEmblems = maxOf(
            state.watchSession.unlockedEmblemsCount,
            EmblemCatalog.countUnlocked(combinedMetrics)
        ).coerceIn(0, EmblemCatalog.MAX_EMBLEMS)

        val (unclaimedWatts, newlyClaimedIds) = AchievementEngine.calculateUnclaimedRewards(
            records = eval.records,
            alreadyClaimedIds = state.claimedAchievementRewardIds
        )
        val markedRecords = if (newlyClaimedIds.isEmpty()) {
            eval.records
        } else {
            eval.records.mapValues { (id, rec) ->
                if (id in newlyClaimedIds) rec.copy(rewardClaimed = true) else rec
            }
        }
        val isFirstMigration = !state.retroactiveAchievementGrantApplied
        val needsV151Recovery = state.retroactiveAchievementGrantApplied &&
            !state.v151AchievementWattRecoveryApplied &&
            state.watchSession.phoneWattsEarned == 0L
        val recoveryWatts = if (needsV151Recovery) {
            AchievementCatalog.allAchievements
                .filter { it.id in state.claimedAchievementRewardIds }
                .sumOf { it.rarity.wattReward }
        } else {
            0
        }
        val totalWattsAward = unclaimedWatts + recoveryWatts
        val now = System.currentTimeMillis()
        val nextSession = state.watchSession.copy(
            unlockedEmblemsCount = unlockedEmblems,
            watts = state.watchSession.watts + totalWattsAward,
            phoneWattsEarned = state.watchSession.phoneWattsEarned + totalWattsAward.toLong(),
            updatedAtEpochMs = if (totalWattsAward > 0 || unlockedEmblems != state.watchSession.unlockedEmblemsCount) {
                maxOf(state.watchSession.updatedAtEpochMs, now)
            } else {
                state.watchSession.updatedAtEpochMs
            }
        )
        return state.copy(
            achievements = markedRecords,
            claimedAchievementRewardIds = state.claimedAchievementRewardIds + newlyClaimedIds,
            retroactiveAchievementGrantApplied = true,
            v151AchievementWattRecoveryApplied = true,
            lastRetroactiveGrantWatts = when {
                isFirstMigration -> unclaimedWatts
                needsV151Recovery -> recoveryWatts
                else -> state.lastRetroactiveGrantWatts
            },
            lastRetroactiveGrantCount = when {
                isFirstMigration -> newlyClaimedIds.size
                needsV151Recovery -> state.claimedAchievementRewardIds.size + newlyClaimedIds.size
                else -> state.lastRetroactiveGrantCount
            },
            watchSession = nextSession
        )
    }

    companion object {
        fun buildHubMetrics(state: CompanionState): AchievementMetrics {
            val allOwned = state.pcBox + listOfNotNull(state.watchSession.activePokemon)
            val boxLegendary = allOwned.count { it.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS }
            val boxShiny = allOwned.count { it.isShiny }
            val highestLevel = allOwned.maxOfOrNull { it.level } ?: 0
            val selectedTeam = state.battleTeamIds
                .mapNotNull { id -> state.pcBox.firstOrNull { it.id == id } }
                .take(3)
            val watch = state.watchSession
            val snap = state.watchMetricsSnapshot

            val lifetimeWatts = maxOf(watch.lifetimeWatts, snap.lifetimeWatts)
            return AchievementMetrics(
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
                ),
                routeBattlesWon = state.routeBattlesWon,
                boostedBattlesWon = state.boostedBattlesWon,
                battleEncountersTriggered = state.battleEncountersTriggered,
                highestCompanionLevel = highestLevel,
                teamMembersLv60Plus = selectedTeam.count { it.level >= 60 },
                teamMembersLv80Plus = selectedTeam.count { it.level >= 80 },
                teamMembersLv100 = selectedTeam.count { it.level >= 100 },
                evolutionsCompleted = state.evolutionsCompleted,
                finalStageEvolutionsCompleted = state.finalStageEvolutionsCompleted,
                friendshipEvolutionsCompleted = state.friendshipEvolutionsCompleted,
                itemEvolutionsCompleted = state.itemEvolutionsCompleted,
                pkDexDiscoveredCount = state.discoveredDex.size,
                pkDexCompletedGenerations = PkDexEntryCatalog.completedGenerationsCount(state.discoveredDex.keys)
            )
        }
    }
}
