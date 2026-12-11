package com.pkwalker.wear.sensors

import androidx.health.services.client.PassiveListenerService
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manifest-declared Health Services listener woken by Wear OS in the background
 * even after the watch app UI is closed, keeping stroll steps, Watts, XP,
 * complications, and phone sync up to date.
 */
class PkWalkerPassiveStepService : PassiveListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewDataPointsReceived(dataPoints: DataPointContainer) {
        val latestDaily = dataPoints.getData(DataType.STEPS_DAILY).lastOrNull()?.value
        scope.launch {
            val repo = WearSessionRepository(applicationContext)
            val syncClient = WearDataLayerClient(applicationContext)
            if (WatchHardwareStepReader.hasHardwareStepCounter(applicationContext)) {
                WatchHardwareStepReader.syncStepsNow(applicationContext, repo, syncClient)
                if (latestDaily != null) {
                    repo.syncDailyStepFloorFromHealthServices(latestDaily)
                }
            } else if (latestDaily != null) {
                val updated = repo.applyDailyStepTotalFromSensor(latestDaily)
                syncClient.pushSessionToPhone(updated, urgent = false)
                syncClient.pushAchievementsToPhone(repo.currentAchievementPayload(), urgent = false)
            }
        }
    }
}
