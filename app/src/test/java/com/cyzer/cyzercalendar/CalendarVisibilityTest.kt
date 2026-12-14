package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.ui.screens.calendar.DEFAULT_CALENDAR_ID
import com.cyzer.cyzercalendar.ui.screens.calendar.OccurrenceIndex
import com.cyzer.cyzercalendar.ui.screens.calendar.resolveVisibleCalendarIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Regression coverage for the month-grid blanking bug: a fresh install had no calendars row,
 * so `visibleCalendarIds` was empty and every occurrence was filtered out of the grid even
 * though LIST mode (which reads all events) still showed the events.
 */
class CalendarVisibilityTest {

    private fun calendar(id: Long, visible: Boolean = true) = CalendarEntity(
        id = id,
        name = "Cal $id",
        colorHex = 0xFF00FF66,
        isVisible = visible,
        isDefault = id == DEFAULT_CALENDAR_ID
    )

    @Test
    fun emptyCalendarsFallBackToDefaultCalendar() {
        assertEquals(setOf(DEFAULT_CALENDAR_ID), resolveVisibleCalendarIds(emptyList()))
    }

    @Test
    fun visibleCalendarsAreHonoured() {
        val ids = resolveVisibleCalendarIds(listOf(calendar(1), calendar(2, visible = false), calendar(3)))
        assertEquals(setOf(1L, 3L), ids)
    }

    @Test
    fun defaultCalendarEventAppearsInDecember2026Grid() {
        val day = LocalDate.of(2026, 12, 15)
        val event = EventEntity(
            id = 1,
            title = "December planning",
            startEpochDay = day.toEpochDay(),
            startMinuteOfDay = 540,
            endMinuteOfDay = 600,
            calendarId = DEFAULT_CALENDAR_ID
        )

        val grid = OccurrenceIndex.buildMonthGrid(
            events = listOf(event),
            focusedDate = LocalDate.of(2026, 12, 1),
            weekStart = DayOfWeek.SUNDAY,
            holidays = emptyList(),
            showHolidays = true,
            visibleCalendarIds = resolveVisibleCalendarIds(emptyList())
        )

        val cell = grid.cellFor(day)
        assertTrue(cell != null)
        assertEquals(1, cell!!.timedOccurrences.size)
        assertEquals("December planning", cell.timedOccurrences.single().event.title)
        assertEquals(1, grid.monthOccurrences.size)
        assertFalse(grid.weeks.isEmpty())
    }
}
