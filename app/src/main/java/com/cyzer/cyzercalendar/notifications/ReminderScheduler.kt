package com.cyzer.cyzercalendar.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.db.CyzerCalendarDatabase
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Idempotent offline reminder reconciliation.
 *
 * Strategy: on every event mutation (and on boot / time / timezone changes / a 6-hour WorkManager
 * roll-forward) cancel the previously registered alarms and register the next [WINDOW_DAYS] of
 * reminders with AlarmManager. Exact alarms are used when the OS permits, otherwise the OS may
 * batch the alarm (inexact) — never silently dropped.
 */
object ReminderScheduler {
    private const val TAG = "ReminderScheduler"
    const val WINDOW_DAYS = 30L
    private const val PERIODIC_WORK = "reminder-window-roll-forward"
    private const val IMMEDIATE_WORK = "reminder-reconcile-now"

    fun ensurePeriodicWork(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(6, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun enqueueImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    /** Rebuilds all scheduled alarms from the current database. Safe to call repeatedly. */
    suspend fun reconcile(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val dao = CyzerCalendarDatabase.getInstance(app).calendarDao()

        // Cancel everything registered by a previous pass first.
        val previous = ReminderStore.keys(app)
        previous.forEach { key ->
            ReminderStore.parseKey(key)?.let { (eventId, epochDay) ->
                cancelAlarm(app, eventId, epochDay)
            }
        }

        val events = runCatching { dao.getActiveEventsOnce() }.getOrDefault(emptyList())
        val calendarDefaults = runCatching {
            dao.getCalendarsOnce().associate { it.id to it.reminderMinutes }
        }.getOrDefault(emptyMap())

        val today = LocalDate.now()
        val occurrences = RecurrenceEngine.expand(events, today, today.plusDays(WINDOW_DAYS))
        val now = System.currentTimeMillis()
        val scheduled = mutableSetOf<String>()

        occurrences.forEach { occurrence ->
            val event = occurrence.event
            val lead = EventEntity.effectiveReminderMinutes(
                event.reminderMinutes,
                calendarDefaults[event.calendarId] ?: 10
            )
            if (lead < 0) return@forEach

            val startMinute = if (event.isAllDay) 9 * 60 else event.startMinuteOfDay
            val triggerAt = occurrence.date
                .atStartOfDay()
                .plusMinutes(startMinute.toLong())
                .minusMinutes(lead.toLong())
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()

            if (triggerAt <= now + 1_000L) return@forEach

            val timeLabel = if (event.isAllDay) {
                app.getString(R.string.all_day)
            } else {
                String.format(Locale.getDefault(), "%02d:%02d", startMinute / 60, startMinute % 60)
            }

            val epochDay = occurrence.date.toEpochDay()
            if (scheduleAlarm(app, event.id, epochDay, triggerAt, event.title, timeLabel)) {
                scheduled.add(ReminderStore.keyOf(event.id, epochDay))
            }
        }

        ReminderStore.replaceKeys(app, scheduled)
        scheduled.size
    }

    private fun scheduleAlarm(
        context: Context,
        eventId: Long,
        epochDay: Long,
        triggerAt: Long,
        title: String,
        timeLabel: String
    ): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            buildReminderIntent(context, eventId, epochDay, title, timeLabel),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            if (canScheduleExact(alarmManager)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } else {
                // No exact-alarm grant: let the OS batch it. Still fires while idle.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            }
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm not permitted, falling back to inexact window", se)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
                true
            }.getOrDefault(false)
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to schedule reminder for event $eventId", t)
            false
        }
    }

    /** Schedules a one-off snooze alarm relative to now (used by the notification action). */
    fun scheduleSnooze(
        context: Context,
        eventId: Long,
        epochDay: Long,
        title: String,
        timeLabel: String,
        delayMinutes: Int = ReminderContract.SNOOZE_MINUTES
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(delayMinutes.toLong())
        val intent = buildReminderIntent(context, eventId, epochDay, title, timeLabel).apply {
            data = ReminderContract.snoozeUri(eventId, epochDay, triggerAt)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            if (canScheduleExact(alarmManager)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }
    }

    private fun buildReminderIntent(
        context: Context,
        eventId: Long,
        epochDay: Long,
        title: String,
        timeLabel: String
    ): Intent = Intent(context, ReminderReceiver::class.java).apply {
        action = ReminderContract.ACTION_REMIND
        data = ReminderContract.reminderUri(eventId, epochDay)
        putExtra(ReminderContract.EXTRA_EVENT_ID, eventId)
        putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
        putExtra(ReminderContract.EXTRA_TITLE, title)
        putExtra(ReminderContract.EXTRA_TIME_LABEL, timeLabel)
    }

    private fun cancelAlarm(context: Context, eventId: Long, epochDay: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderContract.ACTION_REMIND
            data = ReminderContract.reminderUri(eventId, epochDay)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pendingIntent?.cancel()
    }

    private fun canScheduleExact(alarmManager: AlarmManager): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
}
