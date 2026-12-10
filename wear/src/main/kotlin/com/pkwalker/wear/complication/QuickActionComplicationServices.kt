package com.pkwalker.wear.complication

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.pkwalker.wear.ui.MainActivity

internal fun launchRouteIntent(
    context: Context,
    requestCode: Int,
    routeName: String
): PendingIntent = PendingIntent.getActivity(
    context,
    requestCode,
    Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_START_ROUTE, routeName)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    },
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
)

class RadarButtonComplicationService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("◀").build(),
            contentDescription = PlainComplicationText.Builder("Open PK Radar").build()
        )
            .setTitle(PlainComplicationText.Builder("RDR").build())
            .setTapAction(launchRouteIntent(applicationContext, 201, "RADAR"))
            .build()

    override fun getPreviewData(type: ComplicationType): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("◀").build(),
            contentDescription = PlainComplicationText.Builder("PK Radar").build()
        )
            .setTitle(PlainComplicationText.Builder("RDR").build())
            .build()
}

class DowsingButtonComplicationService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("▶").build(),
            contentDescription = PlainComplicationText.Builder("Open Dowsing").build()
        )
            .setTitle(PlainComplicationText.Builder("DWS").build())
            .setTapAction(launchRouteIntent(applicationContext, 202, "DOWSING"))
            .build()

    override fun getPreviewData(type: ComplicationType): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("▶").build(),
            contentDescription = PlainComplicationText.Builder("Dowsing").build()
        )
            .setTitle(PlainComplicationText.Builder("DWS").build())
            .build()
}

class BagButtonComplicationService : SuspendingComplicationDataSourceService() {
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("●").build(),
            contentDescription = PlainComplicationText.Builder("Open Bag and Config").build()
        )
            .setTitle(PlainComplicationText.Builder("BAG").build())
            .setTapAction(launchRouteIntent(applicationContext, 203, "BAG"))
            .build()

    override fun getPreviewData(type: ComplicationType): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("●").build(),
            contentDescription = PlainComplicationText.Builder("Bag").build()
        )
            .setTitle(PlainComplicationText.Builder("BAG").build())
            .build()
}
