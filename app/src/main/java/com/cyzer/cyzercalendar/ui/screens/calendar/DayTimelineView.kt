package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.ui.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

private val HourHeight = 64.dp
private val GutterWidth = 56.dp

/** Compact sub-header showing the fully-spelled active date, with a dynamic HOJE/TODAY badge. */
@Composable
private fun DaySubHeader(date: LocalDate, isToday: Boolean, isEnglish: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CyzerColors.GlassLayerFill)
            .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = fullDateLabel(date, isEnglish),
            color = CyzerColors.TextPrimary,
            fontSize = 13.sp,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold
        )
        if (isToday) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonTimeLine.copy(alpha = 0.14f))
                    .border(1.dp, NeonTimeLine.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = stringResource(R.string.today_label),
                    color = NeonTimeLine,
                    fontSize = 9.5.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun DayTimelineView(
    date: LocalDate,
    occurrences: List<EventOccurrence>,
    calendarColors: Map<Long, Long>,
    onSlotTap: (minuteOfDay: Int) -> Unit,
    onEventTap: (EventOccurrence) -> Unit,
    onEventMove: (EventOccurrence, newStartMinute: Int) -> Unit,
    onEventResize: (EventOccurrence, newEndMinute: Int) -> Unit,
    modifier: Modifier = Modifier,
    isEnglish: Boolean = true,
    showHeader: Boolean = true
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val hourHeightPx = with(density) { HourHeight.toPx() }
    
    // Only time-layout single-day non-all-day events in the grid
    val timedSingleDay = occurrences.filter { !it.event.isAllDay && it.event.spanDays == 1 }
    val positionedBlocks = remember(timedSingleDay) { DayLayout.layout(timedSingleDay) }
    
    val allDayOrMultiDay = occurrences.filter { occ ->
        (occ.event.isAllDay || occ.event.spanDays > 1) &&
        !occ.event.exceptionEpochDays.split(",").filter { it.isNotBlank() }
            .map { it.toLong() }
            .contains(occ.date.toEpochDay())
    }

    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    val isToday = remember(date) { date == LocalDate.now() }

    LaunchedEffect(isToday) {
        if (isToday) {
            while (true) {
                currentTime = LocalTime.now()
                delay(60_000)
            }
        }
    }

    LaunchedEffect(Unit) {
        scrollState.scrollTo((7 * hourHeightPx).toInt())
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader) {
            DaySubHeader(date = date, isToday = isToday, isEnglish = isEnglish)
        }

        if (occurrences.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.no_events_day),
                    color = CyzerColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.no_events_day_hint),
                    color = CyzerColors.TextMuted,
                    fontSize = 11.5.sp
                )
            }
        }

        if (allDayOrMultiDay.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                allDayOrMultiDay.forEach { occ ->
                    val color = Color(calendarColors[occ.event.calendarId] ?: DefaultEventColor)
                    val isContinuing = occ.date.isBefore(date)
                    val endsLater = occ.date.plusDays(occ.event.spanDays.toLong() - 1).isAfter(date)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(color.copy(alpha = 0.16f))
                            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .semantics {
                                contentDescription = occ.event.title
                                role = Role.Button
                            }
                            .clickable { onEventTap(occ) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = (if (isContinuing) "‹ " else "") + 
                                   occ.event.title + 
                                   (if (endsLater) " ›" else ""),
                            color = CyzerColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(top = 8.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HourHeight * 24)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val minuteOfDay = (offset.y / hourHeightPx * 60).toInt()
                            onSlotTap(minuteOfDay.coerceIn(0, 1439))
                        }
                    }
            ) {
                for (i in 0..24) {
                    val y = i * hourHeightPx
                    drawLine(
                        color = CyzerColors.Outline.copy(alpha = if (i % 24 == 0) 0.9f else 0.55f),
                        start = Offset(GutterWidth.toPx(), y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }
            }

            for (i in 0..23) {
                Text(
                    text = String.format(Locale.US, "%02d:00", i),
                    color = CyzerColors.TextMuted,
                    fontSize = 10.5.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .offset(y = HourHeight * i - 7.dp)
                        .width(GutterWidth)
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HourHeight * 24)
                    .padding(start = GutterWidth)
            ) {
                val laneWidth = maxWidth
                
                positionedBlocks.forEach { block ->
                    val initialTop = HourHeight * (block.startMinute / 60f)
                    val currentHeight = HourHeight * ((block.endMinute - block.startMinute) / 60f)
                    val width = laneWidth / block.columnCount
                    
                    var offsetPx by remember { mutableStateOf(0f) }
                    var heightDeltaPx by remember { mutableStateOf(0f) }
                    var isDragging by remember { mutableStateOf(false) }
                    var isResizing by remember { mutableStateOf(false) }
                    
                    val color = Color(calendarColors[block.occurrence.event.calendarId] ?: DefaultEventColor)

                    Box(
                        modifier = Modifier
                            .width(width)
                            .offset {
                                val topPx = with(density) { initialTop.toPx() }
                                val maxTopPx = with(density) { (HourHeight * 24).toPx() } - with(density) { currentHeight.toPx() }
                                val clampedY = (topPx + offsetPx).coerceIn(0f, maxTopPx)
                                IntOffset((width.toPx() * block.column).roundToInt(), clampedY.roundToInt())
                            }
                            .padding(horizontal = 1.dp)
                            .height(currentHeight + with(density) { heightDeltaPx.toDp() })
                            .clip(RoundedCornerShape(8.dp))
                            .drawBehind {
                                drawRect(
                                    color = color,
                                    size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)
                                )
                            }
                            .background(if (isDragging || isResizing) color.copy(alpha = 0.3f) else color.copy(alpha = 0.14f))
                            .border(
                                width = 1.dp,
                                color = color.copy(alpha = if (isDragging || isResizing) 0.9f else 0.55f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .semantics {
                                contentDescription = block.occurrence.event.title
                                role = Role.Button
                            }
                            .pointerInput(block.occurrence) {
                                detectVerticalDragGestures(
                                    onDragStart = { isDragging = true },
                                    onDragEnd = {
                                        isDragging = false
                                        val deltaMin = (offsetPx / hourHeightPx * 60).toInt()
                                        val snappedDelta = (deltaMin / 15) * 15
                                        if (snappedDelta != 0) {
                                            onEventMove(block.occurrence, (block.startMinute + snappedDelta).coerceIn(0, 1425))
                                        }
                                        offsetPx = 0f
                                    },
                                    onDragCancel = { isDragging = false; offsetPx = 0f },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        offsetPx += dragAmount
                                    }
                                )
                            }
                            .clickable { onEventTap(block.occurrence) }
                            .padding(start = 9.dp, top = 6.dp, end = 6.dp, bottom = 4.dp)
                    ) {
                        Column {
                            Text(
                                text = block.occurrence.event.title,
                                color = CyzerColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = ((currentHeight.value + heightDeltaPx / with(density) { 1.dp.toPx() }) / 16).toInt().coerceAtLeast(1)
                            )
                        }
                        
                        val blockHeightDp = currentHeight + with(density) { heightDeltaPx.toDp() }
                        if (blockHeightDp >= 32.dp) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .align(Alignment.BottomCenter)
                                    .pointerInput(block.occurrence) {
                                        detectVerticalDragGestures(
                                            onDragStart = { isResizing = true },
                                            onDragEnd = {
                                                isResizing = false
                                                val deltaMin = (heightDeltaPx / hourHeightPx * 60).toInt()
                                                val snappedDelta = (deltaMin / 15) * 15
                                                if (snappedDelta != 0) {
                                                    val minEnd = block.startMinute + 15
                                                    val newEnd = (block.endMinute + snappedDelta).coerceAtLeast(minEnd).coerceAtMost(1440)
                                                    onEventResize(block.occurrence, newEnd)
                                                }
                                                heightDeltaPx = 0f
                                            },
                                            onDragCancel = { isResizing = false; heightDeltaPx = 0f },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                heightDeltaPx += dragAmount
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                // visible grabber
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(color.copy(alpha = 0.55f))
                                )
                            }
                        }
                    }
                }

                if (isToday) {
                    val nowMinutes = currentTime.hour * 60 + currentTime.minute
                    val y = HourHeight * (nowMinutes / 60f)

                    // Solid node on the left time axis, marking the exact current time.
                    Box(
                        modifier = Modifier
                            .offset(x = -(GutterWidth / 2 + 8.dp), y = y - 8.dp)
                            .size(16.dp)
                            .background(NeonTimeLine.copy(alpha = 0.22f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = -(GutterWidth / 2 + 4.dp), y = y - 4.dp)
                            .size(8.dp)
                            .background(NeonTimeLine, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = y - 0.75.dp)
                            .height(1.5.dp)
                            .background(NeonTimeLine.copy(alpha = 0.9f))
                    )
                }
            }
        }
    }
}
