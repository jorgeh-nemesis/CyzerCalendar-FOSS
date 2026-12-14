package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecurrenceEngineTest {

    @Test
    fun testWeeklyEvery2Weeks() {
        val start = LocalDate.of(2024, 1, 1) // Monday
        val event = EventEntity(
            title = "Bi-weekly sync",
            startEpochDay = start.toEpochDay(),
            recurrence = "WEEKLY",
            recurrenceInterval = 2
        )
        
        val occurrences = RecurrenceEngine.expand(
            listOf(event),
            start,
            start.plusMonths(6)
        )
        
        // Approx 26 weeks in 6 months, so every 2 weeks should be around 13 or 14.
        // Let's count exactly. Jan (5 weeks), Feb (4), Mar (4), Apr (4), May (5), Jun (4) -> 26 weeks.
        // Jan 1, 15, 29, Feb 12, 26, Mar 11, 25, Apr 8, 22, May 6, 20, Jun 3, 17, Jul 1
        assertEquals(14, occurrences.size)
    }

    @Test
    fun testRecurrenceCount() {
        val start = LocalDate.of(2024, 1, 1)
        val event = EventEntity(
            title = "3 times daily",
            startEpochDay = start.toEpochDay(),
            recurrence = "DAILY",
            recurrenceEndType = "COUNT",
            recurrenceEndCount = 3
        )
        
        val occurrences = RecurrenceEngine.expand(
            listOf(event),
            start,
            start.plusYears(1)
        )
        
        assertEquals(3, occurrences.size)
    }

    @Test
    fun testRecurrenceUntil() {
        val start = LocalDate.of(2024, 1, 1)
        val until = LocalDate.of(2024, 1, 10)
        val event = EventEntity(
            title = "Until Jan 10",
            startEpochDay = start.toEpochDay(),
            recurrence = "DAILY",
            recurrenceEndType = "UNTIL",
            recurrenceEndEpochDay = until.toEpochDay()
        )
        
        val occurrences = RecurrenceEngine.expand(
            listOf(event),
            start,
            start.plusYears(1)
        )
        
        // Jan 1 to 10 inclusive is 10 days.
        assertEquals(10, occurrences.size)
    }

    @Test
    fun testNeverDailyOneYear() {
        val start = LocalDate.of(2024, 1, 1)
        val end = LocalDate.of(2024, 12, 31)
        val event = EventEntity(
            title = "All year",
            startEpochDay = start.toEpochDay(),
            recurrence = "DAILY",
            recurrenceEndType = "NEVER"
        )
        
        val occurrences = RecurrenceEngine.expand(
            listOf(event),
            start,
            end
        )
        
        // 2024 is a leap year.
        assertEquals(366, occurrences.size)
    }
}
