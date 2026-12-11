package com.pkwalker.wear.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Registers both:
 * 1. Persistent background step monitoring via Health Services [PkWalkerPassiveStepService].
 * 2. Live foreground step updates via hardware [Sensor.TYPE_STEP_COUNTER] while the watch UI is visible.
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
        private const val FOREGROUND_SYNC_INTERVAL_MS = 15_000L
        private const val ACHIEVEMENT_SYNC_INTERVAL_MS = 5L * 60_000L
    }

    @Volatile
    private var foregroundListening = false

    @Volatile
    private var lastForegroundSyncElapsedMs = 0L

    @Volatile
    private var lastAchievementSyncElapsedMs = 0L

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
                    val res = repository.applyHardwareStepCounterReading(total)
                    if (res.deltaSteps > 0) {
                        val nowElapsed = SystemClock.elapsedRealtime()
                        val shouldSyncSession =
                            res.wattsChanged ||
                                res.newlyUnlockedAchievement ||
                                (nowElapsed - lastForegroundSyncElapsedMs >= FOREGROUND_SYNC_INTERVAL_MS)
                        if (shouldSyncSession) {
                            lastForegroundSyncElapsedMs = nowElapsed
                            syncClient.pushSessionToPhone(res.session, urgent = false)
                        }
                        val shouldSyncAch =
                            res.newlyUnlockedAchievement ||
                                (nowElapsed - lastAchievementSyncElapsedMs >= ACHIEVEMENT_SYNC_INTERVAL_MS)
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
        val config = PassiveListenerConfig.builder()
            .setDataTypes(setOf(DataType.STEPS_DAILY))
            .build()
        passiveClient.setPassiveListenerServiceAsync(PkWalkerPassiveStepService::class.java, config)
    }

    fun startForegroundLiveTracking() {
        val sensor = stepSensor ?: return
        if (foregroundListening || !WatchHardwareStepReader.hasActivityPermission(context)) return
        foregroundListening = sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stopForegroundLiveTracking() {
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
