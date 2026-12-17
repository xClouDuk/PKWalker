package com.pkwalker.mobile.events

import android.content.Context
import com.pkwalker.mobile.BuildConfig
import com.pkwalker.shared.events.EventCatalogManifest
import com.pkwalker.shared.events.EventEngine
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.update.AppVersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches live seasonal & permanent Event Pass definitions from GitHub (`raw.githubusercontent.com`)
 * with offline bundled fallback so events work completely free without requiring app updates.
 */
object GitHubEventClient {

    const val CATALOG_URL =
        "https://raw.githubusercontent.com/xClouDuk/PKWalker/main/events/catalog.json"

    private const val BUNDLED_ASSET_PATH = "events/catalog.json"

    fun loadBundledCatalog(context: Context): EventCatalogManifest {
        return runCatching {
            val raw = context.assets.open(BUNDLED_ASSET_PATH).bufferedReader().use { it.readText() }
            filterCompatible(PkWalkerJson.decode<EventCatalogManifest>(raw))
        }.getOrElse {
            EventEngine.bundledManifest()
        }
    }

    suspend fun fetchLatestCatalog(context: Context): Result<EventCatalogManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(CATALOG_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "PKWalker/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("GitHub Events fetch failed (HTTP $code)")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val decoded = PkWalkerJson.decode<EventCatalogManifest>(body)
                val filtered = filterCompatible(decoded)
                if (filtered.events.isEmpty()) {
                    loadBundledCatalog(context)
                } else {
                    filtered
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun filterCompatible(manifest: EventCatalogManifest): EventCatalogManifest {
        val currentVer = BuildConfig.VERSION_NAME
        val compatible = manifest.events.filter { ev ->
            AppVersionComparator.compareVersions(currentVer, ev.minAppVersion) >= 0
        }
        return manifest.copy(events = compatible)
    }
}
