package com.openminis.app.telegram

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.openminis.app.logging.AppLogger

/**
 * Restarts the Telegram bridge after a reboot (or after an update replaces
 * the package). Starting a foreground service from BOOT_COMPLETED is one of
 * the allowed background-start exemptions; a refused start is caught in
 * [TelegramBridgeService.start] and simply retried on the next app launch.
 */
class TelegramBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val store = TelegramBridgeStore.get(context)
        if (store.enabled && store.configured) {
            AppLogger.info("TelegramBootReceiver", "[Telegram] $action - restarting bridge")
            TelegramBridgeService.start(context)
        }
    }
}
