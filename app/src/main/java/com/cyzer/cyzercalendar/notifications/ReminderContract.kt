package com.cyzer.cyzercalendar.notifications

import android.net.Uri

/** Shared constants for the offline reminder pipeline (AlarmManager + WorkManager + notifications). */
object ReminderContract {
    const val ACTION_REMIND = "com.cyzer.cyzercalendar.action.REMIND"
    const val ACTION_SNOOZE = "com.cyzer.cyzercalendar.action.SNOOZE"
    const val ACTION_DONE = "com.cyzer.cyzercalendar.action.DONE"

    const val CHANNEL_ID = "event_reminders"
    const val CHANNEL_NAME = "Event reminders"
    const val CHANNEL_DESCRIPTION = "Local notifications for calendar event reminders"

    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EPOCH_DAY = "extra_epoch_day"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_TIME_LABEL = "extra_time_label"

    const val SNOOZE_MINUTES = 10
    const val NOTIFICATION_ID_BASE = 7_000

    fun notificationId(eventId: Long, epochDay: Long): Int =
        (NOTIFICATION_ID_BASE + (eventId.hashCode() * 31 + epochDay.toInt())) and 0x7fffffff

    fun reminderUri(eventId: Long, epochDay: Long): Uri =
        Uri.parse("cyzercalendar://reminder/$eventId/$epochDay")

    fun snoozeUri(eventId: Long, epochDay: Long, triggerAt: Long): Uri =
        Uri.parse("cyzercalendar://snooze/$eventId/$epochDay/$triggerAt")
}
