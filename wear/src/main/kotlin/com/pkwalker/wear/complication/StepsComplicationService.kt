package com.pkwalker.wear.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.pkwalker.shared.model.StepTrackingSource
import com.pkwalker.shared.model.SyncPerformanceMode
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.sensors.WatchHardwareStepReader
import com.pkwalker.wear.sync.WearDataLayerClient
import com.pkwalker.wear.ui.MainActivity

class StepsComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val repo = WearSessionRepository(applicationContext)
        val syncClient = WearDataLayerClient(applicationContext)
        val current = repo.currentSession()
        val session = if (current.stepTrackingSource == StepTrackingSource.BUILT_IN_SENSOR) {
            val cooldownMs = if (current.syncPerformanceMode == SyncPerformanceMode.BATTERY_SAVER) {
                180_000L
            } else {
                5_000L
            }
            val stepRes = runCatching {
                WatchHardwareStepReader.syncStepsNow(
                    context = applicationContext,
                    repository = repo,
                    syncClient = syncClient,
                    refreshComplications = false,
                    minReadIntervalMs = cooldownMs
                )
            }.getOrNull()

            if (stepRes?.wattsChanged == true) {
                ComplicationRefreshHelper.requestWatts(applicationContext)
            }
            stepRes?.session ?: repo.currentSession()
        } else {
            current
        }
        val count = if (session.showDailyStepsOnWatchFace) {
            session.totalStepsToday
        } else {
            session.stepsThisStroll
        }
        val text = "$count STP"
        val tapIntent = PendingIntent.getActivity(
            applicationContext,
            107,
            Intent(applicationContext, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_START_ROUTE, "HOME")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder("Steps: $text").build()
        ).setTapAction(tapIntent).build()
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("120 STP").build(),
            contentDescription = PlainComplicationText.Builder("PKWalker Steps").build()
        ).build()
}
