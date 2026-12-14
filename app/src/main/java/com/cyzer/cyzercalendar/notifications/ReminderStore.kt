package com.cyzer.cyzercalendar.notifications

import android.content.Context

/**
 * Persists the set of alarm keys currently registered with AlarmManager so reconciliation can
 * cancel exact PendingIntents that are no longer valid (deleted/moved events, rolled window).
 */
object ReminderStore {
    private const val PREFS = "reminder_schedule"
    private const val KEY_SCHEDULED = "scheduled_keys"

    fun keys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_SCHEDULED, emptySet())
            ?.toSet()
            ?: emptySet()

    fun replaceKeys(context: Context, keys: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_SCHEDULED, keys)
            .apply()
    }

    fun keyOf(eventId: Long, epochDay: Long): String = "$eventId:$epochDay"

    fun parseKey(key: String): Pair<Long, Long>? {
        val parts = key.split(":")
        if (parts.size != 2) return null
        val eventId = parts[0].toLongOrNull() ?: return null
        val epochDay = parts[1].toLongOrNull() ?: return null
        return eventId to epochDay
    }
}
