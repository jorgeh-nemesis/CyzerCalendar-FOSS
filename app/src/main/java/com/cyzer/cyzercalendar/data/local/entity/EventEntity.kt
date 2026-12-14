package com.cyzer.cyzercalendar.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",

    // Anchor date of the (first) occurrence, stored as epoch-day (LocalDate.toEpochDay()).
    // Using epoch-day instead of epochMillis removes all timezone ambiguity for all-day logic.
    val startEpochDay: Long,

    // Local wall-clock times, minute precision. -1 startMinuteOfDay == all-day.
    val startMinuteOfDay: Int = 540,  // 09:00
    val endMinuteOfDay: Int = 600,    // 10:00
    val isAllDay: Boolean = false,

    // Multi-day span: how many days the event covers (1 = single day).
    val spanDays: Int = 1,

    // --- Recurrence profile ---
    val recurrence: String = "NONE",        // NONE|DAILY|WEEKLY|MONTHLY|YEARLY
    val recurrenceInterval: Int = 1,         // "every N units", N >= 1
    val recurrenceEndType: String = "NEVER", // NEVER|COUNT|UNTIL
    val recurrenceEndCount: Int = 0,         // used when COUNT
    val recurrenceEndEpochDay: Long = 0,     // used when UNTIL (inclusive)

    // --- Classification ---
    val calendarId: Long = 1,                // FK-ish to CalendarEntity (Phase 4). Default = "Personal".
    val energyLevel: String = "MODERATE",    // priority: PEAK|MODERATE|LOW (stored key retained for DB compat)
    val state: String = "ACTIVE",            // ACTIVE|ARCHIVED|DRAFT
    val exceptionEpochDays: String = "",      // comma-separated LocalDate.toEpochDay()
    val uuid: String = java.util.UUID.randomUUID().toString(),

    // Reminder override. REMINDER_INHERIT (-1) uses the owning calendar's default; a negative
    // value <= REMINDER_NONE (-2) disables the reminder for this event entirely.
    @ColumnInfo(defaultValue = "-1")
    val reminderMinutes: Int = REMINDER_INHERIT
) {
    companion object {
        const val REMINDER_INHERIT = -1
        const val REMINDER_NONE = -2

        /** Resolves the effective lead time, or a negative value when reminders are disabled. */
        fun effectiveReminderMinutes(eventOverride: Int, calendarDefault: Int): Int =
            when {
                eventOverride == REMINDER_NONE -> REMINDER_NONE
                eventOverride >= 0 -> eventOverride
                calendarDefault >= 0 -> calendarDefault
                else -> 10
            }
    }
}
