package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import java.time.LocalDate

fun monthRes(monthValue: Int): Int = when (monthValue) {
    1 -> R.string.month_january
    2 -> R.string.month_february
    3 -> R.string.month_march
    4 -> R.string.month_april
    5 -> R.string.month_may
    6 -> R.string.month_june
    7 -> R.string.month_july
    8 -> R.string.month_august
    9 -> R.string.month_september
    10 -> R.string.month_october
    11 -> R.string.month_november
    else -> R.string.month_december
}

/** "Quinta-feira, 30 de Julho" (pt) / "Thursday, July 30" (en) — locale follows the in-app toggle. */
@Composable
fun fullDateLabel(date: LocalDate, isEnglish: Boolean): String {
    val month = stringResource(monthRes(date.monthValue))
    val weekday = date.dayOfWeek.getDisplayName(
        java.time.format.TextStyle.FULL,
        if (isEnglish) java.util.Locale.ENGLISH else java.util.Locale("pt", "BR")
    )
    return stringResource(R.string.full_date_label, weekday, month, date.dayOfMonth)
}

/** Compact "Julho 2026" (pt) / "July 2026" (en) label, e.g. for the mini-calendar header. */
@Composable
fun monthYearLabel(date: LocalDate, isEnglish: Boolean): String {
    val month = stringResource(monthRes(date.monthValue))
    return stringResource(R.string.month_year_label, month, date.year)
}

/** Resource-backed recurrence sentence so the editor/list follow the in-app language. */
@Composable
fun recurrenceDescription(event: EventEntity, isEnglish: Boolean): String {
    if (event.recurrence == "NONE") return stringResource(R.string.frequency_none)
    val n = event.recurrenceInterval.coerceAtLeast(1)
    val unit = when (event.recurrence) {
        "DAILY" -> if (n == 1) stringResource(R.string.recurrence_unit_day)
        else stringResource(R.string.recurrence_unit_days)
        "WEEKLY" -> if (n == 1) stringResource(R.string.recurrence_unit_week)
        else stringResource(R.string.recurrence_unit_weeks)
        "MONTHLY" -> if (n == 1) stringResource(R.string.recurrence_unit_month)
        else stringResource(R.string.recurrence_unit_months)
        "YEARLY" -> if (n == 1) stringResource(R.string.recurrence_unit_year)
        else stringResource(R.string.recurrence_unit_years)
        else -> ""
    }
    val every = stringResource(R.string.recurrence_every, n, unit)
    val end = when (event.recurrenceEndType) {
        "COUNT" -> stringResource(R.string.recurrence_times, event.recurrenceEndCount)
        "UNTIL" -> stringResource(
            R.string.recurrence_until,
            LocalDate.ofEpochDay(event.recurrenceEndEpochDay).toString()
        )
        else -> ""
    }
    return every + end
}
