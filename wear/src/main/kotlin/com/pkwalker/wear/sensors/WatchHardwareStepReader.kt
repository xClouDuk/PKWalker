package com.pkwalker.wear.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object WatchHardwareStepReader {

    private val syncMutex = Mutex()

    fun hasActivityPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasHardwareStepCounter(context: Context): Boolean {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        return sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    suspend fun readLatestStepCounter(context: Context): Long? {
        if (!hasActivityPermission(context)) return null
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null

        return withTimeoutOrNull(800L) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent?) {
                        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
                        sm.unregisterListener(this)
                        val value = event.values.firstOrNull()?.toLong()
                        if (cont.isActive) cont.resume(value)
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                if (!registered) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }
                cont.invokeOnCancellation { sm.unregisterListener(listener) }
            }
        }
    }

    suspend fun syncStepsNow(
        context: Context,
        repository: WearSessionRepository,
        syncClient: WearDataLayerClient
    ): Pair<StrollSession, Int> = syncMutex.withLock {
        val reading = readLatestStepCounter(context) ?: return@withLock repository.currentSession() to 0
        val (updated, delta) = repository.applyHardwareStepCounterReading(reading)
        if (delta > 0) {
            syncClient.pushSessionToPhone(updated)
            syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
        }
        updated to delta
    }
}
