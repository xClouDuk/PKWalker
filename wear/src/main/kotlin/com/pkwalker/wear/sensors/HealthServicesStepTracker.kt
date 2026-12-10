package com.pkwalker.wear.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

    @Volatile
    private var foregroundListening = false

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
            val total = event.values.firstOrNull()?.toLong() ?: return
            scope.launch {
                val (updated, delta) = repository.applyHardwareStepCounterReading(total)
                if (delta > 0) {
                    syncClient.pushSessionToPhone(updated)
                    syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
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
        foregroundListening = sensorManager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stopForegroundLiveTracking() {
        if (!foregroundListening) return
        sensorManager.unregisterListener(sensorListener)
        foregroundListening = false
    }

    fun unregister() {
        stopForegroundLiveTracking()
        passiveClient.clearPassiveListenerServiceAsync()
    }
}
