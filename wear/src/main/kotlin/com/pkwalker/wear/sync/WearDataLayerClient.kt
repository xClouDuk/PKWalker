package com.pkwalker.wear.sync

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.sync.AchievementSyncPayload
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.ReturnStrollPayload
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.shared.sync.WatchVersionInfo
import com.pkwalker.shared.sync.WearSyncContract
import kotlinx.coroutines.tasks.await

class WearDataLayerClient(private val context: Context) {

    private val dataClient = Wearable.getDataClient(context)
    private val messageClient = Wearable.getMessageClient(context)
    private val nodeClient = Wearable.getNodeClient(context)

    suspend fun pushSessionToPhone(session: StrollSession, urgent: Boolean = true) {
        val request = PutDataMapRequest.create(WearSyncContract.PATH_SESSION_STATE).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, PkWalkerJson.encodeSession(session))
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().apply {
            if (urgent) setUrgent()
        }
        runCatching { dataClient.putDataItem(request).await() }
    }

    suspend fun pushAchievementsToPhone(payload: AchievementSyncPayload, urgent: Boolean = true) {
        val encoded = PkWalkerJson.encode(payload)
        val request = PutDataMapRequest.create(WearSyncContract.PATH_ACHIEVEMENTS_SYNC).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, encoded)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().apply {
            if (urgent) setUrgent()
        }
        runCatching { dataClient.putDataItem(request).await() }

        if (urgent) {
            runCatching {
                val nodes = nodeClient.connectedNodes.await()
                val bytes = encoded.encodeToByteArray()
                nodes.forEach { node ->
                    messageClient.sendMessage(node.id, WearSyncContract.PATH_ACHIEVEMENTS_SYNC, bytes).await()
                }
            }
        }
    }

    suspend fun sendReturnStrollToPhone(payload: ReturnStrollPayload): Boolean {
        val nodes = runCatching { nodeClient.connectedNodes.await() }.getOrDefault(emptyList())
        if (nodes.isEmpty()) return false
        val raw = PkWalkerJson.encode(payload).encodeToByteArray()
        nodes.forEach { node ->
            runCatching {
                messageClient.sendMessage(node.id, WearSyncContract.PATH_RETURN_STROLL, raw).await()
            }
        }
        return true
    }

    suspend fun pushVersionInfoToPhone(info: WatchVersionInfo) {
        val encoded = PkWalkerJson.encode(info)
        val req = PutDataMapRequest.create(WearSyncContract.PATH_VERSION_INFO).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, encoded)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        runCatching { dataClient.putDataItem(req).await() }

        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            val bytes = encoded.encodeToByteArray()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_VERSION_INFO, bytes).await()
            }
        }
    }

    suspend fun sendUpdateStatusToPhone(status: WatchUpdateStatusPayload) {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            val bytes = PkWalkerJson.encode(status).encodeToByteArray()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_UPDATE_STATUS, bytes).await()
            }
        }
    }
}
