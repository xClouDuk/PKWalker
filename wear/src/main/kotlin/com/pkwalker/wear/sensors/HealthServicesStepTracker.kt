package com.pkwalker.wear.sensors

import android.content.Context
import androidx.health.services.client.HealthServices
import androidx.health.services.client.PassiveListenerCallback
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.PassiveListenerConfig
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Registers battery-friendly passive daily step monitoring via Wear OS Health Services
 * (recommended on Pixel Watch 3 / Wear OS 5).
 */
class HealthServicesStepTracker(
    private val context: Context,
    private val repository: WearSessionRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val passiveClient = HealthServices.getClient(context).passiveMonitoringClient
    private val syncClient by lazy { WearDataLayerClient(context) }

    private val callback = object : PassiveListenerCallback {
        override fun onNewDataPointsReceived(dataPoints: DataPointContainer) {
            val stepPoints = dataPoints.getData(DataType.STEPS_DAILY)
            val latestSteps = stepPoints.lastOrNull()?.value ?: return
            scope.launch {
                val updated = repository.applyDailyStepTotalFromSensor(latestSteps)
                syncClient.pushSessionToPhone(updated)
                syncClient.pushAchievementsToPhone(repository.currentAchievementPayload())
            }
        }
    }

    fun register() {
        val config = PassiveListenerConfig.builder()
            .setDataTypes(setOf(DataType.STEPS_DAILY))
            .build()
        passiveClient.setPassiveListenerCallback(config, callback)
    }

    fun unregister() {
        passiveClient.clearPassiveListenerCallbackAsync()
    }
}
