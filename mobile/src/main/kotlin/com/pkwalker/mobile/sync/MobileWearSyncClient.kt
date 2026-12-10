package com.pkwalker.mobile.sync

import android.content.Context
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.shared.sync.WearSyncContract
import kotlinx.coroutines.tasks.await

class MobileWearSyncClient(private val context: Context) {

    private val nodeClient = Wearable.getNodeClient(context)
    private val messageClient = Wearable.getMessageClient(context)
    private val dataClient = Wearable.getDataClient(context)

    suspend fun getConnectedWatchNames(): List<String> =
        runCatching { nodeClient.connectedNodes.await().map { it.displayName } }
            .getOrDefault(emptyList())

    suspend fun sendPokemonToWatch(command: SendPokemonCommand): Result<Int> = runCatching {
        val nodes = nodeClient.connectedNodes.await()
        require(nodes.isNotEmpty()) { "No Pixel Watch / Wear OS node connected." }
        val payload = PkWalkerJson.encode(command).encodeToByteArray()
        nodes.forEach { node ->
            messageClient.sendMessage(node.id, WearSyncContract.PATH_SEND_POKEMON, payload).await()
        }
        nodes.size
    }

    suspend fun syncTheme(theme: DisplayTheme) {
        val req = PutDataMapRequest.create(WearSyncContract.PATH_THEME_UPDATE).apply {
            dataMap.putString(WearSyncContract.KEY_THEME_NAME, theme.name)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        runCatching { dataClient.putDataItem(req).await() }

        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_THEME_UPDATE, theme.name.encodeToByteArray()).await()
            }
        }
    }

    suspend fun syncWeather(weather: WeatherState) {
        val json = PkWalkerJson.encode(weather)
        val req = PutDataMapRequest.create(WearSyncContract.PATH_WEATHER_UPDATE).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, json)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        runCatching { dataClient.putDataItem(req).await() }

        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_WEATHER_UPDATE, json.encodeToByteArray()).await()
            }
        }
    }

    suspend fun syncCourse(courseId: String) {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_COURSE_UPDATE, courseId.encodeToByteArray()).await()
            }
        }
    }

    suspend fun syncUnlockAllCourses(enabled: Boolean) {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(
                    node.id,
                    WearSyncContract.PATH_UNLOCK_ALL_COURSES,
                    enabled.toString().encodeToByteArray()
                ).await()
            }
        }
    }

    suspend fun pushPhoneSessionToWatch(session: StrollSession) {
        val json = PkWalkerJson.encodeSession(session)
        val req = PutDataMapRequest.create(WearSyncContract.PATH_PHONE_SESSION_SYNC).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, json)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        runCatching { dataClient.putDataItem(req).await() }

        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            val bytes = json.encodeToByteArray()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_PHONE_SESSION_SYNC, bytes).await()
            }
        }
    }

    suspend fun pushSpriteAssetToWatch(dexId: Int, pngBytes: ByteArray): Result<Unit> = runCatching {
        val req = PutDataMapRequest.create(WearSyncContract.PATH_SPRITE_ASSET).apply {
            dataMap.putInt(WearSyncContract.KEY_SPRITE_DEX_ID, dexId)
            dataMap.putAsset(WearSyncContract.KEY_SPRITE_PNG_ASSET, Asset.createFromBytes(pngBytes))
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        dataClient.putDataItem(req).await()
    }
}
