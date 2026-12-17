package com.pkwalker.wear.data

import android.content.Context
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pkwalker.shared.achievements.AchievementCatalog
import com.pkwalker.shared.achievements.AchievementEngine
import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.catalog.CourseCatalog
import com.pkwalker.shared.catalog.NationalDexCatalog
import com.pkwalker.shared.engine.DowsingStartResult
import com.pkwalker.shared.engine.DowsingState
import com.pkwalker.shared.engine.HealthDailyStepCalculator
import com.pkwalker.shared.engine.PkWalkerEngine
import com.pkwalker.shared.engine.PokeRadarBattleState
import com.pkwalker.shared.engine.RadarBattleAction
import com.pkwalker.shared.engine.RadarStartResult
import com.pkwalker.shared.engine.StepCounterDeltaCalculator
import com.pkwalker.shared.engine.WakeGiftResult
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.shared.model.TemperatureUnit
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.AchievementSyncPayload
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.ReturnStrollPayload
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.wear.complication.ComplicationRefreshHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.Locale

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(name = "pkwalker_wear")

data class StepApplyResult(
    val session: StrollSession,
    val deltaSteps: Int,
    val wattsChanged: Boolean,
    val newlyUnlockedAchievement: Boolean,
    val sensorReadSucceeded: Boolean = true
)

class WearSessionRepository(private val context: Context) {

    private object Keys {
        val SESSION_JSON = stringPreferencesKey("session_json")
        val LAST_DAILY_STEPS = longPreferencesKey("last_daily_steps")
        val LAST_HW_STEP_COUNTER = longPreferencesKey("last_hw_step_counter")
        val LAST_HW_BOOT_COUNT = intPreferencesKey("last_hw_boot_count")
        val LAST_HW_STEP_TS = longPreferencesKey("last_hw_step_ts")
        val LAST_STEP_EPOCH_DAY = longPreferencesKey("last_step_epoch_day")
        val ACHIEVEMENTS_JSON = stringPreferencesKey("achievements_json")
    }

    val sessionFlow: Flow<StrollSession> = context.wearDataStore.data.map { prefs ->
        val raw = prefs[Keys.SESSION_JSON]
        if (raw != null) {
            runCatching { PkWalkerJson.decodeSession(raw) }.getOrElse { defaultInitialSession() }
        } else {
            defaultInitialSession()
        }
    }

    suspend fun currentSession(): StrollSession = sessionFlow.first()

    suspend fun currentAchievements(): Map<String, AchievementProgressRecord> {
        val prefs = context.wearDataStore.data.first()
        val raw = prefs[Keys.ACHIEVEMENTS_JSON] ?: return emptyMap()
        return runCatching { PkWalkerJson.decode<Map<String, AchievementProgressRecord>>(raw) }
            .getOrDefault(emptyMap())
    }

    suspend fun currentAchievementPayload(): AchievementSyncPayload {
        val session = currentSession()
        val records = currentAchievements()
        return AchievementSyncPayload(
            records = records,
            metrics = buildMetrics(session)
        )
    }

    suspend fun saveSession(session: StrollSession, refreshComplications: Boolean = true) {
        val now = System.currentTimeMillis()
        val timedSession = accumulateCompanionTime(session, now)
            .let { it.copy(updatedAtEpochMs = maxOf(it.updatedAtEpochMs, now)) }
        var previousSession: StrollSession? = null
        var savedSession: StrollSession? = null
        context.wearDataStore.edit { prefs ->
            previousSession = prefs[Keys.SESSION_JSON]?.let {
                runCatching { PkWalkerJson.decodeSession(it) }.getOrNull()
            }
            val existingRecords = prefs[Keys.ACHIEVEMENTS_JSON]?.let {
                runCatching { PkWalkerJson.decode<Map<String, AchievementProgressRecord>>(it) }.getOrNull()
            } ?: emptyMap()

            val eval = AchievementEngine.evaluate(
                existing = existingRecords,
                metrics = buildMetrics(timedSession),
                nowEpochMs = now
            )
            val finalSession = if (eval.newlyUnlocked.isNotEmpty()) {
                timedSession.copy(lastEventText = "Award: ${eval.newlyUnlocked.first().title}!")
            } else {
                timedSession
            }

            prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(finalSession)
            prefs[Keys.ACHIEVEMENTS_JSON] = PkWalkerJson.encode(eval.records)
            savedSession = finalSession
        }
        if (refreshComplications && savedSession != null) {
            ComplicationRefreshHelper.requestDynamicForDiff(context, previousSession, savedSession!!)
        }
    }

    suspend fun applyDailyStepTotalFromSensor(dailyTotal: Long): StrollSession {
        val now = System.currentTimeMillis()
        var previousSession: StrollSession? = null
        var updatedSession: StrollSession? = null
        context.wearDataStore.edit { prefs ->
            val prevDaily = prefs[Keys.LAST_DAILY_STEPS] ?: dailyTotal
            val delta = if (dailyTotal >= prevDaily) {
                (dailyTotal - prevDaily).toInt().coerceAtMost(20_000)
            } else {
                dailyTotal.toInt().coerceAtMost(20_000)
            }
            prefs[Keys.LAST_DAILY_STEPS] = dailyTotal

            val current = prefs[Keys.SESSION_JSON]?.let {
                runCatching { PkWalkerJson.decodeSession(it) }.getOrNull()
            } ?: defaultInitialSession()
            previousSession = current

            val stepped = if (delta > 0) {
                PkWalkerEngine.applySteps(current, delta, nowEpochMs = now).session
            } else {
                current
            }
            val timed = accumulateCompanionTime(stepped, now)
            val existingRecords = prefs[Keys.ACHIEVEMENTS_JSON]?.let {
                runCatching { PkWalkerJson.decode<Map<String, AchievementProgressRecord>>(it) }.getOrNull()
            } ?: emptyMap()
            val eval = AchievementEngine.evaluate(existingRecords, buildMetrics(timed), now)
            val finalSession = if (eval.newlyUnlocked.isNotEmpty()) {
                timed.copy(lastEventText = "Award: ${eval.newlyUnlocked.first().title}!")
            } else {
                timed
            }

            prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(finalSession)
            prefs[Keys.ACHIEVEMENTS_JSON] = PkWalkerJson.encode(eval.records)
            updatedSession = finalSession
        }
        updatedSession?.let { ComplicationRefreshHelper.requestDynamicForDiff(context, previousSession, it) }
        return updatedSession ?: currentSession()
    }

    suspend fun applyHardwareStepCounterReading(
        sensorTotal: Long,
        refreshComplications: Boolean = true
    ): StepApplyResult {
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        val currentBootCount = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        }.getOrDefault(-1)
        var deltaApplied = 0
        var wattsChanged = false
        var newlyUnlockedAchievement = false
        var previousSession: StrollSession? = null
        var resultingSession: StrollSession? = null

        context.wearDataStore.edit { prefs ->
            val current = prefs[Keys.SESSION_JSON]?.let {
                runCatching { PkWalkerJson.decodeSession(it) }.getOrNull()
            } ?: defaultInitialSession()
            previousSession = current

            val prevDay = prefs[Keys.LAST_STEP_EPOCH_DAY]
            val dayChanged = prevDay != null && prevDay != today
            prefs[Keys.LAST_STEP_EPOCH_DAY] = today

            val baseSession = if (dayChanged) current.copy(totalStepsToday = 0) else current
            val prevReading = prefs[Keys.LAST_HW_STEP_COUNTER] ?: -1L
            val prevBootCount = prefs[Keys.LAST_HW_BOOT_COUNT] ?: -1
            val prevTs = prefs[Keys.LAST_HW_STEP_TS] ?: 0L

            val outcome = StepCounterDeltaCalculator.computeDelta(
                previousReading = prevReading,
                currentReading = sensorTotal,
                previousBootCount = prevBootCount,
                currentBootCount = currentBootCount,
                previousTimestampMs = prevTs,
                nowMs = now
            )

            prefs[Keys.LAST_HW_STEP_COUNTER] = outcome.newBaselineReading
            if (outcome.newBootCount >= 0) {
                prefs[Keys.LAST_HW_BOOT_COUNT] = outcome.newBootCount
            }
            if (outcome.newTimestampMs > 0L) {
                prefs[Keys.LAST_HW_STEP_TS] = outcome.newTimestampMs
            }

            if (outcome.deltaSteps <= 0) {
                val timed = accumulateCompanionTime(baseSession, now)
                if (dayChanged) {
                    prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(timed)
                }
                resultingSession = timed
                return@edit
            }

            deltaApplied = outcome.deltaSteps
            val stepped = PkWalkerEngine.applySteps(baseSession, deltaApplied, nowEpochMs = now).session
            val timed = accumulateCompanionTime(stepped, now)
            val existingRecords = prefs[Keys.ACHIEVEMENTS_JSON]?.let {
                runCatching { PkWalkerJson.decode<Map<String, AchievementProgressRecord>>(it) }.getOrNull()
            } ?: emptyMap()
            val eval = AchievementEngine.evaluate(existingRecords, buildMetrics(timed), now)
            newlyUnlockedAchievement = eval.newlyUnlocked.isNotEmpty()
            val finalSession = if (newlyUnlockedAchievement) {
                timed.copy(lastEventText = "Award: ${eval.newlyUnlocked.first().title}!")
            } else {
                timed
            }
            wattsChanged = finalSession.watts != current.watts

            prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(finalSession)
            prefs[Keys.ACHIEVEMENTS_JSON] = PkWalkerJson.encode(eval.records)
            resultingSession = finalSession
        }

        if (refreshComplications && deltaApplied > 0 && resultingSession != null) {
            ComplicationRefreshHelper.requestDynamicForDiff(context, previousSession, resultingSession!!)
        }
        return StepApplyResult(
            session = resultingSession ?: currentSession(),
            deltaSteps = deltaApplied,
            wattsChanged = wattsChanged,
            newlyUnlockedAchievement = newlyUnlockedAchievement,
            sensorReadSucceeded = true
        )
    }

    suspend fun syncDailyStepFloorFromHealthServices(dailyTotal: Long) {
        val today = LocalDate.now().toEpochDay()
        var refreshDailyStepsComplication = false
        context.wearDataStore.edit { prefs ->
            prefs[Keys.LAST_DAILY_STEPS] = dailyTotal
            val prevDay = prefs[Keys.LAST_STEP_EPOCH_DAY]
            prefs[Keys.LAST_STEP_EPOCH_DAY] = today
            val current = prefs[Keys.SESSION_JSON]?.let {
                runCatching { PkWalkerJson.decodeSession(it) }.getOrNull()
            } ?: defaultInitialSession()
            val dailyFloor = dailyTotal.toInt().coerceAtLeast(0)
            val baseToday = if (prevDay != null && prevDay != today) 0 else current.totalStepsToday
            val updatedToday = maxOf(baseToday, dailyFloor)
            if (updatedToday != current.totalStepsToday) {
                val updated = current.copy(
                    totalStepsToday = updatedToday,
                    updatedAtEpochMs = maxOf(current.updatedAtEpochMs, System.currentTimeMillis())
                )
                prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(updated)
                refreshDailyStepsComplication = updated.showDailyStepsOnWatchFace
            }
        }
        if (refreshDailyStepsComplication) {
            ComplicationRefreshHelper.requestSteps(context)
        }
    }

    suspend fun setShowDailyStepsOnWatchFace(showDaily: Boolean) {
        val current = currentSession()
        saveSession(current.copy(showDailyStepsOnWatchFace = showDaily), refreshComplications = true)
    }

    suspend fun setSyncPerformanceMode(mode: SyncPerformanceMode): StrollSession {
        val current = currentSession()
        saveSession(
            current.copy(
                syncPerformanceMode = mode,
                lastEventText = "Sync -> ${mode.shortLabel}"
            ),
            refreshComplications = false
        )
        return currentSession()
    }

    suspend fun setStepTrackingSource(source: StepTrackingSource): StrollSession {
        val current = currentSession()
        val updated = if (source == StepTrackingSource.HEALTH_APP) {
            current.copy(
                stepTrackingSource = source,
                lastHealthDailySteps = -1,
                lastHealthEpochDay = 0L,
                lastEventText = "Steps -> Health App"
            )
        } else {
            current.copy(
                stepTrackingSource = source,
                lastEventText = "Steps -> Built-in Sensor"
            )
        }
        saveSession(updated, refreshComplications = false)
        return currentSession()
    }

    suspend fun applyHealthDailySteps(dailyTotal: Long): StepApplyResult {
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toEpochDay()
        var deltaApplied = 0
        var wattsChanged = false
        var newlyUnlockedAchievement = false
        var previousSession: StrollSession? = null
        var resultingSession: StrollSession? = null

        context.wearDataStore.edit { prefs ->
            prefs[Keys.LAST_DAILY_STEPS] = dailyTotal
            prefs[Keys.LAST_STEP_EPOCH_DAY] = today

            val current = prefs[Keys.SESSION_JSON]?.let {
                runCatching { PkWalkerJson.decodeSession(it) }.getOrNull()
            } ?: defaultInitialSession()
            previousSession = current

            val outcome = HealthDailyStepCalculator.computeDelta(
                previousHealthDailySteps = current.lastHealthDailySteps,
                previousHealthEpochDay = current.lastHealthEpochDay,
                reportedDailySteps = dailyTotal.toInt(),
                todayEpochDay = today
            )

            val baseWithHealth = current.copy(
                lastHealthDailySteps = outcome.newHealthDailySteps,
                lastHealthEpochDay = outcome.newHealthEpochDay,
                totalStepsToday = maxOf(current.totalStepsToday, outcome.newTotalStepsToday)
            )

            val timed = if (outcome.deltaSteps > 0) {
                deltaApplied = outcome.deltaSteps
                val stepped = PkWalkerEngine.applySteps(baseWithHealth, outcome.deltaSteps, nowEpochMs = now).session
                    .copy(totalStepsToday = maxOf(baseWithHealth.totalStepsToday, outcome.newTotalStepsToday))
                accumulateCompanionTime(stepped, now)
            } else {
                accumulateCompanionTime(baseWithHealth, now)
            }

            val existingRecords = prefs[Keys.ACHIEVEMENTS_JSON]?.let {
                runCatching { PkWalkerJson.decode<Map<String, AchievementProgressRecord>>(it) }.getOrNull()
            } ?: emptyMap()
            val eval = AchievementEngine.evaluate(existingRecords, buildMetrics(timed), now)
            newlyUnlockedAchievement = eval.newlyUnlocked.isNotEmpty()
            val finalSession = if (newlyUnlockedAchievement) {
                timed.copy(
                    lastEventText = "Award: ${eval.newlyUnlocked.first().title}!",
                    updatedAtEpochMs = now
                )
            } else {
                timed.copy(updatedAtEpochMs = maxOf(timed.updatedAtEpochMs, now))
            }
            wattsChanged = finalSession.watts != current.watts

            prefs[Keys.SESSION_JSON] = PkWalkerJson.encodeSession(finalSession)
            prefs[Keys.ACHIEVEMENTS_JSON] = PkWalkerJson.encode(eval.records)
            resultingSession = finalSession
        }

        if (resultingSession != null) {
            ComplicationRefreshHelper.requestDynamicForDiff(context, previousSession, resultingSession!!)
        }
        return StepApplyResult(
            session = resultingSession ?: currentSession(),
            deltaSteps = deltaApplied,
            wattsChanged = wattsChanged,
            newlyUnlockedAchievement = newlyUnlockedAchievement,
            sensorReadSucceeded = true
        )
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit): StrollSession {
        val current = currentSession()
        saveSession(
            current.copy(
                temperatureUnit = unit,
                temperatureUnitManuallySet = true
            ),
            refreshComplications = true
        )
        return currentSession()
    }

    suspend fun addTestSteps(steps: Int = 100): StrollSession {
        val current = currentSession()
        val result = PkWalkerEngine.applySteps(current, steps)
        saveSession(result.session)
        return currentSession()
    }

    suspend fun setTheme(theme: DisplayTheme) {
        val current = currentSession()
        saveSession(current.copy(theme = theme))
    }

    suspend fun setCourse(courseId: String) {
        val current = currentSession()
        val course = CourseCatalog.findById(courseId)
        val clearedIncense = current.activeIncenseSpeciesId != null && courseId != current.activeIncenseCourseId
        saveSession(
            current.copy(
                courseId = courseId,
                activeIncenseSpeciesId = if (clearedIncense) null else current.activeIncenseSpeciesId,
                activeIncenseCourseId = if (clearedIncense) null else current.activeIncenseCourseId,
                lastEventText = "Moved to ${course.name}"
            )
        )
    }

    suspend fun setWeather(weather: WeatherState) {
        val current = currentSession()
        saveSession(current.copy(weather = weather))
    }

    suspend fun toggleUncappedXp(enabled: Boolean) {
        val current = currentSession()
        saveSession(current.copy(uncappedXpMode = enabled))
    }

    suspend fun setUnlockAllCourses(enabled: Boolean) {
        val current = currentSession()
        saveSession(current.copy(unlockAllCourses = enabled))
    }

    suspend fun acceptPhoneSessionSync(incoming: StrollSession) {
        val current = currentSession()
        val merged = PkWalkerEngine.mergeSyncedSession(current, incoming)
        saveSession(merged, refreshComplications = true)
    }

    suspend fun checkWakeGift(nowEpochMs: Long = System.currentTimeMillis()): WakeGiftResult {
        val current = accumulateCompanionTime(currentSession(), nowEpochMs)
        val result = PkWalkerEngine.evaluateWakeGift(current, nowEpochMs = nowEpochMs)
        val incremented = when (result) {
            is WakeGiftResult.ItemGift -> result.session.copy(
                totalItemsFound = result.session.totalItemsFound + 1,
                totalGiftsReceived = result.session.totalGiftsReceived + 1
            )
            is WakeGiftResult.WattsGift -> result.session.copy(
                totalGiftsReceived = result.session.totalGiftsReceived + 1
            )
            else -> result.session
        }
        saveSession(incremented)
        return when (result) {
            is WakeGiftResult.ItemGift -> result.copy(session = currentSession())
            is WakeGiftResult.WattsGift -> result.copy(session = currentSession())
            is WakeGiftResult.BoredComment -> result.copy(session = currentSession())
            is WakeGiftResult.Cooldown -> result.copy(session = currentSession())
            is WakeGiftResult.NoEvent -> result.copy(session = currentSession())
        }
    }

    suspend fun acceptIncomingPokemon(command: SendPokemonCommand) {
        val current = currentSession()
        val now = System.currentTimeMillis()
        val isLegendary = command.pokemon.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS
        val updated = current.copy(
            activePokemon = command.pokemon,
            courseId = command.courseId,
            theme = command.theme,
            weather = command.weather,
            unlockAllCourses = command.unlockAllCourses,
            trainerOtName = command.pokemon.otName.ifBlank { current.trainerOtName },
            trainerTid = if (command.pokemon.otName.isNotBlank()) command.pokemon.otId else current.trainerTid,
            trainerSid = if (command.pokemon.otName.isNotBlank()) command.pokemon.otSecretId else current.trainerSid,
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
            shinyEncountered = current.shinyEncountered + if (command.pokemon.isShiny) 1 else 0,
            lastEventText = "${command.pokemon.nickname} joined the stroll!"
        )
        saveSession(updated)
    }

    suspend fun prepareReturnStrollPayload(): ReturnStrollPayload {
        val current = accumulateCompanionTime(currentSession(), System.currentTimeMillis())
        val summary = PkWalkerEngine.completeStroll(current)
        val payload = ReturnStrollPayload(
            updatedPartner = summary.updatedPartner,
            caughtVisitors = summary.caughtVisitors,
            foundItems = summary.foundItems,
            stepsWalked = summary.stepsWalked,
            xpApplied = summary.xpApplied,
            wattsRemaining = current.watts
        )
        val reset = current.copy(
            activePokemon = null,
            stepsThisStroll = 0,
            xpEarnedThisStroll = 0L,
            pendingLevelUps = 0,
            caughtVisitors = emptyList(),
            foundItems = emptyList(),
            seenSpeciesIds = emptySet(),
            lastCompanionTickEpochMs = 0L,
            lastEventText = "Returned from stroll!"
        )
        saveSession(reset)
        return payload
    }

    suspend fun startRadar(): RadarStartResult {
        val current = currentSession()
        val result = PkWalkerEngine.startPokeRadar(current)
        if (result is RadarStartResult.Ready) {
            saveSession(result.updatedSession)
        }
        return result
    }

    suspend fun resolveRadarCapture(battle: PokeRadarBattleState): StrollSession {
        val current = currentSession()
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
                shinyEncountered = current.shinyEncountered + if (battle.wildPokemon.isShiny) 1 else 0
            )
        } else {
            current.copy(lastEventText = battle.message)
        }
        saveSession(next)
        return currentSession()
    }

    fun stepRadarBattle(state: PokeRadarBattleState, action: RadarBattleAction): PokeRadarBattleState =
        PkWalkerEngine.stepRadarBattle(state, action)

    suspend fun startDowsing(): DowsingStartResult {
        val current = currentSession()
        val result = PkWalkerEngine.startDowsing(current)
        if (result is DowsingStartResult.Ready) {
            saveSession(result.updatedSession)
        }
        return result
    }

    suspend fun finishDowsing(state: DowsingState): StrollSession {
        val current = currentSession()
        val next = if (state.won) {
            PkWalkerEngine.commitFoundItem(current, state.candidateItem).copy(
                totalItemsFound = current.totalItemsFound + 1
            )
        } else {
            current.copy(lastEventText = state.feedback)
        }
        saveSession(next)
        return currentSession()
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

    private fun buildMetrics(session: StrollSession): AchievementMetrics = AchievementMetrics(
        lifetimeSteps = session.lifetimeSteps,
        lifetimeWatts = session.lifetimeWatts,
        totalCompanionSeconds = session.totalCompanionSeconds,
        visitorsCaughtCount = session.totalVisitorsCaught,
        rareVisitorsCaughtCount = session.rareVisitorsCaught,
        legendaryCount = session.legendaryEncountered +
            if (session.activePokemon?.speciesId in AchievementCatalog.LEGENDARY_DEX_IDS) 1 else 0,
        shinyCount = session.shinyEncountered + if (session.activePokemon?.isShiny == true) 1 else 0,
        itemsFoundCount = session.totalItemsFound,
        giftsReceivedCount = session.totalGiftsReceived,
        unlockedRouteIds = AchievementEngine.unlockedRouteIdsForWatts(
            lifetimeWatts = session.lifetimeWatts,
            unlockAllCourses = false
        )
    )

    private fun defaultInitialSession(): StrollSession = StrollSession(
        activePokemon = NationalDexCatalog.defaultStarterBox().first(),
        courseId = "refreshing_field",
        watts = 25,
        temperatureUnit = TemperatureFormatter.defaultUnitForCountry(Locale.getDefault().country),
        lastCompanionTickEpochMs = System.currentTimeMillis(),
        lastEventText = "Ready for a stroll!"
    )
}
