package com.pkwalker.wear.complication

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

object ComplicationRefreshHelper {
    fun requestAllUpdates(context: Context) {
        val services = listOf(
            PokemonSpriteComplicationService::class.java,
            StepsComplicationService::class.java,
            WattsComplicationService::class.java,
            WeatherComplicationService::class.java,
            RadarButtonComplicationService::class.java,
            DowsingButtonComplicationService::class.java,
            BagButtonComplicationService::class.java
        )
        services.forEach { cls ->
            ComplicationDataSourceUpdateRequester
                .create(context, ComponentName(context, cls))
                .requestUpdateAll()
        }
    }
}
