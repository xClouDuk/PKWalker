package com.pkwalker.mobile.sync

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.pkwalker.mobile.data.CompanionRepository
import com.pkwalker.shared.sync.AchievementSyncPayload
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.ReturnStrollPayload
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.shared.sync.WatchVersionInfo
import com.pkwalker.shared.sync.WearSyncContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MobileSyncListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val repo = CompanionRepository(applicationContext)
        when (messageEvent.path) {
            WearSyncContract.PATH_RETURN_STROLL -> {
                val payload = runCatching {
                    PkWalkerJson.decode<ReturnStrollPayload>(messageEvent.data.decodeToString())
                }.getOrNull() ?: return
                scope.launch { repo.applyReturnedStroll(payload) }
            }
            WearSyncContract.PATH_ACHIEVEMENTS_SYNC -> {
                val payload = runCatching {
                    PkWalkerJson.decode<AchievementSyncPayload>(messageEvent.data.decodeToString())
                }.getOrNull() ?: return
                scope.launch { repo.mergeWatchAchievements(payload) }
            }
            WearSyncContract.PATH_VERSION_INFO -> {
                val info = runCatching {
                    PkWalkerJson.decode<WatchVersionInfo>(messageEvent.data.decodeToString())
                }.getOrNull() ?: return
                scope.launch { repo.recordWatchVersionInfo(info) }
            }
            WearSyncContract.PATH_UPDATE_STATUS -> {
                val status = runCatching {
                    PkWalkerJson.decode<WatchUpdateStatusPayload>(messageEvent.data.decodeToString())
                }.getOrNull() ?: return
                scope.launch { repo.recordWatchUpdateStatus(status) }
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val repo = CompanionRepository(applicationContext)
        dataEvents.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED) return@forEach
            val path = event.dataItem.uri.path ?: return@forEach
            val json = DataMapItem.fromDataItem(event.dataItem).dataMap
                .getString(WearSyncContract.KEY_PAYLOAD_JSON) ?: return@forEach

            when (path) {
                WearSyncContract.PATH_SESSION_STATE -> {
                    val session = runCatching { PkWalkerJson.decodeSession(json) }.getOrNull() ?: return@forEach
                    scope.launch { repo.updateWatchMirrorSession(session) }
                }
                WearSyncContract.PATH_ACHIEVEMENTS_SYNC -> {
                    val payload = runCatching { PkWalkerJson.decode<AchievementSyncPayload>(json) }.getOrNull() ?: return@forEach
                    scope.launch { repo.mergeWatchAchievements(payload) }
                }
                WearSyncContract.PATH_VERSION_INFO -> {
                    val info = runCatching { PkWalkerJson.decode<WatchVersionInfo>(json) }.getOrNull() ?: return@forEach
                    scope.launch { repo.recordWatchVersionInfo(info) }
                }
            }
        }
    }
}
