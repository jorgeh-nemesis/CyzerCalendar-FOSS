package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.ui.screens.calendar.CalendarMode
import com.cyzer.cyzercalendar.ui.screens.calendar.shiftedPeriodDate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodNavigationTest {

    @Test
    fun monthShiftClampsToValidMonthEnd() {
        assertEquals(
            LocalDate.of(2026, 2, 28),
            shiftedPeriodDate(LocalDate.of(2026, 1, 31), CalendarMode.MONTH, 1)
        )
        assertEquals(
            LocalDate.of(2025, 12, 31),
            shiftedPeriodDate(LocalDate.of(2026, 1, 31), CalendarMode.MONTH, -1)
        )
    }

    @Test
    fun weekAndDayShiftsMoveByCalendarUnits() {
        val date = LocalDate.of(2026, 12, 22)
        assertEquals(date.plusWeeks(1), shiftedPeriodDate(date, CalendarMode.WEEK, 1))
        assertEquals(date.minusWeeks(1), shiftedPeriodDate(date, CalendarMode.WEEK, -1))
        assertEquals(date.plusDays(1), shiftedPeriodDate(date, CalendarMode.DAY, 1))
        assertEquals(date.minusDays(1), shiftedPeriodDate(date, CalendarMode.DAY, -1))
    }

    @Test
    fun listModeIgnoredAndZeroStepIsANoOp() {
        val date = LocalDate.of(2026, 12, 22)
        assertEquals(date, shiftedPeriodDate(date, CalendarMode.LIST, 1))
        assertEquals(date, shiftedPeriodDate(date, CalendarMode.MONTH, 0))
    }
}
