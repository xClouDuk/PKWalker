package com.pkwalker.wear.update

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.pkwalker.shared.sync.WatchVersionInfo
import com.pkwalker.wear.BuildConfig

object WatchApkInstaller {

    const val WATCH_FACE_PACKAGE = "com.pkwalker.watchface"

    fun collectVersionInfo(context: Context): WatchVersionInfo {
        val watchFaceInfo = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            BuildConfig.VERSION_NAME to BuildConfig.VERSION_CODE
        } else {
            runCatching {
                val info = context.packageManager.getPackageInfo(WATCH_FACE_PACKAGE, 0)
                info.versionName to PackageInfoCompat.getLongVersionCode(info).toInt()
            }.getOrNull()
        }

        return WatchVersionInfo(
            watchAppVersionName = BuildConfig.VERSION_NAME,
            watchAppVersionCode = BuildConfig.VERSION_CODE,
            watchFaceVersionName = watchFaceInfo?.first,
            watchFaceVersionCode = watchFaceInfo?.second ?: 0,
            reportedAtEpochMs = System.currentTimeMillis()
        )
    }
}
