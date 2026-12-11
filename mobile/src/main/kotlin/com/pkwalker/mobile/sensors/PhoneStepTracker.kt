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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Tracks steps directly on the phone using Android's low-power hardware [Sensor.TYPE_STEP_COUNTER]
 * when standalone Phone Walker Mode is enabled, serializing FIFO wake bursts to prevent
 * out-of-order false reboot deltas and throttling watch Data Layer pushes.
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

    companion object {
        private const val WATCH_SYNC_INTERVAL_MS = 10_000L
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

    fun stop() {
        if (!registered) return
        sensorManager.unregisterListener(this)
        registered = false
        highestSeenReading.set(-1L)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull()?.toLong() ?: return
        if (totalSinceBoot < 0L) return

        // Drop duplicate or out-of-order FIFO wake burst events synchronously before launching coroutines.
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
                    val nowElapsed = SystemClock.elapsedRealtime()
                    if (wattsChanged || nowElapsed - lastWatchSyncElapsedMs >= WATCH_SYNC_INTERVAL_MS) {
                        lastWatchSyncElapsedMs = nowElapsed
                        syncClient.pushPhoneSessionToWatch(updated)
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
