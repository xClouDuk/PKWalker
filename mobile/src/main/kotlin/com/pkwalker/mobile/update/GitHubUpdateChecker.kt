package com.pkwalker.mobile.update

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import com.pkwalker.shared.update.AppVersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    val browser_download_url: String = ""
)

@Serializable
private data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val html_url: String = "",
    val body: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

data class ReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val htmlUrl: String,
    val notes: String,
    val phoneApkUrl: String?,
    val watchAppApkUrl: String?,
    val watchFaceApkUrl: String?
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data class UpdateAvailable(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks GitHub Releases (`xClouDuk/PKWalker`), downloads Phone / Watch APKs via
 * Android DownloadManager (with OkHttp fallback), and triggers PackageInstaller sessions.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val RELEASES_PAGE_URL = "https://github.com/xClouDuk/PKWalker/releases"
        const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/xClouDuk/PKWalker/releases/latest"
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PKWalker-Android")
                .get()
                .build()

            val body = client.newCall(request).execute().use { resp ->
                when {
                    resp.code == 404 -> return@withContext UpdateCheckResult.Error("No published GitHub release found yet.")
                    resp.code == 403 -> return@withContext UpdateCheckResult.Error("GitHub API rate limit reached. Try again later.")
                    !resp.isSuccessful -> return@withContext UpdateCheckResult.Error("Update check failed (HTTP ${resp.code}).")
                    else -> resp.body?.string() ?: return@withContext UpdateCheckResult.Error("Empty response from GitHub.")
                }
            }

            val dto = json.decodeFromString<GitHubReleaseDto>(body)
            if (dto.tag_name.isBlank()) {
                return@withContext UpdateCheckResult.Error("Release tag missing in GitHub response.")
            }

            if (AppVersionComparator.isNewerVersion(dto.tag_name, currentVersion)) {
                val release = ReleaseInfo(
                    tagName = dto.tag_name,
                    releaseName = dto.name.ifBlank { dto.tag_name },
                    htmlUrl = dto.html_url.ifBlank { RELEASES_PAGE_URL },
                    notes = dto.body.trim(),
                    phoneApkUrl = dto.assets.firstOrNull {
                        it.name.endsWith("-phone.apk", ignoreCase = true)
                    }?.browser_download_url,
                    watchAppApkUrl = dto.assets.firstOrNull {
                        it.name.endsWith("-watch-app.apk", ignoreCase = true)
                    }?.browser_download_url,
                    watchFaceApkUrl = dto.assets.firstOrNull {
                        it.name.endsWith("-watch-face.apk", ignoreCase = true)
                    }?.browser_download_url
                )
                UpdateCheckResult.UpdateAvailable(currentVersion = currentVersion, release = release)
            } else {
                UpdateCheckResult.UpToDate(currentVersion = currentVersion, latestTag = dto.tag_name)
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.message ?: "Network error while checking for updates.")
        }
    }

    suspend fun downloadApkViaDownloadManager(
        context: Context,
        apkUrl: String,
        fileName: String,
        title: String = "Downloading PKWalker Update"
    ): Result<File> = withContext(Dispatchers.IO) {
        val dmResult = runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: error("DownloadManager unavailable")
            val subDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: error("External downloads dir unavailable")
            val updatesDir = File(subDir, "updates").apply { mkdirs() }
            val destFile = File(updatesDir, fileName)
            if (destFile.exists()) destFile.delete()

            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle(title)
                .setDescription(fileName)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "updates/$fileName")

            val downloadId = dm.enqueue(request)
            val deadlineMs = System.currentTimeMillis() + 120_000L
            while (System.currentTimeMillis() < deadlineMs) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                dm.query(query)?.use { cursor: Cursor ->
                    if (cursor.moveToFirst()) {
                        val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                        val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else -1
                        when (status) {
                            DownloadManager.STATUS_SUCCESSFUL -> {
                                if (destFile.exists() && destFile.length() > 0L) {
                                    return@runCatching destFile
                                }
                                error("Downloaded file missing or empty")
                            }
                            DownloadManager.STATUS_FAILED -> {
                                val reason = if (reasonIdx >= 0) cursor.getInt(reasonIdx) else -1
                                error("DownloadManager failed (code $reason)")
                            }
                        }
                    }
                }
                delay(400L)
            }
            dm.remove(downloadId)
            error("DownloadManager timed out")
        }
        if (dmResult.isSuccess) return@withContext dmResult

        // Fallback to direct OkHttp stream into app cache
        downloadApkDirect(context, apkUrl, fileName)
    }

    suspend fun downloadPhoneApk(
        context: Context,
        apkUrl: String,
        tagName: String
    ): Result<File> {
        val safeTag = tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return downloadApkViaDownloadManager(
            context = context,
            apkUrl = apkUrl,
            fileName = "PKWalker-$safeTag-phone.apk",
            title = "PKWalker $tagName Update"
        )
    }

    private suspend fun downloadApkDirect(
        context: Context,
        apkUrl: String,
        fileName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, fileName)
            if (targetFile.exists()) targetFile.delete()

            val request = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "PKWalker-Android")
                .get()
                .build()

            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Download failed (HTTP ${resp.code})")
                }
                val stream = resp.body?.byteStream() ?: error("Empty APK download stream")
                stream.use { input ->
                    targetFile.outputStream().use { output ->
                        val copied = input.copyTo(output)
                        if (copied <= 0L) error("Downloaded APK was empty")
                    }
                }
            }
            targetFile
        }
    }

    fun installApkWithPackageInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apkFile.inputStream().use { input ->
                session.openWrite("pkwalker_update.apk", 0, apkFile.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val callbackIntent = Intent(context, PhoneInstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )
            session.commit(pendingIntent.intentSender)
        }
    }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
