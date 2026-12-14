package com.pkwalker.mobile.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import com.pkwalker.mobile.data.CompanionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PhoneInstallResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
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
                pendingResult.finish()
            }
            PackageInstaller.STATUS_SUCCESS -> {
                scope.launch {
                    try {
                        CompanionRepository(context.applicationContext).update {
                            it.copy(lastStatusBanner = "PKWalker update installed successfully!")
                        }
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
                        CompanionRepository(context.applicationContext).update {
                            it.copy(lastStatusBanner = "Update installer: $msg")
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
