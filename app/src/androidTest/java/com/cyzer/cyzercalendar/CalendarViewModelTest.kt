package com.cyzer.cyzercalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cyzer.cyzercalendar.ui.screens.calendar.CalendarViewModel
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.*

@RunWith(AndroidJUnit4::class)
class CalendarViewModelTest {

    private lateinit var viewModel: CalendarViewModel

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application
        viewModel = CalendarViewModel(context)
    }

    @Test
    fun testBuildDayGridDynamicRowCount() {
        // v2: grid rows are sized to exactly cover the month (5 or 6 weeks), never a fixed
        // 6-row/42-cell block with an unused trailing row.
        val observedSizes = mutableSetOf<Int>()
        for (i in 1..12) {
            val date = LocalDate.of(2024, i, 1)
            val grid = viewModel.buildDayGrid(date, emptyList(), emptyList(), setOf(1L), true)
            val monthStart = date.withDayOfMonth(1)
            val offset = monthStart.dayOfWeek.value % 7 // default week start = Sunday
            val expectedSize = ((offset + monthStart.lengthOfMonth() + 6) / 7) * 7
            assertEquals("Month $i grid size", expectedSize, grid.size)
            assertTrue("Grid size must be a whole number of weeks", grid.size % 7 == 0)
            observedSizes.add(grid.size)
        }
        // Sanity check that 2024 genuinely exercises both the 5-row and 6-row cases.
        assertTrue("Expected both 35- and 42-cell months across 2024", observedSizes.contains(35) && observedSizes.contains(42))
    }

    @Test
    fun testEventsAppearOnCorrectDays() {
        val date = LocalDate.of(2024, 5, 10)
        val event = EventEntity(id = 1, title = "Test Event", startEpochDay = date.toEpochDay(), calendarId = 1L)
        val grid = viewModel.buildDayGrid(date, listOf(event), emptyList(), setOf(1L), true)
        
        val day10 = grid.filterNotNull().find { it.dayNumber == 10 }
        assert(day10 != null)
        assertEquals(1, day10!!.events.size)
        assertEquals("Test Event", day10.events[0].event.title)
    }

    @Test
    fun testHolidayFiltering() {
        val date = LocalDate.of(2024, 1, 1)
        val holiday = HolidayEntity(date = "2024-01-01", nameEn = "New Year", namePt = "Ano Novo")
        
        val gridWithHols = viewModel.buildDayGrid(date, emptyList(), listOf(holiday), setOf(1L), true)
        val day1WithHols = gridWithHols.filterNotNull().find { it.dayNumber == 1 }
        assertEquals(1, day1WithHols!!.holidays.size)

        val gridWithoutHols = viewModel.buildDayGrid(date, emptyList(), listOf(holiday), setOf(1L), false)
        val day1WithoutHols = gridWithoutHols.filterNotNull().find { it.dayNumber == 1 }
        assertEquals(0, day1WithoutHols!!.holidays.size)
    }
}
