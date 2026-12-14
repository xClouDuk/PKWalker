package com.pkwalker.wear.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.shared.sync.WatchVersionInfo
import com.pkwalker.wear.BuildConfig
import java.io.File

object WatchApkInstaller {

    const val WATCH_FACE_PACKAGE = "com.pkwalker.watchface"

    fun collectVersionInfo(context: Context): WatchVersionInfo {
        val watchFaceInfo = runCatching {
            val info = context.packageManager.getPackageInfo(WATCH_FACE_PACKAGE, 0)
            info.versionName to PackageInfoCompat.getLongVersionCode(info).toInt()
        }.getOrNull()

        return WatchVersionInfo(
            watchAppVersionName = BuildConfig.VERSION_NAME,
            watchAppVersionCode = BuildConfig.VERSION_CODE,
            watchFaceVersionName = watchFaceInfo?.first,
            watchFaceVersionCode = watchFaceInfo?.second ?: 0,
            reportedAtEpochMs = System.currentTimeMillis()
        )
    }

    fun installReceivedApk(
        context: Context,
        apkFile: File,
        targetLabel: String
    ): WatchUpdateStatusPayload {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return WatchUpdateStatusPayload(
                target = targetLabel,
                state = "NEEDS_PERMISSION",
                message = "Allow 'Install unknown apps' on your watch, then push again.",
                timestampEpochMs = System.currentTimeMillis()
            )
        }

        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("pkwalker_watch_update.apk", 0, apkFile.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val callbackIntent = Intent(context, WatchInstallResultReceiver::class.java).apply {
                    putExtra(WatchInstallResultReceiver.EXTRA_TARGET_LABEL, targetLabel)
                }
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
            WatchUpdateStatusPayload(
                target = targetLabel,
                state = "PROMPTED",
                message = "Check your watch screen to confirm $targetLabel update.",
                timestampEpochMs = System.currentTimeMillis()
            )
        }.getOrElse { err ->
            WatchUpdateStatusPayload(
                target = targetLabel,
                state = "FAILED",
                message = err.message ?: "Watch install session failed.",
                timestampEpochMs = System.currentTimeMillis()
            )
        }
    }
}
