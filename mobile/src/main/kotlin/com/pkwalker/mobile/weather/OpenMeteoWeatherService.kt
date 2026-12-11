package com.pkwalker.mobile.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import com.pkwalker.shared.model.WeatherCondition
import com.pkwalker.shared.model.WeatherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

data class WeatherFetchResult(
    val weather: WeatherState,
    val countryCode: String?
)

@Serializable
private data class OpenMeteoResponse(
    val current: CurrentWeather? = null
) {
    @Serializable
    data class CurrentWeather(
        val temperature_2m: Double = 20.0,
        val weather_code: Int = 0,
        val is_day: Int = 1
    )
}

/**
 * Fetches live local weather from Open-Meteo (free, no API key required).
 * Never invoked unless the user explicitly enables Weather Sync (off by default).
 */
class OpenMeteoWeatherService(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentWeather(): Result<WeatherFetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val location = getBestCoarseLocation()
                ?: error("No coarse location available yet. Enable Location or try outside.")

            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}&current=temperature_2m,weather_code,is_day"
            val request = Request.Builder().url(url).get().build()
            val body = client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) error("Weather HTTP ${resp.code}")
                resp.body?.string() ?: error("Empty weather response")
            }

            val parsed = json.decodeFromString<OpenMeteoResponse>(body)
            val current = parsed.current ?: error("Missing current weather block")
            val condition = mapWmoCode(current.weather_code, current.is_day == 1)

            val countryCode = resolveCountryCode(location)
            val weather = WeatherState(
                enabled = true,
                condition = condition,
                temperatureC = current.temperature_2m,
                locationLabel = "%.2f, %.2f".format(location.latitude, location.longitude),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            WeatherFetchResult(weather = weather, countryCode = countryCode)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveCountryCode(location: Location): String? {
        val geocoded = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            Geocoder(context, Locale.getDefault())
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
                ?.countryCode
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
        return geocoded ?: Locale.getDefault().country.takeIf { it.isNotBlank() }
    }

    @SuppressLint("MissingPermission")
    private fun getBestCoarseLocation(): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
        return providers.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }
    }

    private fun mapWmoCode(code: Int, isDay: Boolean): WeatherCondition = when (code) {
        0, 1 -> if (isDay) WeatherCondition.CLEAR else WeatherCondition.NIGHT_CLEAR
        2, 3 -> WeatherCondition.CLOUDY
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> WeatherCondition.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        95, 96, 99 -> WeatherCondition.STORM
        else -> WeatherCondition.CLOUDY
    }
}
