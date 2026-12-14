package com.pkwalker.mobile.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Extracts the Watch App & Watch Face release APKs bundled inside `mobile-release.apk`
 * (`assets/bundled_watch/`) so paired watches can be updated directly via Wear Data Layer
 * without requiring an active internet fetch or published GitHub release assets first.
 */
object BundledWatchApkHelper {

    const val ASSET_DIR = "bundled_watch"
    const val WATCH_APP_FILE = "pkwalker-watch-app.apk"
    const val WATCH_FACE_FILE = "pkwalker-watch-face.apk"
    const val ASSET_WATCH_APP = "$ASSET_DIR/$WATCH_APP_FILE"
    const val ASSET_WATCH_FACE = "$ASSET_DIR/$WATCH_FACE_FILE"

    fun hasBundledWatchApks(context: Context): Boolean {
        val list = runCatching { context.assets.list(ASSET_DIR)?.toSet() }.getOrNull() ?: return false
        return WATCH_APP_FILE in list && WATCH_FACE_FILE in list
    }

    suspend fun extractBundledApk(
        context: Context,
        assetPath: String,
        outFileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = File(context.cacheDir, "bundled_watch_push").apply { mkdirs() }
            val outFile = File(outDir, outFileName)
            if (outFile.exists()) outFile.delete()
            context.assets.open(assetPath).use { input ->
                outFile.outputStream().use { output ->
                    val copied = input.copyTo(output)
                    if (copied <= 0L) error("Bundled APK asset $assetPath is empty")
                }
            }
            require(outFile.exists() && outFile.length() > 0L) {
                "Failed extracting $assetPath"
            }
            outFile
        }
    }
}
