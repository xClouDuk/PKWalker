package com.pkwalker.wear.complication

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.pkwalker.shared.model.StrollSession

object ComplicationRefreshHelper {

    fun requestAllUpdates(context: Context) {
        requestServices(
            context,
            PokemonSpriteComplicationService::class.java,
            StepsComplicationService::class.java,
            WattsComplicationService::class.java,
            WeatherComplicationService::class.java,
            RadarButtonComplicationService::class.java,
            DowsingButtonComplicationService::class.java,
            BagButtonComplicationService::class.java
        )
    }

    fun requestDynamicForDiff(
        context: Context,
        previous: StrollSession?,
        next: StrollSession
    ) {
        if (previous == null) {
            requestServices(
                context,
                PokemonSpriteComplicationService::class.java,
                StepsComplicationService::class.java,
                WattsComplicationService::class.java,
                WeatherComplicationService::class.java
            )
            return
        }

        val targets = mutableListOf<Class<*>>()
        val spriteChanged =
            previous.activePokemon?.speciesId != next.activePokemon?.speciesId ||
                previous.activePokemon?.isShiny != next.activePokemon?.isShiny ||
                previous.theme != next.theme
        if (spriteChanged) {
            targets.add(PokemonSpriteComplicationService::class.java)
        }

        val stepsChanged =
            previous.stepsThisStroll != next.stepsThisStroll ||
                previous.totalStepsToday != next.totalStepsToday ||
                previous.showDailyStepsOnWatchFace != next.showDailyStepsOnWatchFace
        if (stepsChanged) {
            targets.add(StepsComplicationService::class.java)
        }

        if (previous.watts != next.watts) {
            targets.add(WattsComplicationService::class.java)
        }

        val weatherChanged =
            previous.weather.enabled != next.weather.enabled ||
                previous.weather.condition != next.weather.condition ||
                previous.weather.temperatureC != next.weather.temperatureC ||
                previous.temperatureUnit != next.temperatureUnit
        if (weatherChanged) {
            targets.add(WeatherComplicationService::class.java)
        }

        if (targets.isNotEmpty()) {
            requestServices(context, *targets.toTypedArray())
        }
    }

    fun requestSteps(context: Context) {
        requestServices(context, StepsComplicationService::class.java)
    }

    fun requestWatts(context: Context) {
        requestServices(context, WattsComplicationService::class.java)
    }

    fun requestSprite(context: Context) {
        requestServices(context, PokemonSpriteComplicationService::class.java)
    }

    fun requestWeather(context: Context) {
        requestServices(context, WeatherComplicationService::class.java)
    }

    private fun requestServices(context: Context, vararg services: Class<*>) {
        services.forEach { cls ->
            ComplicationDataSourceUpdateRequester
                .create(context, ComponentName(context, cls))
                .requestUpdateAll()
        }
    }
}
