package com.cyzer.cyzercalendar.data.recurrence

import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import java.time.LocalDate

/** A concrete materialized occurrence of an event on a specific date. */
data class EventOccurrence(
    val event: EventEntity,
    val date: LocalDate          // the date this particular occurrence falls on
)

object RecurrenceEngine {

    /**
     * Expand [events] into concrete occurrences that intersect [rangeStart]..[rangeEnd] inclusive.
     * Handles interval (every N), end conditions (NEVER/COUNT/UNTIL), and multi-day spans.
     * NEVER-ending events are capped by the requested range, so there is no arbitrary 365 limit.
     */
    fun expand(
        events: List<EventEntity>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate
    ): List<EventOccurrence> {
        val out = mutableListOf<EventOccurrence>()
        for (e in events) {
            if (e.state == "ARCHIVED" || e.state == "DRAFT") continue
            
            val exceptions = e.exceptionEpochDays.split(",")
                .filter { it.isNotBlank() }
                .map { it.toLong() }
                .toSet()

            expandSingle(e, rangeStart, rangeEnd, exceptions, out)
        }
        return out
    }

    private fun expandSingle(
        e: EventEntity,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        exceptions: Set<Long>,
        out: MutableList<EventOccurrence>
    ) {
        val anchor = LocalDate.ofEpochDay(e.startEpochDay)
        val until = if (e.recurrenceEndType == "UNTIL")
            LocalDate.ofEpochDay(e.recurrenceEndEpochDay) else null
        val maxCount = if (e.recurrenceEndType == "COUNT") e.recurrenceEndCount else Int.MAX_VALUE
        val interval = e.recurrenceInterval.coerceAtLeast(1)

        if (e.recurrence == "NONE") {
            if (!exceptions.contains(e.startEpochDay)) {
                addIfIntersects(e, anchor, rangeStart, rangeEnd, out)
            }
            return
        }

        var occurrenceIndex = 0
        var current = anchor
        // Hard safety bound to prevent runaway loops on pathological data.
        val hardCap = 100_000
        var iterations = 0
        while (iterations++ < hardCap) {
            if (occurrenceIndex >= maxCount) break
            if (until != null && current.isAfter(until)) break
            // Past the visible range end (account for multi-day span): stop.
            if (current.isAfter(rangeEnd)) break

            if (!exceptions.contains(current.toEpochDay())) {
                addIfIntersects(e, current, rangeStart, rangeEnd, out)
            }

            occurrenceIndex++
            current = when (e.recurrence) {
                "DAILY"   -> current.plusDays(interval.toLong())
                "WEEKLY"  -> current.plusWeeks(interval.toLong())
                "MONTHLY" -> current.plusMonths(interval.toLong())
                "YEARLY"  -> current.plusYears(interval.toLong())
                else      -> break
            }
        }
    }

    /** Adds the occurrence if its [span] intersects the range. */
    private fun addIfIntersects(
        e: EventEntity,
        occurrenceStart: LocalDate,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        out: MutableList<EventOccurrence>
    ) {
        val span = e.spanDays.coerceAtLeast(1)
        val occurrenceEnd = occurrenceStart.plusDays((span - 1).toLong())
        if (occurrenceEnd.isBefore(rangeStart) || occurrenceStart.isAfter(rangeEnd)) return
        out.add(EventOccurrence(e, occurrenceStart))
    }

    /** Human-readable recurrence sentence for the editor and list (Proton-style). */
    fun describe(e: EventEntity, isEnglish: Boolean): String {
        if (e.recurrence == "NONE") return if (isEnglish) "Does not repeat" else "Não se repete"
        val n = e.recurrenceInterval.coerceAtLeast(1)
        val unit = when (e.recurrence) {
            "DAILY"   -> if (isEnglish) (if (n==1) "day" else "days") else (if (n==1) "dia" else "dias")
            "WEEKLY"  -> if (isEnglish) (if (n==1) "week" else "weeks") else (if (n==1) "semana" else "semanas")
            "MONTHLY" -> if (isEnglish) (if (n==1) "month" else "months") else (if (n==1) "mês" else "meses")
            "YEARLY"  -> if (isEnglish) (if (n==1) "year" else "years") else (if (n==1) "ano" else "anos")
            else -> ""
        }
        val every = if (isEnglish) "Every $n $unit" else "A cada $n $unit"
        val end = when (e.recurrenceEndType) {
            "COUNT" -> if (isEnglish) ", ${e.recurrenceEndCount} times" else ", ${e.recurrenceEndCount} vezes"
            "UNTIL" -> {
                val d = LocalDate.ofEpochDay(e.recurrenceEndEpochDay)
                if (isEnglish) ", until $d" else ", até $d"
            }
            else -> ""
        }
        return every + end
    }
}
