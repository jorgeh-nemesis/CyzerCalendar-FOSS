package com.cyzer.cyzercalendar

import android.app.Application
import com.cyzer.cyzercalendar.data.local.db.StorageState
import com.cyzer.cyzercalendar.notifications.ReminderNotifier
import com.cyzer.cyzercalendar.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CyzerCalendarApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        System.loadLibrary("sqlcipher")

        // Notification channel + rolling reminder window are local-only (no network).
        ReminderNotifier.createChannel(this)
        ReminderScheduler.ensurePeriodicWork(this)

        // Open encrypted storage off the main thread so a keystore/DB failure can surface as a
        // recoverable UI state instead of crashing during Activity creation.
        appScope.launch {
            StorageState.initialize(this@CyzerCalendarApp)
            if (StorageState.status.value is com.cyzer.cyzercalendar.data.local.db.StorageStatus.Ready) {
                runCatching { ReminderScheduler.reconcile(this@CyzerCalendarApp) }
            }
        }
    }
}
