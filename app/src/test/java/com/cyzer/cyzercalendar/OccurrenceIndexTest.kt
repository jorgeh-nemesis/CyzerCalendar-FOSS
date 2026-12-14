package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.ui.screens.calendar.OccurrenceIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class OccurrenceIndexTest {

    @Test
    fun multiDayAllDayEventProducesSpanningSegment() {
        val start = LocalDate.of(2024, 5, 6) // Monday
        val event = EventEntity(
            id = 1,
            title = "Release week",
            startEpochDay = start.toEpochDay(),
            spanDays = 5,
            isAllDay = true,
            calendarId = 1L
        )

        val grid = OccurrenceIndex.buildMonthGrid(
            events = listOf(event),
            focusedDate = LocalDate.of(2024, 5, 15),
            weekStart = DayOfWeek.SUNDAY,
            holidays = emptyList(),
            showHolidays = true,
            visibleCalendarIds = setOf(1L)
        )

        val week = grid.weeks.first { week ->
            week.cells.any { it.date == start }
        }
        val segment = week.spans.single()

        assertEquals(1, segment.startColumn) // Monday (Sunday = 0)
        assertEquals(5, segment.endColumn)   // Friday
        assertFalse(segment.continuesBefore)
        assertFalse(segment.continuesAfter)
        assertEquals(1, week.laneCount)
        assertTrue(week.cells.first { it.date == start }.occurrences.any { it.event.id == 1L })
    }

    @Test
    fun spanCrossingWeekBoundaryContinuesOnBothRows() {
        val start = LocalDate.of(2024, 5, 3) // Friday
        val event = EventEntity(
            id = 2,
            title = "Long weekend",
            startEpochDay = start.toEpochDay(),
            spanDays = 6,
            isAllDay = true,
            calendarId = 1L
        )

        val grid = OccurrenceIndex.buildMonthGrid(
            events = listOf(event),
            focusedDate = LocalDate.of(2024, 5, 15),
            weekStart = DayOfWeek.SUNDAY,
            holidays = emptyList(),
            showHolidays = true,
            visibleCalendarIds = setOf(1L)
        )

        val firstWeek = grid.weeks.first { week -> week.cells.any { it.date == start } }
        val secondWeek = grid.weeks[grid.weeks.indexOf(firstWeek) + 1]

        val firstSegment = firstWeek.spans.single { it.occurrence.event.id == 2L }
        val secondSegment = secondWeek.spans.single { it.occurrence.event.id == 2L }

        assertEquals(5, firstSegment.startColumn) // Friday
        assertEquals(6, firstSegment.endColumn)   // Saturday
        assertTrue(firstSegment.continuesAfter)
        assertEquals(0, secondSegment.startColumn) // Sunday
        assertEquals(3, secondSegment.endColumn)   // Wednesday (six-day span)
        assertTrue(secondSegment.continuesBefore)
    }

    @Test
    fun timedSingleDayEventsStayAsChips() {
        val date = LocalDate.of(2024, 5, 7)
        val timed = EventEntity(
            id = 3,
            title = "Standup",
            startEpochDay = date.toEpochDay(),
            startMinuteOfDay = 540,
            endMinuteOfDay = 555,
            calendarId = 1L
        )

        val grid = OccurrenceIndex.buildMonthGrid(
            events = listOf(timed),
            focusedDate = LocalDate.of(2024, 5, 15),
            weekStart = DayOfWeek.SUNDAY,
            holidays = emptyList(),
            showHolidays = true,
            visibleCalendarIds = setOf(1L)
        )

        val cell = grid.cellFor(date)!!
        assertEquals(1, cell.timedOccurrences.size)
        assertTrue(grid.weeks.flatMap { it.spans }.isEmpty())
    }
}
