package com.cyzer.cyzercalendar

import com.cyzer.cyzercalendar.data.holiday.BrazilianHolidayEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EasterTest {

    @Test
    fun testEasterDates() {
        assertEquals(LocalDate.of(2024, 3, 31), BrazilianHolidayEngine.easterSunday(2024))
        assertEquals(LocalDate.of(2025, 4, 20), BrazilianHolidayEngine.easterSunday(2025))
        assertEquals(LocalDate.of(2026, 4, 5), BrazilianHolidayEngine.easterSunday(2026))
    }

    @Test
    fun testCarnivalAndCorpusChristiOffsets() {
        val year = 2024
        val easter = BrazilianHolidayEngine.easterSunday(year)

        // Carnival Monday (Easter - 48 days) -> Feb 12, 2024
        val carnivalMon = easter.minusDays(48)
        assertEquals(2, carnivalMon.monthValue)
        assertEquals(12, carnivalMon.dayOfMonth)

        // Corpus Christi (Easter + 60 days) -> May 30, 2024
        val corpusChristi = easter.plusDays(60)
        assertEquals(5, corpusChristi.monthValue)
        assertEquals(30, corpusChristi.dayOfMonth)
    }

    @Test
    fun testFacultativoClassification() {
        val holidays = BrazilianHolidayEngine.holidaysForYear(2024).associateBy { it.date }

        // Official Feriados Nacionais are never facultativo.
        assertFalse(holidays.getValue("2024-01-01").isFacultativo)
        assertFalse(holidays.getValue("2024-09-07").isFacultativo)

        // Carnaval and Corpus Christi are Ponto Facultativo, not mandatory national holidays.
        assertTrue(holidays.getValue("2024-02-12").isFacultativo) // Carnival Monday
        assertTrue(holidays.getValue("2024-02-13").isFacultativo) // Carnival Tuesday
        assertTrue(holidays.getValue("2024-05-30").isFacultativo) // Corpus Christi

        // Good Friday is an official national holiday, not facultativo.
        assertFalse(holidays.getValue("2024-03-29").isFacultativo)
    }

    @Test
    fun testConsciousnessDayOnlyFrom2024() {
        assertTrue(BrazilianHolidayEngine.holidaysForYear(2024).any { it.date == "2024-11-20" })
        assertFalse(BrazilianHolidayEngine.holidaysForYear(2023).any { it.date == "2023-11-20" })
    }
}
