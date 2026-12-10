package com.pkwalker.wear.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.pkwalker.wear.data.WearSessionRepository
import kotlin.math.roundToInt

class WeatherComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData {
        val weather = WearSessionRepository(applicationContext).currentSession().weather
        val text = if (!weather.enabled) {
            "WX OFF"
        } else {
            val temp = weather.temperatureC?.let { " ${it.roundToInt()}\u00B0C" } ?: ""
            "${weather.condition.badgeText}$temp"
        }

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
