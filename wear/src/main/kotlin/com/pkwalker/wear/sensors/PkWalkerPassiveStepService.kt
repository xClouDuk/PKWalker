package com.pkwalker.wear.sensors

import androidx.health.services.client.PassiveListenerService
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manifest-declared Health Services listener woken by Wear OS in the background
 * even after the watch app UI is closed, keeping stroll steps, Watts, XP,
 * complications, and phone sync up to date in both Built-in Sensor and Health App modes.
 */
class PkWalkerPassiveStepService : PassiveListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewDataPointsReceived(dataPoints: DataPointContainer) {
        val latestDaily = dataPoints.getData(DataType.STEPS_DAILY).lastOrNull()?.value
        val stepIntervalSum = dataPoints.getData(DataType.STEPS).sumOf { it.value }
        if (latestDaily == null && stepIntervalSum <= 0L) return

        scope.launch {
            val repo = WearSessionRepository(applicationContext)
            val syncClient = WearDataLayerClient(applicationContext)
            val session = repo.currentSession()
            val urgent = session.syncPerformanceMode != SyncPerformanceMode.BATTERY_SAVER

            if (session.stepTrackingSource == StepTrackingSource.HEALTH_APP) {
                if (latestDaily != null) {
                    val res = repo.applyHealthDailySteps(latestDaily)
                    if (res.deltaSteps > 0) {
                        syncClient.pushSessionToPhone(res.session, urgent = urgent)
                        if (res.newlyUnlockedAchievement) {
                            syncClient.pushAchievementsToPhone(repo.currentAchievementPayload(), urgent = true)
                        }
                    }
                }
                return@launch
            }

            val hwRes = if (WatchHardwareStepReader.hasHardwareStepCounter(applicationContext)) {
                WatchHardwareStepReader.syncStepsNow(applicationContext, repo, syncClient)
            } else {
                null
            }

            if (hwRes?.sensorReadSucceeded == true) {
                if (latestDaily != null) {
                    repo.syncDailyStepFloorFromHealthServices(latestDaily)
                }
            } else if (latestDaily != null) {
                val updated = repo.applyDailyStepTotalFromSensor(latestDaily)
                syncClient.pushSessionToPhone(updated, urgent = urgent)
                syncClient.pushAchievementsToPhone(repo.currentAchievementPayload(), urgent = false)
            }
        }
    }
}
