package com.example.readingteacher.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.readingteacher.data.AppSettings

/** Restarts the lock timer after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (AppSettings(context).lockEnabled && Settings.canDrawOverlays(context)) {
            LockService.start(context)
        }
    }
}
