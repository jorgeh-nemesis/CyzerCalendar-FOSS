package com.cyzer.cyzercalendar.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives a scheduled reminder alarm and posts the local notification. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderContract.ACTION_REMIND) return
        val eventId = intent.getLongExtra(ReminderContract.EXTRA_EVENT_ID, -1L)
        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, 0L)
        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: return
        val timeLabel = intent.getStringExtra(ReminderContract.EXTRA_TIME_LABEL) ?: ""
        if (eventId < 0) return

        ReminderNotifier.createChannel(context)
        ReminderNotifier.show(context, eventId, epochDay, title, timeLabel)
    }
}
