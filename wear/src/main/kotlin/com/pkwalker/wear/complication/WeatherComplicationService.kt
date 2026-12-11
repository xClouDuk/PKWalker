package com.pkwalker.wear.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.pkwalker.shared.model.TemperatureFormatter
import com.pkwalker.wear.data.WearSessionRepository

class WeatherComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val session = WearSessionRepository(applicationContext).currentSession()
        val text = TemperatureFormatter.formatBadge(session.weather, session.temperatureUnit)

        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(text).build(),
            contentDescription = PlainComplicationText.Builder("Weather: $text").build()
        ).build()
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData =
        ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("WX OFF").build(),
            contentDescription = PlainComplicationText.Builder("Weather").build()
        ).build()
}
