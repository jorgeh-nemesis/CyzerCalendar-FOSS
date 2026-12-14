package com.cyzer.cyzercalendar.data.local.dao

import androidx.room.*
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarDao {
    @Insert
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Delete
    suspend fun deleteEvent(event: EventEntity)

    @Query("SELECT * FROM events WHERE state = :state")
    fun getEventsByState(state: String): Flow<List<EventEntity>>

    @Query("SELECT * FROM events")
    fun getAllEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE uuid = :uuid LIMIT 1")
    suspend fun getEventByUuid(uuid: String): EventEntity?

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: Long): EventEntity?

    // One-shot snapshots used by the reminder worker/scheduler (no Flow collection needed there).
    @Query("SELECT * FROM events WHERE state = 'ACTIVE'")
    suspend fun getActiveEventsOnce(): List<EventEntity>

    @Query("SELECT * FROM calendars")
    fun getCalendars(): Flow<List<CalendarEntity>>

    @Query("SELECT * FROM calendars")
    suspend fun getCalendarsOnce(): List<CalendarEntity>

    /**
     * Idempotently guarantees the default "Personal" calendar exists. Fresh installs and
     * installs upgraded across the v2→v3 calendar migration boundary can otherwise have an
     * empty calendars table, which makes the month grid filter out every event.
     */
    @Query(
        "INSERT OR IGNORE INTO calendars " +
            "(id, name, colorHex, isVisible, isDefault, reminderMinutes) " +
            "VALUES (1, 'Personal', 4281269332, 1, 1, 10)"
    )
    suspend fun ensureDefaultCalendar()

    @Insert suspend fun insertCalendar(c: CalendarEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalendar(c: CalendarEntity)
    @Update suspend fun updateCalendar(c: CalendarEntity)
    @Delete suspend fun deleteCalendar(c: CalendarEntity)

    @Query("UPDATE events SET calendarId = 1 WHERE calendarId = :oldId")
    suspend fun reassignEventsToDefault(oldId: Long)

    @Transaction
    suspend fun deleteCalendarAndReassignEvents(c: CalendarEntity) {
        if (c.id != 1L) {
            reassignEventsToDefault(c.id)
            deleteCalendar(c)
        }
    }

    @Query("SELECT * FROM brazilian_holidays")
    suspend fun getAllHolidays(): List<HolidayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(holidays: List<HolidayEntity>)

    @Query("UPDATE events SET state = :state WHERE id IN (:ids)")
    suspend fun setStateForIds(ids: List<Long>, state: String)

    @Query("UPDATE events SET calendarId = :calId WHERE id IN (:ids)")
    suspend fun setCalendarForIds(ids: List<Long>, calId: Long)

    @Query("DELETE FROM events WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
