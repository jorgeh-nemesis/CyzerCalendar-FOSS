package com.cyzer.cyzercalendar.ui.screens.calendar

import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * A single day cell in the month grid. Multi-day/all-day occurrences are also present in
 * [occurrences] (for accessibility/full event counts) but are painted as spanning bars by the UI.
 */
data class MonthCell(
    val date: LocalDate,
    val dayNumber: Int,
    val inCurrentMonth: Boolean,
    val holidays: List<HolidayEntity>,
    val occurrences: List<EventOccurrence>,
    val densityWeight: Float = 0f
) {
    /** Timed, single-day occurrences rendered as inline chips. */
    val timedOccurrences: List<EventOccurrence>
        get() = occurrences.filter { it.event.spanDays <= 1 && !it.event.isAllDay }
}

/** One horizontal segment of a multi-day/all-day event bar inside a single week row. */
data class MonthSpanSegment(
    val occurrence: EventOccurrence,
    val startColumn: Int,
    val endColumn: Int,
    val lane: Int,
    val continuesBefore: Boolean,
    val continuesAfter: Boolean
)

/** A week row of the month grid plus the spanning bars that overlay it. */
data class MonthWeek(
    val startDate: LocalDate,
    val cells: List<MonthCell>,
    val spans: List<MonthSpanSegment>,
    val laneCount: Int
)

/** Immutable, precomputed month bucket consumed by the month grid and the "Visão Mensal" list. */
data class MonthGrid(
    val monthStart: LocalDate,
    val weeks: List<MonthWeek>,
    val monthOccurrences: List<EventOccurrence>
) {
    val allCells: List<MonthCell>
        get() = weeks.flatMap { it.cells }

    fun cellFor(date: LocalDate): MonthCell? =
        weeks.firstOrNull { !date.isBefore(it.startDate) && date.isBefore(it.startDate.plusDays(7)) }
            ?.cells?.firstOrNull { it.date == date }

    companion object {
        val Empty: MonthGrid = MonthGrid(
            monthStart = LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()),
            weeks = emptyList(),
            monthOccurrences = emptyList()
        )
    }
}

/**
 * Expands recurring events exactly once per month request, then buckets them by visible grid day.
 * Spanning segments are assigned greedily to lanes per week row so bars never overlap.
 *
 * All work here is pure/CPU-bound and is invoked from a background dispatcher by the ViewModel.
 */
object OccurrenceIndex {

    fun buildMonthGrid(
        events: List<EventEntity>,
        focusedDate: LocalDate,
        weekStart: DayOfWeek,
        holidays: List<HolidayEntity>,
        showHolidays: Boolean,
        visibleCalendarIds: Set<Long>
    ): MonthGrid {
        val monthStart = focusedDate.with(TemporalAdjusters.firstDayOfMonth())
        val monthEnd = focusedDate.with(TemporalAdjusters.lastDayOfMonth())
        val leading = weekOffsetOf(monthStart, weekStart)
        val trailing = 6 - weekOffsetOf(monthEnd, weekStart)
        val gridStart = monthStart.minusDays(leading.toLong())
        val gridEnd = monthEnd.plusDays(trailing.toLong())

        val occurrences = RecurrenceEngine.expand(events, gridStart, gridEnd)
            .filter { it.event.calendarId in visibleCalendarIds }

        // Bucket every occurrence into each visible day it covers, so multi-day spans can be
        // counted/semantically described on every day they touch.
        val byDate = HashMap<LocalDate, MutableList<EventOccurrence>>()
        occurrences.forEach { occurrence ->
            val span = occurrence.event.spanDays.coerceAtLeast(1)
            for (index in 0 until span) {
                val day = occurrence.date.plusDays(index.toLong())
                if (day.isBefore(gridStart) || day.isAfter(gridEnd)) continue
                byDate.getOrPut(day) { mutableListOf() }.add(occurrence)
            }
        }

        val holidaysByDate: Map<LocalDate, HolidayEntity> = if (showHolidays) {
            holidays.mapNotNull { holiday ->
                runCatching { LocalDate.parse(holiday.date) }.getOrNull()?.let { it to holiday }
            }.toMap()
        } else {
            emptyMap()
        }

        val totalDays = leading + monthStart.lengthOfMonth() + trailing
        val weeks = (0 until totalDays / 7).map { weekIndex ->
            val rowStart = gridStart.plusDays(weekIndex.toLong() * 7)
            val rowEnd = rowStart.plusDays(6)
            val cells = (0..6).map { column ->
                val date = rowStart.plusDays(column.toLong())
                val dayOccurrences = byDate[date].orEmpty().sortedWith(occurrenceOrder)
                MonthCell(
                    date = date,
                    dayNumber = date.dayOfMonth,
                    inCurrentMonth = date.year == monthStart.year && date.month == monthStart.month,
                    holidays = listOfNotNull(holidaysByDate[date]),
                    occurrences = dayOccurrences,
                    densityWeight = (dayOccurrences.size.coerceAtMost(6) / 6f)
                )
            }
            val (spans, laneCount) = buildWeekSpans(occurrences, rowStart, rowEnd)
            MonthWeek(rowStart, cells, spans, laneCount)
        }

        val monthOccurrences = occurrences
            .filter { !it.date.isBefore(monthStart) && !it.date.isAfter(monthEnd) }
            .sortedWith(compareBy<EventOccurrence>({ it.date }, { if (it.event.isAllDay) 0 else 1 }, { it.event.startMinuteOfDay }, { it.event.title.lowercase(Locale.ROOT) }, { it.event.id }))

        return MonthGrid(monthStart, weeks, monthOccurrences)
    }

    private val occurrenceOrder = compareBy<EventOccurrence>(
        { if (it.event.isAllDay) 0 else 1 },
        { it.event.startMinuteOfDay },
        { it.event.title.lowercase(Locale.ROOT) },
        { it.event.id }
    )

    private data class SpanCandidate(
        val occurrence: EventOccurrence,
        val startColumn: Int,
        val endColumn: Int
    )

    private fun buildWeekSpans(
        occurrences: List<EventOccurrence>,
        rowStart: LocalDate,
        rowEnd: LocalDate
    ): Pair<List<MonthSpanSegment>, Int> {
        val candidates = occurrences.mapNotNull { occurrence ->
            val span = occurrence.event.spanDays.coerceAtLeast(1)
            // Single-day timed events are renderered as inline chips, not bars.
            if (span <= 1 && !occurrence.event.isAllDay) return@mapNotNull null

            val occurrenceEnd = occurrence.date.plusDays((span - 1).toLong())
            if (occurrenceEnd.isBefore(rowStart) || occurrence.date.isAfter(rowEnd)) return@mapNotNull null

            val segmentStart = if (occurrence.date.isBefore(rowStart)) rowStart else occurrence.date
            val segmentEnd = if (occurrenceEnd.isAfter(rowEnd)) rowEnd else occurrenceEnd
            SpanCandidate(
                occurrence = occurrence,
                startColumn = ChronoUnit.DAYS.between(rowStart, segmentStart).toInt(),
                endColumn = ChronoUnit.DAYS.between(rowStart, segmentEnd).toInt()
            )
        }.sortedWith(
            compareBy<SpanCandidate>({ it.startColumn }, { -it.endColumn }, { it.occurrence.event.id }, { it.occurrence.date })
        )

        if (candidates.isEmpty()) return emptyList<MonthSpanSegment>() to 0

        val laneEnds = mutableListOf<Int>()
        val segments = ArrayList<MonthSpanSegment>(candidates.size)
        for (candidate in candidates) {
            val existingLane = laneEnds.indexOfFirst { it < candidate.startColumn }
            val lane = if (existingLane >= 0) {
                laneEnds[existingLane] = candidate.endColumn
                existingLane
            } else {
                laneEnds.add(candidate.endColumn)
                laneEnds.lastIndex
            }

            val span = candidate.occurrence.event.spanDays.coerceAtLeast(1)
            val occurrenceEnd = candidate.occurrence.date.plusDays((span - 1).toLong())
            segments += MonthSpanSegment(
                occurrence = candidate.occurrence,
                startColumn = candidate.startColumn,
                endColumn = candidate.endColumn,
                lane = lane,
                continuesBefore = candidate.occurrence.date.isBefore(rowStart),
                continuesAfter = occurrenceEnd.isAfter(rowEnd)
            )
        }
        return segments to laneEnds.size
    }
}
