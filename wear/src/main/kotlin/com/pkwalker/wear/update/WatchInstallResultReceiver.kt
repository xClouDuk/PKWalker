package com.pkwalker.wear.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.pkwalker.shared.sync.WatchUpdateStatusPayload
import com.pkwalker.wear.sync.WearDataLayerClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WatchInstallResultReceiver : BroadcastReceiver() {

    companion object {
        const val EXTRA_TARGET_LABEL = "pkwalker_target_label"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val targetLabel = intent.getStringExtra(EXTRA_TARGET_LABEL) ?: "Watch APK"
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmIntent != null) {
                    runCatching {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(confirmIntent)
                    }
                }
                scope.launch {
                    try {
                        WearDataLayerClient(context.applicationContext).sendUpdateStatusToPhone(
                            WatchUpdateStatusPayload(
                                target = targetLabel,
                                state = "PROMPTED",
                                message = "Tap Update on your watch screen to finish installing $targetLabel.",
                                timestampEpochMs = System.currentTimeMillis()
                            )
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                scope.launch {
                    try {
                        val client = WearDataLayerClient(context.applicationContext)
                        client.pushVersionInfoToPhone(WatchApkInstaller.collectVersionInfo(context.applicationContext))
                        client.sendUpdateStatusToPhone(
                            WatchUpdateStatusPayload(
                                target = targetLabel,
                                state = "SUCCESS",
                                message = "$targetLabel updated cleanly!",
                                timestampEpochMs = System.currentTimeMillis()
                            )
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?: "Update did not complete (status $status)."
                scope.launch {
                    try {
                        WearDataLayerClient(context.applicationContext).sendUpdateStatusToPhone(
                            WatchUpdateStatusPayload(
                                target = targetLabel,
                                state = "FAILED",
                                message = msg,
                                timestampEpochMs = System.currentTimeMillis()
                            )
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
