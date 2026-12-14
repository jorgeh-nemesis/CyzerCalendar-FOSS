package com.cyzer.cyzercalendar.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "calendars")
data class CalendarEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,      // ARGB packed, e.g. 0xFF2EFC54
    val isVisible: Boolean = true,
    val isDefault: Boolean = false,
    // Default lead time, in minutes before an event starts, for reminders in this calendar.
    @ColumnInfo(defaultValue = "10")
    val reminderMinutes: Int = 10
)
