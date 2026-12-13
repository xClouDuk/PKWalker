package com.pkwalker.wear.sensors

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pkwalker.wear.data.WearSessionRepository

/**
 * Re-registers background Health Services passive step monitoring automatically
 * after watch reboot or app update (`v1.2.x` in-place upgrades) so users never
 * have to launch the watch UI first for step tracking to work.
 */
class WatchBootAndUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            if (WatchHardwareStepReader.hasActivityPermission(context)) {
                val appCtx = context.applicationContext
                HealthServicesStepTracker(appCtx, WearSessionRepository(appCtx)).register()
            }
        }
    }
}
