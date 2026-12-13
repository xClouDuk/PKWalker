package com.pkwalker.wear.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.concurrent.futures.await
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Registers both:
 * 1. Persistent background step monitoring via Health Services [PkWalkerPassiveStepService].
 * 2. Live foreground step updates via hardware [Sensor.TYPE_STEP_COUNTER] (when
 *    [StepTrackingSource.BUILT_IN_SENSOR] is active) honoring [SyncPerformanceMode].
 */
class HealthServicesStepTracker(
    private val context: Context,
    private val repository: WearSessionRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val passiveClient = HealthServices.getClient(context).passiveMonitoringClient
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val syncClient by lazy { WearDataLayerClient(context) }
    private val processMutex = Mutex()
    private val highestSeenReading = AtomicLong(-1L)

    companion object {
        private const val RESPONSIVE_SYNC_INTERVAL_MS = 5_000L
        private const val RESPONSIVE_TRAILING_DELAY_MS = 3_000L
        private const val BATTERY_SAVER_SYNC_INTERVAL_MS = 60_000L
        private const val BATTERY_SAVER_TRAILING_DELAY_MS = 15_000L
        private const val ACHIEVEMENT_SYNC_RESPONSIVE_MS = 5L * 60_000L
        private const val ACHIEVEMENT_SYNC_BATTERY_SAVER_MS = 15L * 60_000L
    }

    @Volatile
    private var foregroundListening = false

    @Volatile
    private var lastForegroundSyncElapsedMs = 0L

    @Volatile
    private var lastAchievementSyncElapsedMs = 0L

    @Volatile
    private var pendingTrailingSyncJob: Job? = null

    @Volatile
    private var pendingTrailingSession: StrollSession? = null

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
            val total = event.values.firstOrNull()?.toLong() ?: return
            if (total < 0L) return

            while (true) {
                val prev = highestSeenReading.get()
                if (prev >= 0L && total <= prev) return
                if (highestSeenReading.compareAndSet(prev, total)) break
            }

            scope.launch {
                processMutex.withLock {
                    if (repository.currentSession().stepTrackingSource == StepTrackingSource.HEALTH_APP) {
                        return@withLock
                    }
                    val res = repository.applyHardwareStepCounterReading(total)
                    if (res.deltaSteps > 0) {
                        val isBatterySaver = res.session.syncPerformanceMode == SyncPerformanceMode.BATTERY_SAVER
                        val syncInterval = if (isBatterySaver) BATTERY_SAVER_SYNC_INTERVAL_MS else RESPONSIVE_SYNC_INTERVAL_MS
                        val trailingDelay = if (isBatterySaver) BATTERY_SAVER_TRAILING_DELAY_MS else RESPONSIVE_TRAILING_DELAY_MS
                        val urgentSync = !isBatterySaver
                        val nowElapsed = SystemClock.elapsedRealtime()
                        val shouldSyncNow =
                            res.newlyUnlockedAchievement ||
                                (!isBatterySaver && res.wattsChanged) ||
                                (nowElapsed - lastForegroundSyncElapsedMs >= syncInterval)
                        if (shouldSyncNow) {
                            pendingTrailingSyncJob?.cancel()
                            pendingTrailingSession = null
                            lastForegroundSyncElapsedMs = nowElapsed
                            syncClient.pushSessionToPhone(res.session, urgent = urgentSync)
                        } else {
                            pendingTrailingSession = res.session
                            pendingTrailingSyncJob?.cancel()
                            pendingTrailingSyncJob = scope.launch {
                                delay(trailingDelay)
                                val toFlush = pendingTrailingSession ?: return@launch
                                pendingTrailingSession = null
                                lastForegroundSyncElapsedMs = SystemClock.elapsedRealtime()
                                val flushUrgent = toFlush.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER
                                syncClient.pushSessionToPhone(toFlush, urgent = flushUrgent)
                            }
                        }
                        val achInterval = if (isBatterySaver) ACHIEVEMENT_SYNC_BATTERY_SAVER_MS else ACHIEVEMENT_SYNC_RESPONSIVE_MS
                        val shouldSyncAch =
                            res.newlyUnlockedAchievement ||
                                (nowElapsed - lastAchievementSyncElapsedMs >= achInterval)
                        if (shouldSyncAch) {
                            lastAchievementSyncElapsedMs = nowElapsed
                            syncClient.pushAchievementsToPhone(
                                payload = repository.currentAchievementPayload(),
                                urgent = res.newlyUnlockedAchievement
                            )
                        }
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun register() {
        scope.launch {
            val supportedTypes = runCatching {
                passiveClient.getCapabilitiesAsync().await().supportedDataTypesPassiveMonitoring
            }.getOrDefault(emptySet())

            val desired = buildSet {
                if (DataType.STEPS_DAILY in supportedTypes) add(DataType.STEPS_DAILY)
                if (DataType.STEPS in supportedTypes) add(DataType.STEPS)
            }.ifEmpty { setOf(DataType.STEPS_DAILY) }

            val config = PassiveListenerConfig.builder()
                .setDataTypes(desired)
                .build()
            runCatching {
                passiveClient.setPassiveListenerServiceAsync(PkWalkerPassiveStepService::class.java, config).await()
            }
        }
    }

    fun startForegroundLiveTracking() {
        val sensor = stepSensor ?: return
        if (foregroundListening || !WatchHardwareStepReader.hasActivityPermission(context)) return
        foregroundListening = sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun flushPendingSync() {
        val toFlush = pendingTrailingSession ?: return
        pendingTrailingSyncJob?.cancel()
        pendingTrailingSession = null
        scope.launch {
            lastForegroundSyncElapsedMs = SystemClock.elapsedRealtime()
            val flushUrgent = toFlush.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER
            syncClient.pushSessionToPhone(toFlush, urgent = flushUrgent)
        }
    }

    fun stopForegroundLiveTracking() {
        flushPendingSync()
        if (!foregroundListening) return
        sensorManager.unregisterListener(sensorListener)
        foregroundListening = false
        highestSeenReading.set(-1L)
    }

    fun unregister() {
        stopForegroundLiveTracking()
        passiveClient.clearPassiveListenerServiceAsync()
    }
}
