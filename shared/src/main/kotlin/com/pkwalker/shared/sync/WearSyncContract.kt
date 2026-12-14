package com.pkwalker.shared.sync

import com.pkwalker.shared.achievements.AchievementMetrics
import com.pkwalker.shared.achievements.AchievementProgressRecord
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WalkerItem
import com.pkwalker.shared.model.WalkerPokemon
import com.pkwalker.shared.model.WeatherState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WearSyncContract {
    const val PATH_SESSION_STATE = "/pkwalker/session"
    const val PATH_PHONE_SESSION_SYNC = "/pkwalker/phone_session"
    const val PATH_SEND_POKEMON = "/pkwalker/command/send_pokemon"
    const val PATH_RETURN_STROLL = "/pkwalker/command/return_stroll"
    const val PATH_THEME_UPDATE = "/pkwalker/theme"
    const val PATH_WEATHER_UPDATE = "/pkwalker/weather"
    const val PATH_COURSE_UPDATE = "/pkwalker/course"
    const val PATH_UNLOCK_ALL_COURSES = "/pkwalker/unlock_all_courses"
    const val PATH_ACHIEVEMENTS_SYNC = "/pkwalker/achievements"
    const val PATH_SPRITE_ASSET = "/pkwalker/sprite_asset"
    const val PATH_SPRITE_PACK_PREFIX = "/pkwalker/sprite_pack/"
    const val PATH_SPRITE_CLEAR = "/pkwalker/sprite_clear"
    const val PATH_REQUEST_SYNC = "/pkwalker/request_sync"
    const val PATH_VERSION_INFO = "/pkwalker/version_info"
    const val PATH_UPDATE_CHANNEL_WATCH_APP = "/pkwalker/update/watch_app"
    const val PATH_UPDATE_CHANNEL_WATCH_FACE = "/pkwalker/update/watch_face"
    const val PATH_UPDATE_STATUS = "/pkwalker/update/status"

    const val KEY_PAYLOAD_JSON = "payload_json"
    const val KEY_THEME_NAME = "theme_name"
    const val KEY_COURSE_ID = "course_id"
    const val KEY_SPRITE_DEX_ID = "sprite_dex_id"
    const val KEY_SPRITE_IS_SHINY = "sprite_is_shiny"
    const val KEY_SPRITE_PNG_ASSET = "sprite_png_asset"
    const val KEY_SPRITE_ZIP_ASSET = "sprite_zip_asset"
    const val KEY_SPRITE_CHUNK_INDEX = "sprite_chunk_index"
    const val KEY_SPRITE_CHUNK_TOTAL = "sprite_chunk_total"
    const val KEY_TIMESTAMP = "timestamp"
}

@Serializable
data class SendPokemonCommand(
    val pokemon: WalkerPokemon,
    val courseId: String,
    val theme: DisplayTheme,
    val weather: WeatherState,
    val unlockAllCourses: Boolean = false
)

@Serializable
data class AchievementSyncPayload(
    val records: Map<String, AchievementProgressRecord>,
    val metrics: AchievementMetrics
)

@Serializable
data class ReturnStrollPayload(
    val updatedPartner: WalkerPokemon?,
    val caughtVisitors: List<WalkerPokemon>,
    val foundItems: List<WalkerItem>,
    val stepsWalked: Int,
    val xpApplied: Long,
    val wattsRemaining: Int
)

@Serializable
data class WatchVersionInfo(
    val watchAppVersionName: String,
    val watchAppVersionCode: Int,
    val watchFaceVersionName: String? = null,
    val watchFaceVersionCode: Int = 0,
    val reportedAtEpochMs: Long = 0L
)

@Serializable
data class WatchUpdateStatusPayload(
    val target: String,
    val state: String,
    val message: String,
    val timestampEpochMs: Long = 0L
)

object PkWalkerJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    inline fun <reified T> encode(value: T): String = instance.encodeToString(value)

    inline fun <reified T> decode(raw: String): T = instance.decodeFromString(raw)

    fun encodeSession(session: StrollSession): String = encode(session)

    fun decodeSession(raw: String): StrollSession = decode(raw)
}
