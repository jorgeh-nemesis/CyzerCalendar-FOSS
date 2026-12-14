package com.cyzer.cyzercalendar.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the Snooze / Done notification actions without opening the app. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(ReminderContract.EXTRA_EVENT_ID, -1L)
        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, 0L)
        if (eventId < 0) return

        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: ""
        val timeLabel = intent.getStringExtra(ReminderContract.EXTRA_TIME_LABEL) ?: ""

        when (intent.action) {
            ReminderContract.ACTION_SNOOZE -> {
                ReminderNotifier.cancel(context, eventId, epochDay)
                ReminderScheduler.scheduleSnooze(
                    context = context,
                    eventId = eventId,
                    epochDay = epochDay,
                    title = title,
                    timeLabel = timeLabel
                )
            }
            ReminderContract.ACTION_DONE -> {
                ReminderNotifier.cancel(context, eventId, epochDay)
            }
        }
    }
}
