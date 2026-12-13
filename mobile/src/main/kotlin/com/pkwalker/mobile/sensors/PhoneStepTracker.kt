package com.pkwalker.mobile.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.sync.MobileWearSyncClient
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.SyncPerformanceMode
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
 * Tracks steps directly on the phone using Android's low-power hardware [Sensor.TYPE_STEP_COUNTER]
 * when standalone Phone Walker Mode and [StepTrackingSource.BUILT_IN_SENSOR] are active,
 * honoring [SyncPerformanceMode] for watch Data Layer pushes.
 */
class PhoneStepTracker(
    private val context: Context,
    private val repository: CompanionRepository,
    private val syncClient: MobileWearSyncClient
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounterSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processMutex = Mutex()
    private val highestSeenReading = AtomicLong(-1L)

    @Volatile
    private var registered = false

    @Volatile
    private var lastWatchSyncElapsedMs = 0L

    @Volatile
    private var pendingTrailingSyncJob: Job? = null

    @Volatile
    private var pendingTrailingSession: StrollSession? = null

    companion object {
        private const val RESPONSIVE_SYNC_INTERVAL_MS = 5_000L
        private const val RESPONSIVE_TRAILING_DELAY_MS = 3_000L
        private const val BATTERY_SAVER_SYNC_INTERVAL_MS = 60_000L
        private const val BATTERY_SAVER_TRAILING_DELAY_MS = 15_000L
    }

    val hasHardwareStepCounter: Boolean
        get() = stepCounterSensor != null

    fun hasActivityPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun start() {
        val sensor = stepCounterSensor ?: return
        if (registered || !hasActivityPermission()) return
        registered = sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun flushPendingSync() {
        val toFlush = pendingTrailingSession ?: return
        pendingTrailingSyncJob?.cancel()
        pendingTrailingSession = null
        scope.launch {
            lastWatchSyncElapsedMs = SystemClock.elapsedRealtime()
            val flushUrgent = toFlush.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER
            syncClient.pushPhoneSessionToWatch(toFlush, urgent = flushUrgent)
        }
    }

    fun stop() {
        flushPendingSync()
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
        highestSeenReading.set(-1L)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull()?.toLong() ?: return
        if (totalSinceBoot < 0L) return

        while (true) {
            val prev = highestSeenReading.get()
            if (prev >= 0L && totalSinceBoot <= prev) return
            if (highestSeenReading.compareAndSet(prev, totalSinceBoot)) break
        }

        val bootCount = currentBootCount()
        scope.launch {
            processMutex.withLock {
                val (updated, wattsChanged) = repository.applyPhoneStepCounterReading(
                    sensorTotal = totalSinceBoot,
                    bootCount = bootCount
                )
                if (updated != null) {
                    val isBatterySaver = updated.syncPerformanceMode == SyncPerformanceMode.BATTERY_SAVER
                    val syncInterval = if (isBatterySaver) BATTERY_SAVER_SYNC_INTERVAL_MS else RESPONSIVE_SYNC_INTERVAL_MS
                    val trailingDelay = if (isBatterySaver) BATTERY_SAVER_TRAILING_DELAY_MS else RESPONSIVE_TRAILING_DELAY_MS
                    val urgentSync = !isBatterySaver
                    val nowElapsed = SystemClock.elapsedRealtime()
                    if ((!isBatterySaver && wattsChanged) || nowElapsed - lastWatchSyncElapsedMs >= syncInterval) {
                        pendingTrailingSyncJob?.cancel()
                        pendingTrailingSession = null
                        lastWatchSyncElapsedMs = nowElapsed
                        syncClient.pushPhoneSessionToWatch(updated, urgent = urgentSync)
                    } else {
                        pendingTrailingSession = updated
                        pendingTrailingSyncJob?.cancel()
                        pendingTrailingSyncJob = scope.launch {
                            delay(trailingDelay)
                            val toFlush = pendingTrailingSession ?: return@launch
                            pendingTrailingSession = null
                            lastWatchSyncElapsedMs = SystemClock.elapsedRealtime()
                            val flushUrgent = toFlush.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER
                            syncClient.pushPhoneSessionToWatch(toFlush, urgent = flushUrgent)
                        }
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)
}
