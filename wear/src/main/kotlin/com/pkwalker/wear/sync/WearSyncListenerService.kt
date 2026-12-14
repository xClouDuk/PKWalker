package com.pkwalker.wear.sync

import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.shared.sync.WearSyncContract
import com.pkwalker.wear.complication.ComplicationRefreshHelper
import com.pkwalker.wear.data.WearSessionRepository
import com.pkwalker.wear.graphics.PixelSpriteRenderer
import com.pkwalker.wear.sensors.WatchHardwareStepReader
import com.pkwalker.wear.update.WatchApkInstaller
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class WearSyncListenerService : WearableListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val repo = WearSessionRepository(applicationContext)
        val raw = messageEvent.data.decodeToString()
        scope.launch {
            when (messageEvent.path) {
                WearSyncContract.PATH_SEND_POKEMON -> {
                    val cmd = PkWalkerJson.decode<SendPokemonCommand>(raw)
                    repo.acceptIncomingPokemon(cmd)
                }
                WearSyncContract.PATH_THEME_UPDATE -> {
                    val theme = runCatching { DisplayTheme.valueOf(raw) }.getOrNull()
                    if (theme != null) repo.setTheme(theme)
                }
                WearSyncContract.PATH_WEATHER_UPDATE -> {
                    val weather = PkWalkerJson.decode<WeatherState>(raw)
                    repo.setWeather(weather)
                }
                WearSyncContract.PATH_COURSE_UPDATE -> {
                    repo.setCourse(raw)
                }
                WearSyncContract.PATH_UNLOCK_ALL_COURSES -> {
                    repo.setUnlockAllCourses(raw.toBoolean())
                }
                WearSyncContract.PATH_PHONE_SESSION_SYNC -> {
                    val session = runCatching { PkWalkerJson.decodeSession(raw) }.getOrNull()
                    if (session != null) repo.acceptPhoneSessionSync(session)
                }
                WearSyncContract.PATH_SPRITE_CLEAR -> {
                    PixelSpriteRenderer.clearAllCustomSprites(applicationContext)
                    ComplicationRefreshHelper.requestSprite(applicationContext)
                }
                WearSyncContract.PATH_REQUEST_SYNC -> {
                    val syncClient = WearDataLayerClient(applicationContext)
                    val res = WatchHardwareStepReader.syncStepsNow(
                        context = applicationContext,
                        repository = repo,
                        syncClient = syncClient,
                        refreshComplications = true,
                        minReadIntervalMs = 0L
                    )
                    syncClient.pushSessionToPhone(res.session, urgent = true)
                    syncClient.pushVersionInfoToPhone(WatchApkInstaller.collectVersionInfo(applicationContext))
                }
                WearSyncContract.PATH_VERSION_INFO -> {
                    val syncClient = WearDataLayerClient(applicationContext)
                    syncClient.pushVersionInfoToPhone(WatchApkInstaller.collectVersionInfo(applicationContext))
                }
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val repo = WearSessionRepository(applicationContext)
        val dataClient = Wearable.getDataClient(applicationContext)
        dataEvents.forEach { event ->
            if (event.type != DataEvent.TYPE_CHANGED) return@forEach
            val path = event.dataItem.uri.path ?: return@forEach
            val map = DataMapItem.fromDataItem(event.dataItem).dataMap

            when (path) {
                WearSyncContract.PATH_WEATHER_UPDATE -> {
                    val json = map.getString(WearSyncContract.KEY_PAYLOAD_JSON) ?: return@forEach
                    scope.launch {
                        repo.setWeather(PkWalkerJson.decode(json))
                    }
                }
                WearSyncContract.PATH_THEME_UPDATE -> {
                    val name = map.getString(WearSyncContract.KEY_THEME_NAME) ?: return@forEach
                    val theme = runCatching { DisplayTheme.valueOf(name) }.getOrNull() ?: return@forEach
                    scope.launch { repo.setTheme(theme) }
                }
                WearSyncContract.PATH_PHONE_SESSION_SYNC -> {
                    val json = map.getString(WearSyncContract.KEY_PAYLOAD_JSON) ?: return@forEach
                    val session = runCatching { PkWalkerJson.decodeSession(json) }.getOrNull() ?: return@forEach
                    scope.launch { repo.acceptPhoneSessionSync(session) }
                }
                WearSyncContract.PATH_SPRITE_ASSET -> {
                    val dexId = map.getInt(WearSyncContract.KEY_SPRITE_DEX_ID, -1)
                    val isShiny = map.getBoolean(WearSyncContract.KEY_SPRITE_IS_SHINY, false)
                    val asset = map.getAsset(WearSyncContract.KEY_SPRITE_PNG_ASSET)
                    if (dexId > 0 && asset != null) {
                        scope.launch {
                            val bytes = runCatching {
                                dataClient.getFdForAsset(asset).await().inputStream.use { it.readBytes() }
                            }.getOrNull()
                            if (bytes != null) {
                                PixelSpriteRenderer.saveCustomSpritePng(applicationContext, dexId, bytes, isShiny)
                                ComplicationRefreshHelper.requestSprite(applicationContext)
                            }
                        }
                    }
                }
                WearSyncContract.PATH_SPRITE_CLEAR -> {
                    scope.launch {
                        PixelSpriteRenderer.clearAllCustomSprites(applicationContext)
                        ComplicationRefreshHelper.requestSprite(applicationContext)
                    }
                }
                else -> if (path.startsWith(WearSyncContract.PATH_SPRITE_PACK_PREFIX)) {
                    val asset = map.getAsset(WearSyncContract.KEY_SPRITE_ZIP_ASSET)
                    if (asset != null) {
                        scope.launch {
                            val count = runCatching {
                                dataClient.getFdForAsset(asset).await().inputStream.use { input ->
                                    PixelSpriteRenderer.importSpriteZipStream(applicationContext, input)
                                }
                            }.getOrDefault(0)
                            if (count > 0) {
                                ComplicationRefreshHelper.requestSprite(applicationContext)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        val path = channel.path
        val targetInfo = when (path) {
            WearSyncContract.PATH_UPDATE_CHANNEL_WATCH_APP -> "watch_app.apk" to "Watch App"
            WearSyncContract.PATH_UPDATE_CHANNEL_WATCH_FACE -> "watch_face.apk" to "Watch Face"
            else -> return
        }
        val (fileName, targetLabel) = targetInfo
        val channelClient = Wearable.getChannelClient(applicationContext)
        val syncClient = WearDataLayerClient(applicationContext)
        scope.launch {
            syncClient.sendUpdateStatusToPhone(
                WatchUpdateStatusPayload(
                    target = targetLabel,
                    state = "RECEIVING",
                    message = "Receiving $targetLabel APK from phone...",
                    timestampEpochMs = System.currentTimeMillis()
                )
            )
            val updatesDir = File(cacheDir, "incoming_updates").apply { mkdirs() }
            val outFile = File(updatesDir, fileName)
            val downloadResult = runCatching {
                channelClient.getInputStream(channel).await().use { input ->
                    outFile.outputStream().use { out ->
                        val copied = input.copyTo(out)
                        if (copied <= 0L) error("Received empty APK file")
                    }
                }
            }
            runCatching { channelClient.close(channel).await() }
            if (downloadResult.isFailure) {
                syncClient.sendUpdateStatusToPhone(
                    WatchUpdateStatusPayload(
                        target = targetLabel,
                        state = "FAILED",
                        message = downloadResult.exceptionOrNull()?.message ?: "Failed receiving APK.",
                        timestampEpochMs = System.currentTimeMillis()
                    )
                )
                return@launch
            }
            val installStatus = WatchApkInstaller.installReceivedApk(applicationContext, outFile, targetLabel)
            syncClient.sendUpdateStatusToPhone(installStatus)
        }
    }
}
