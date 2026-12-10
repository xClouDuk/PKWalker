package com.pkwalker.mobile.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.mobile.sync.MobileWearSyncClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Tracks steps directly on the phone using Android's low-power hardware [Sensor.TYPE_STEP_COUNTER]
 * when standalone Phone Walker Mode is enabled, pushing updated stroll sessions to any paired watch.
 */
class PhoneStepTracker(
    private val context: Context,
    private val repository: CompanionRepository,
    private val syncClient: MobileWearSyncClient
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounterSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var registered = false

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
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull()?.toLong() ?: return
        scope.launch {
            val updated = repository.applyPhoneStepCounterReading(totalSinceBoot)
            if (updated != null) {
                syncClient.pushPhoneSessionToWatch(updated)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
