package com.cyzer.cyzercalendar.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-registers alarms after reboot, app update, timezone changes and manual clock changes.
 * WorkManager does the (idempotent) database scan off the main thread.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                ReminderNotifier.createChannel(context)
                ReminderScheduler.ensurePeriodicWork(context)
                ReminderScheduler.enqueueImmediate(context)
            }
        }
    }
}
