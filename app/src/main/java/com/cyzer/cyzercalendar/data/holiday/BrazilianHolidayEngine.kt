package com.cyzer.cyzercalendar.data.holiday

import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Zero-API, fully offline Brazilian holiday engine.
 *
 * Movable feast dates (Carnaval, Sexta-feira da Paixão, Corpus Christi) are derived from
 * Easter Sunday via the Meeus/Jones/Butcher (Gregorian) algorithm. Static national dates are
 * hardcoded. No network call is ever made — the whole calendar is computable on-device.
 */
object BrazilianHolidayEngine {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** Meeus/Jones/Butcher algorithm: the Gregorian-calendar date of Easter Sunday for [year]. */
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4; val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4; val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    /**
     * All recognized dates for [year], each flagged as an official "Feriado Nacional"
     * (isFacultativo = false) or an optional "Ponto Facultativo" (isFacultativo = true).
     */
    fun holidaysForYear(year: Int): List<HolidayEntity> {
        val out = mutableListOf(
            holiday(LocalDate.of(year, 1, 1), "New Year's Day", "Confraternização Universal"),
            holiday(LocalDate.of(year, 4, 21), "Tiradentes Day", "Dia de Tiradentes"),
            holiday(LocalDate.of(year, 5, 1), "Labor Day", "Dia do Trabalho"),
            holiday(LocalDate.of(year, 9, 7), "Independence Day", "Dia da Independência"),
            holiday(LocalDate.of(year, 10, 12), "Our Lady of Aparecida", "Nossa Senhora Aparecida"),
            holiday(LocalDate.of(year, 11, 2), "All Souls' Day", "Finados"),
            holiday(LocalDate.of(year, 11, 15), "Republic Proclamation Day", "Proclamação da República"),
            holiday(LocalDate.of(year, 12, 25), "Christmas Day", "Natal")
        )

        // National holiday under Law 14.759/2023, observed federally from 2024 onward.
        if (year >= 2024) {
            out.add(holiday(LocalDate.of(year, 11, 20), "Black Awareness Day", "Dia da Consciência Negra"))
        }

        val easter = easterSunday(year)
        out.add(holiday(easter.minusDays(2), "Good Friday", "Sexta-feira da Paixão"))
        out.add(holiday(easter.minusDays(48), "Carnival Monday", "Carnaval (Segunda-feira)", isFacultativo = true))
        out.add(holiday(easter.minusDays(47), "Carnival Tuesday", "Carnaval (Terça-feira)", isFacultativo = true))
        out.add(holiday(easter.plusDays(60), "Corpus Christi", "Corpus Christi", isFacultativo = true))

        return out
    }

    private fun holiday(date: LocalDate, nameEn: String, namePt: String, isFacultativo: Boolean = false) =
        HolidayEntity(date.format(formatter), nameEn, namePt, isFacultativo)
}
