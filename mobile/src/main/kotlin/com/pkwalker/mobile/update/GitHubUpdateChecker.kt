package com.pkwalker.mobile.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.pkwalker.shared.update.AppVersionComparator
import kotlinx.coroutines.Dispatchers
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
 * Checks GitHub Releases (`xClouDuk/PKWalker`) and optionally downloads the Phone APK
 * for Android's package installer via FileProvider.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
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

    suspend fun downloadPhoneApk(
        context: Context,
        apkUrl: String,
        tagName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply {
                if (exists()) {
                    listFiles()?.forEach { it.delete() }
                } else {
                    mkdirs()
                }
            }
            val safeTag = tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "PKWalker-$safeTag-phone.apk")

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
