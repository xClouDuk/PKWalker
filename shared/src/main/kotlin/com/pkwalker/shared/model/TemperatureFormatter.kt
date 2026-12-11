package com.pkwalker.shared.model

import kotlin.math.roundToInt

/**
 * Shared Celsius / Fahrenheit formatting and region auto-detection helpers.
 */
object TemperatureFormatter {

    private val FAHRENHEIT_COUNTRIES = setOf("US", "BS", "BZ", "KY", "PW", "LR", "FM", "MH")

    fun defaultUnitForCountry(countryCode: String?): TemperatureUnit {
        val code = countryCode?.trim()?.uppercase().orEmpty()
        return if (code in FAHRENHEIT_COUNTRIES) {
            TemperatureUnit.FAHRENHEIT
        } else {
            TemperatureUnit.CELSIUS
        }
    }

    fun convertFromCelsius(tempC: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> tempC
        TemperatureUnit.FAHRENHEIT -> tempC * 9.0 / 5.0 + 32.0
    }

    fun formatRounded(tempC: Double?, unit: TemperatureUnit): String? {
        if (tempC == null) return null
        return "${convertFromCelsius(tempC, unit).roundToInt()}${unit.symbol}"
    }

    fun formatBadge(weather: WeatherState, unit: TemperatureUnit): String {
        if (!weather.enabled) return "WX OFF"
        val temp = formatRounded(weather.temperatureC, unit)
        return if (temp != null) {
            "${weather.condition.badgeText} $temp"
        } else {
            weather.condition.badgeText
        }
    }
}
