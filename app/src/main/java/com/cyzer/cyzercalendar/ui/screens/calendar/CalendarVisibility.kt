package com.cyzer.cyzercalendar.ui.screens.calendar

import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity

/**
 * Resolves which calendars' events should be visible in the month/week/day views.
 *
 * A completely empty calendars list means storage has not been seeded yet (or an old install
 * missed the default-row migration). In that state the default calendar id (1) is treated as
 * visible so events are not silently hidden from every calendar view. Once real calendars are
 * present, the user's per-calendar visibility choices are honoured exactly.
 */
fun resolveVisibleCalendarIds(calendars: List<CalendarEntity>): Set<Long> =
    if (calendars.isEmpty()) {
        setOf(DEFAULT_CALENDAR_ID)
    } else {
        calendars.asSequence().filter { it.isVisible }.map { it.id }.toSet()
    }

const val DEFAULT_CALENDAR_ID = 1L
