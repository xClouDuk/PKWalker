package com.pkwalker.mobile.sync

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.Asset
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pkwalker.shared.catalog.SpriteEntryKey
import com.pkwalker.shared.catalog.SpriteFilenameParser
import com.pkwalker.shared.model.DisplayTheme
import com.pkwalker.shared.model.StrollSession
import com.pkwalker.shared.model.WeatherState
import com.pkwalker.shared.sync.PkWalkerJson
import com.pkwalker.shared.sync.SendPokemonCommand
import com.pkwalker.shared.sync.WearSyncContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MobileWearSyncClient(private val context: Context) {

    private val nodeClient = Wearable.getNodeClient(context)
    private val messageClient = Wearable.getMessageClient(context)
    private val dataClient = Wearable.getDataClient(context)

    suspend fun getConnectedWatchNames(): List<String> =
        runCatching { nodeClient.connectedNodes.await().map { it.displayName } }
            .getOrDefault(emptyList())

    suspend fun requestWatchSync() {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_REQUEST_SYNC, byteArrayOf()).await()
            }
        }
    }

    suspend fun requestWatchVersionInfo() {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_VERSION_INFO, byteArrayOf()).await()
            }
        }
    }

    suspend fun sendApkToWatchViaChannel(channelPath: String, apkFile: File): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            require(nodes.isNotEmpty()) { "No Wear OS watch connected." }
            val channelClient = Wearable.getChannelClient(context)
            nodes.forEach { node ->
                val channel = channelClient.openChannel(node.id, channelPath).await()
                try {
                    channelClient.getOutputStream(channel).await().use { output ->
                        apkFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                        output.flush()
                    }
                } finally {
                    runCatching { channelClient.close(channel).await() }
                }
            }
            nodes.size
        }
    }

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

    suspend fun pushPhoneSessionToWatch(session: StrollSession, urgent: Boolean = true) {
        val json = PkWalkerJson.encodeSession(session)
        val req = PutDataMapRequest.create(WearSyncContract.PATH_PHONE_SESSION_SYNC).apply {
            dataMap.putString(WearSyncContract.KEY_PAYLOAD_JSON, json)
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().apply {
            if (urgent) setUrgent()
        }
        runCatching { dataClient.putDataItem(req).await() }

        if (urgent) {
            runCatching {
                val nodes = nodeClient.connectedNodes.await()
                val bytes = json.encodeToByteArray()
                nodes.forEach { node ->
                    messageClient.sendMessage(node.id, WearSyncContract.PATH_PHONE_SESSION_SYNC, bytes).await()
                }
            }
        }
    }

    suspend fun pushSpriteAssetToWatch(dexId: Int, pngBytes: ByteArray, isShiny: Boolean = false): Result<Unit> = runCatching {
        val req = PutDataMapRequest.create(WearSyncContract.PATH_SPRITE_ASSET).apply {
            dataMap.putInt(WearSyncContract.KEY_SPRITE_DEX_ID, dexId)
            dataMap.putBoolean(WearSyncContract.KEY_SPRITE_IS_SHINY, isShiny)
            dataMap.putAsset(WearSyncContract.KEY_SPRITE_PNG_ASSET, Asset.createFromBytes(pngBytes))
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        dataClient.putDataItem(req).await()
    }

    suspend fun pushSpritePackChunksToWatch(
        sprites: Map<SpriteEntryKey, ByteArray>,
        onBatchProgress: suspend (Int, Int) -> Unit = { _, _ -> }
    ): Result<Int> = runCatching {
        if (sprites.isEmpty()) return@runCatching 0

        // Remove any previous clear signal and stale pack chunks first
        runCatching {
            dataClient.deleteDataItems(Uri.parse("wear://*${WearSyncContract.PATH_SPRITE_CLEAR}")).await()
            dataClient.deleteDataItems(
                Uri.parse("wear://*${WearSyncContract.PATH_SPRITE_PACK_PREFIX}"),
                DataClient.FILTER_PREFIX
            ).await()
        }

        val maxRawBytesPerChunk = 450_000
        val chunks = mutableListOf<List<Map.Entry<SpriteEntryKey, ByteArray>>>()
        var currentBatch = mutableListOf<Map.Entry<SpriteEntryKey, ByteArray>>()
        var currentBytes = 0

        sprites.entries.forEach { entry ->
            val size = entry.value.size
            if (currentBatch.isNotEmpty() && currentBytes + size > maxRawBytesPerChunk) {
                chunks.add(currentBatch)
                currentBatch = mutableListOf()
                currentBytes = 0
            }
            currentBatch.add(entry)
            currentBytes += size
        }
        if (currentBatch.isNotEmpty()) {
            chunks.add(currentBatch)
        }

        val timestamp = System.currentTimeMillis()
        chunks.forEachIndexed { index, batch ->
            val baos = ByteArrayOutputStream()
            ZipOutputStream(baos).use { zos ->
                batch.forEach { (key, bytes) ->
                    val entryName = SpriteFilenameParser.canonicalFileName(key.dexId, key.isShiny)
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
            val zipBytes = baos.toByteArray()
            val req = PutDataMapRequest.create("${WearSyncContract.PATH_SPRITE_PACK_PREFIX}$index").apply {
                dataMap.putAsset(WearSyncContract.KEY_SPRITE_ZIP_ASSET, Asset.createFromBytes(zipBytes))
                dataMap.putInt(WearSyncContract.KEY_SPRITE_CHUNK_INDEX, index)
                dataMap.putInt(WearSyncContract.KEY_SPRITE_CHUNK_TOTAL, chunks.size)
                dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, timestamp + index)
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(req).await()
            onBatchProgress(index + 1, chunks.size)
        }
        chunks.size
    }

    suspend fun clearCustomSpritesOnWatch(): Result<Unit> = runCatching {
        runCatching {
            dataClient.deleteDataItems(
                Uri.parse("wear://*${WearSyncContract.PATH_SPRITE_PACK_PREFIX}"),
                DataClient.FILTER_PREFIX
            ).await()
            dataClient.deleteDataItems(Uri.parse("wear://*${WearSyncContract.PATH_SPRITE_ASSET}")).await()
        }

        val req = PutDataMapRequest.create(WearSyncContract.PATH_SPRITE_CLEAR).apply {
            dataMap.putLong(WearSyncContract.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        dataClient.putDataItem(req).await()

        runCatching {
            val nodes = nodeClient.connectedNodes.await()
            nodes.forEach { node ->
                messageClient.sendMessage(node.id, WearSyncContract.PATH_SPRITE_CLEAR, byteArrayOf()).await()
            }
        }
    }
}
