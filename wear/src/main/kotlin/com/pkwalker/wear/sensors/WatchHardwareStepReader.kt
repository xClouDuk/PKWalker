package com.pkwalker.wear.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.pkwalker.wear.data.StepApplyResult
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

object WatchHardwareStepReader {

    private const val ACHIEVEMENT_SYNC_INTERVAL_MS = 5L * 60_000L
    private val syncMutex = Mutex()

    @Volatile
    private var lastHardwareReadElapsedMs: Long = 0L

    @Volatile
    private var lastAchievementSyncElapsedMs: Long = 0L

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
        syncClient: WearDataLayerClient,
        refreshComplications: Boolean = true,
        minReadIntervalMs: Long = 0L
    ): StepApplyResult = syncMutex.withLock {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (minReadIntervalMs > 0L && nowElapsed - lastHardwareReadElapsedMs < minReadIntervalMs) {
            return@withLock StepApplyResult(
                session = repository.currentSession(),
                deltaSteps = 0,
                wattsChanged = false,
                newlyUnlockedAchievement = false
            )
        }

        lastHardwareReadElapsedMs = nowElapsed
        val reading = readLatestStepCounter(context) ?: return@withLock StepApplyResult(
            session = repository.currentSession(),
            deltaSteps = 0,
            wattsChanged = false,
            newlyUnlockedAchievement = false
        )
        val result = repository.applyHardwareStepCounterReading(
            sensorTotal = reading,
            refreshComplications = refreshComplications
        )
        if (result.deltaSteps > 0) {
            syncClient.pushSessionToPhone(result.session, urgent = false)
            val achElapsed = SystemClock.elapsedRealtime() - lastAchievementSyncElapsedMs
            if (result.newlyUnlockedAchievement || achElapsed >= ACHIEVEMENT_SYNC_INTERVAL_MS) {
                lastAchievementSyncElapsedMs = SystemClock.elapsedRealtime()
                syncClient.pushAchievementsToPhone(
                    payload = repository.currentAchievementPayload(),
                    urgent = result.newlyUnlockedAchievement
                )
            }
        }
        result
    }
}
