package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.ui.theme.*
import java.time.LocalDate
import java.util.Locale

enum class MonthLayout { GRID, OVERVIEW }

/** Explicit two-state toggle: rich month grid ↔ full-height "Visão Mensal" agenda. */
@Composable
fun MonthLayoutToggle(
    layout: MonthLayout,
    onLayoutChange: (MonthLayout) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MonthLayoutTab(
            label = stringResource(R.string.month_tab_grid),
            selected = layout == MonthLayout.GRID,
            icon = Icons.Default.DateRange,
            onClick = { onLayoutChange(MonthLayout.GRID) },
            modifier = Modifier.weight(1f)
        )
        MonthLayoutTab(
            label = stringResource(R.string.month_tab_overview),
            selected = layout == MonthLayout.OVERVIEW,
            icon = Icons.Default.List,
            onClick = { onLayoutChange(MonthLayout.OVERVIEW) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MonthLayoutTab(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val background by animateColorAsState(
        targetValue = if (selected) CyzerColors.AccentSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "layoutTabBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AccentGreen else CyzerColors.TextSecondary,
        animationSpec = tween(180),
        label = "layoutTabContent"
    )
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Google Calendar-inspired month grid with inline timed-event chips and multi-day/all-day
 * spanning bars. Row heights flex to the available space so event density never clips the grid.
 */
@Composable
fun MonthGridView(
    grid: MonthGrid,
    calendarColors: Map<Long, Long>,
    selectedDate: LocalDate?,
    isEnglish: Boolean,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(20.dp))
    ) {
        grid.weeks.forEachIndexed { index, week ->
            key(week.startDate) {
                MonthWeekRow(
                    week = week,
                    calendarColors = calendarColors,
                    selectedDate = selectedDate,
                    isEnglish = isEnglish,
                    onDayClick = onDayClick,
                    onDayLongClick = onDayLongClick,
                    onEventClick = onEventClick,
                    modifier = Modifier.weight(1f)
                )
            }
            if (index < grid.weeks.lastIndex) {
                HorizontalDivider(
                    color = CyzerColors.Outline.copy(alpha = 0.8f),
                    thickness = 0.5.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthWeekRow(
    week: MonthWeek,
    calendarColors: Map<Long, Long>,
    selectedDate: LocalDate?,
    isEnglish: Boolean,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val density = LocalDensity.current
        val cellWidth = maxWidth / 7f
        val dayHeaderHeight = 22.dp
        val barHeight = 15.dp
        val barGap = 2.dp
        val barSlot = barHeight + barGap
        val spanAreaHeight = if (week.laneCount == 0) 0.dp else barSlot * week.laneCount.toFloat()
        val chipSlot = with(density) { 19.sp.toDp() }
        val availableForChips = (maxHeight - dayHeaderHeight - spanAreaHeight - 3.dp).coerceAtLeast(0.dp)
        // Guarantee at least one inline chip when there is any usable space, so a dense row
        // never degrades into an event-less cell (the remainder surfaces via the "+N" badge).
        val maxChips = if (availableForChips <= 0.dp) {
            0
        } else {
            (availableForChips.value / chipSlot.value).toInt().coerceIn(1, 3)
        }

        Row(modifier = Modifier.fillMaxSize()) {
            week.cells.forEach { cell ->
                MonthDayCell(
                    cell = cell,
                    calendarColors = calendarColors,
                    selectedDate = selectedDate,
                    isEnglish = isEnglish,
                    dayHeaderHeight = dayHeaderHeight,
                    spanAreaHeight = spanAreaHeight,
                    maxChips = maxChips,
                    onDayClick = onDayClick,
                    onDayLongClick = onDayLongClick,
                    onEventClick = onEventClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        // Bars are drawn last so they sit above the cell paint, while each cell reserves the same
        // span area above its chips to keep the layout collision-free.
        week.spans.forEach { span ->
            val color = calendarColors[span.occurrence.event.calendarId]?.let { Color(it) } ?: AccentGreen
            val x = cellWidth * span.startColumn.toFloat() + 1.dp
            val barWidth = cellWidth * (span.endColumn - span.startColumn + 1).toFloat() - 2.dp
            val y = dayHeaderHeight + barSlot * span.lane.toFloat()
            MonthSpanBar(
                span = span,
                color = color,
                onClick = { onEventClick(span.occurrence) },
                modifier = Modifier
                    .offset(x = x, y = y)
                    .width(barWidth)
                    .height(barHeight)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonthDayCell(
    cell: MonthCell,
    calendarColors: Map<Long, Long>,
    selectedDate: LocalDate?,
    isEnglish: Boolean,
    dayHeaderHeight: androidx.compose.ui.unit.Dp,
    spanAreaHeight: androidx.compose.ui.unit.Dp,
    maxChips: Int,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    modifier: Modifier = Modifier
) {
    val isSelected = selectedDate == cell.date
    val isToday = cell.date == LocalDate.now()
    val holiday = cell.holidays.firstOrNull()

    val dateLabel = fullDateLabel(cell.date, isEnglish)
    val eventTitles = cell.occurrences.joinToString(", ") { it.event.title }
    val baseDescription = if (cell.occurrences.isEmpty()) {
        stringResource(R.string.month_day_no_events, dateLabel)
    } else {
        stringResource(R.string.month_day_events, dateLabel, cell.occurrences.size, eventTitles)
    }
    val description = if (cell.holidays.isNotEmpty()) {
        baseDescription + stringResource(R.string.month_day_holiday_suffix)
    } else {
        baseDescription
    }

    val background by animateColorAsState(
        targetValue = if (isSelected) CyzerColors.AccentSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "dayCellBackground"
    )

    Box(
        modifier = modifier
            .drawBehind {
                drawLine(
                    color = CyzerColors.Outline.copy(alpha = 0.65f),
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 0.5.dp.toPx()
                )
            }
            .background(background)
            .clipToBounds()
            .combinedClickable(
                onClick = { onDayClick(cell.date) },
                onLongClick = { onDayLongClick(cell.date) }
            )
            .semantics {
                contentDescription = description
                selected = isSelected
                role = Role.Button
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dayHeaderHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val numberColor = when {
                    isToday -> Color.Black
                    !cell.inCurrentMonth -> CyzerColors.TextMuted.copy(alpha = 0.55f)
                    isSelected -> AccentGreen
                    holiday != null -> AccentAmber
                    else -> CyzerColors.TextPrimary
                }
                val numberBackground = when {
                    isToday -> AccentGreen
                    isSelected -> CyzerColors.AccentSoft
                    else -> Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(numberBackground, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cell.dayNumber.toString(),
                        color = numberColor,
                        fontSize = 11.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (isToday || isSelected || holiday != null) FontWeight.Bold else FontWeight.SemiBold,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
                if (holiday != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = stringResource(R.string.holiday_cue),
                        color = AccentAmber,
                        fontSize = 8.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFontFamily
                    )
                }
            }

            Spacer(modifier = Modifier.height(spanAreaHeight))

            val timed = cell.timedOccurrences
            val visibleChips = if (maxChips <= 0) emptyList() else timed.take(maxChips)
            val hiddenCount = timed.size - visibleChips.size

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                visibleChips.forEach { occurrence ->
                    val color = calendarColors[occurrence.event.calendarId]?.let { Color(it) } ?: AccentGreen
                    MonthEventChip(
                        occurrence = occurrence,
                        color = color,
                        onClick = { onEventClick(occurrence) },
                        muted = !cell.inCurrentMonth
                    )
                }
                if (hiddenCount > 0) {
                    Text(
                        text = stringResource(R.string.more_events, hiddenCount),
                        color = TextSecondary,
                        fontSize = 8.sp,
                        lineHeight = 9.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthEventChip(
    occurrence: EventOccurrence,
    color: Color,
    onClick: () -> Unit,
    muted: Boolean
) {
    val foreground = if (muted) Color.White else onColor(color)
    val time = timeLabelFor(occurrence)
    val description = stringResource(R.string.month_chip_description, occurrence.event.title, time)
    val chipColor = if (muted) color.copy(alpha = 0.55f) else color

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 14.dp)
            .background(chipColor, RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 3.dp, vertical = 1.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = occurrence.event.title,
            color = foreground,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonthSpanBar(
    span: MonthSpanSegment,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val foreground = onColor(color)
    val title = span.occurrence.event.title
    val prefix = if (span.continuesBefore) "‹ " else ""
    val suffix = if (span.continuesAfter) " ›" else ""
    val time = if (span.occurrence.event.isAllDay) {
        stringResource(R.string.all_day)
    } else {
        timeLabelFor(span.occurrence)
    }
    val description = stringResource(R.string.month_span_description, title, time)

    Box(
        modifier = modifier
            .background(color, RoundedCornerShape(5.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = prefix + title + suffix,
            color = foreground,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Full-height "Visão Mensal" list. Kept one tap away from the month grid so both views get
 * uncramped vertical space.
 */
@Composable
fun MonthOverviewList(
    grid: MonthGrid,
    events: List<EventOccurrence>,
    calendarColors: Map<Long, Long>,
    calendarNames: Map<Long, String>,
    isEnglish: Boolean,
    searchQuery: String,
    searchExpanded: Boolean,
    onSearchToggle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEventClick: (EventOccurrence) -> Unit,
    onHolidayClick: (LocalDate) -> Unit,
    onCreateEvent: () -> Unit,
    swipeState: PeriodSwipeState,
    periodKey: Any?,
    onSwipePrevious: () -> Unit,
    onSwipeNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val holidayItems = remember(grid) {
        grid.allCells
            .filter { it.inCurrentMonth }
            .flatMap { cell -> cell.holidays.map { cell.dayNumber to it } }
            .distinctBy { it.second.date }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.monthly_overview),
                style = MaterialTheme.typography.titleMedium,
                color = CyzerColors.TextPrimary
            )
            IconButton(onClick = onSearchToggle) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = if (searchExpanded) CyzerColors.TextSecondary else AccentGreen
                )
            }
        }

        AnimatedVisibility(
            visible = searchExpanded,
            enter = fadeIn(tween(160)) + expandVertically(tween(160)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(120))
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        stringResource(R.string.search_events_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyzerColors.TextMuted
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentGreen,
                    unfocusedBorderColor = CyzerColors.OutlineStrong,
                    focusedTextColor = CyzerColors.TextPrimary,
                    unfocusedTextColor = CyzerColors.TextPrimary,
                    focusedContainerColor = CyzerColors.Surface,
                    unfocusedContainerColor = CyzerColors.Surface,
                    cursorColor = AccentGreen
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = CyzerColors.TextPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp)
                    .heightIn(min = 52.dp),
                singleLine = true
            )
        }

        HorizontalDivider(
            color = CyzerColors.Outline,
            modifier = Modifier.padding(vertical = 8.dp)
        )

        PeriodSwipeContainer(
            state = swipeState,
            periodKey = periodKey,
            onPrevious = onSwipePrevious,
            onNext = onSwipeNext,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (holidayItems.isEmpty() && events.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(CyzerColors.SurfaceHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = CyzerColors.TextMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.no_events_month),
                        style = MaterialTheme.typography.headlineSmall,
                        color = CyzerColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.no_events_month_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyzerColors.TextMuted,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onCreateEvent,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyzerColors.Accent,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.create_event),
                            color = Color.Black,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = holidayItems,
                        key = { item -> "holiday-${item.second.date}" }
                    ) { (dayNumber, holiday) ->
                        EventAgendaCard(
                            dayNumber = dayNumber,
                            title = if (isEnglish) holiday.nameEn else holiday.namePt,
                            timeLabel = null,
                            tagText = if (holiday.isFacultativo) {
                                stringResource(R.string.holiday_optional)
                            } else {
                                stringResource(R.string.holiday)
                            },
                            accentColor = AccentAmber,
                            onClick = { onHolidayClick(LocalDate.parse(holiday.date)) },
                            highlightQuery = searchQuery,
                            modifier = Modifier.animateItem()
                        )
                    }
                    items(
                        items = events,
                        key = { occurrence -> "event-${occurrence.event.id}-${occurrence.date.toEpochDay()}" }
                    ) { occurrence ->
                        val color = calendarColors[occurrence.event.calendarId]?.let { Color(it) } ?: AccentGreen
                        EventAgendaCard(
                            dayNumber = occurrence.date.dayOfMonth,
                            title = occurrence.event.title,
                            timeLabel = if (occurrence.event.isAllDay) stringResource(R.string.all_day)
                            else String.format(
                                Locale.ROOT,
                                "%02d:%02d",
                                occurrence.event.startMinuteOfDay / 60,
                                occurrence.event.startMinuteOfDay % 60
                            ),
                            tagText = calendarNames[occurrence.event.calendarId] ?: stringResource(R.string.personal),
                            accentColor = color,
                            onClick = { onEventClick(occurrence) },
                            highlightQuery = searchQuery,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

private fun timeLabelFor(occurrence: EventOccurrence): String =
    String.format(
        Locale.ROOT,
        "%02d:%02d",
        occurrence.event.startMinuteOfDay / 60,
        occurrence.event.startMinuteOfDay % 60
    )

private fun onColor(background: Color): Color =
    if (background.luminance() > 0.55f) Color.Black else Color.White
