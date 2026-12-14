package com.cyzer.cyzercalendar.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cyzer.cyzercalendar.MainActivity
import com.cyzer.cyzercalendar.R

/** Creates the reminder channel and posts/cancels its notifications. All local, no network. */
object ReminderNotifier {

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(ReminderContract.CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            ReminderContract.CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(
        context: Context,
        eventId: Long,
        epochDay: Long,
        title: String,
        timeLabel: String
    ) {
        if (!canPostNotifications(context)) return

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionIntent(action: String, suffix: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, ReminderActionReceiver::class.java).apply {
                    this.action = action
                    data = Uri.parse("cyzercalendar://action/$suffix/$eventId/$epochDay")
                    putExtra(ReminderContract.EXTRA_EVENT_ID, eventId)
                    putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                    putExtra(ReminderContract.EXTRA_TITLE, title)
                    putExtra(ReminderContract.EXTRA_TIME_LABEL, timeLabel)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        val unique = eventId.toInt() xor epochDay.toInt()
        val notification = NotificationCompat.Builder(context, ReminderContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.reminder_notification_text, timeLabel))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.reminder_notification_text, timeLabel))
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(
                0,
                context.getString(R.string.snooze),
                actionIntent(ReminderContract.ACTION_SNOOZE, "snooze", unique + 1)
            )
            .addAction(
                0,
                context.getString(R.string.done),
                actionIntent(ReminderContract.ACTION_DONE, "done", unique + 2)
            )
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(ReminderContract.notificationId(eventId, epochDay), notification)
        } catch (_: SecurityException) {
            // Permission was revoked between the check and notify(); ignore.
        }
    }

    fun cancel(context: Context, eventId: Long, epochDay: Long) {
        NotificationManagerCompat.from(context)
            .cancel(ReminderContract.notificationId(eventId, epochDay))
    }
}
