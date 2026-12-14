package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.ui.theme.*
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private val HourHeight = 64.dp
private val GutterWidth = 48.dp

@Composable
fun WeekTimelineView(
    focusedDate: LocalDate,
    events: List<EventEntity>,
    calendarColors: Map<Long, Long>,
    onSlotTap: (date: LocalDate, minuteOfDay: Int) -> Unit,
    onEventTap: (EventOccurrence) -> Unit,
    onEventMove: (EventOccurrence, newDate: LocalDate, newStartMinute: Int) -> Unit,
    onEventResize: (EventOccurrence, newEndMinute: Int) -> Unit,
    modifier: Modifier = Modifier,
    weekStartDay: DayOfWeek = DayOfWeek.SUNDAY
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val hourHeightPx = with(density) { HourHeight.toPx() }

    val weekStart = remember(focusedDate, weekStartDay) {
        focusedDate.minusDays(weekOffsetOf(focusedDate, weekStartDay).toLong())
    }
    val weekEnd = weekStart.plusDays(6)
    val weekDates = remember(weekStart) { (0..6).map { weekStart.plusDays(it.toLong()) } }
    
    val weekRangeOccurrences = remember(weekStart, events) {
        RecurrenceEngine.expand(events, weekStart, weekEnd)
    }

    val allDayOrMultiDay = weekRangeOccurrences.filter { occ ->
        (occ.event.isAllDay || occ.event.spanDays > 1) &&
        !occ.event.exceptionEpochDays.split(",").filter { it.isNotBlank() }
            .map { it.toLong() }
            .contains(occ.date.toEpochDay())
    }
    val timedSingleDay = weekRangeOccurrences.filter { !it.event.isAllDay && it.event.spanDays == 1 }
        .groupBy { it.date }
    
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    val today = LocalDate.now()

    val weekContainsToday = remember(weekStart) { weekDates.any { it == today } }
    LaunchedEffect(weekStart) {
        if (weekContainsToday) {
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
        // Week Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = GutterWidth, top = 6.dp, bottom = 4.dp)
        ) {
            weekDates.forEach { date ->
                val isToday = date == today
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isToday) CyzerColors.AccentSoft else Color.Transparent)
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.ROOT),
                        color = if (isToday) AccentGreen else CyzerColors.TextMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        color = if (isToday) AccentGreen else CyzerColors.TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // All-day band
        if (allDayOrMultiDay.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = GutterWidth, end = 2.dp)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                allDayOrMultiDay.forEach { occ ->
                    val color = Color(calendarColors[occ.event.calendarId] ?: DefaultEventColor)
                    
                    // Calculate start and end indices within the visible week
                    val occStart = occ.date
                    val occEnd = occ.date.plusDays(occ.event.spanDays.toLong() - 1)
                    
                    val startIndex = if (occStart.isBefore(weekStart)) 0 
                                     else ChronoUnit.DAYS.between(weekStart, occStart).toInt()
                    val endIndex = if (occEnd.isAfter(weekEnd)) 6 
                                   else ChronoUnit.DAYS.between(weekStart, occEnd).toInt()
                    
                    val span = endIndex - startIndex + 1
                    
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (startIndex > 0) {
                            Spacer(modifier = Modifier.weight(startIndex.toFloat()))
                        }
                        Box(
                            modifier = Modifier
                                .weight(span.toFloat())
                                .heightIn(min = 34.dp)
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(color.copy(alpha = 0.16f))
                                .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .semantics {
                                    contentDescription = occ.event.title
                                    role = Role.Button
                                }
                                .clickable { onEventTap(occ) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = (if (occStart.isBefore(weekStart)) "‹ " else "") + 
                                       occ.event.title + 
                                       (if (occEnd.isAfter(weekEnd)) " ›" else ""),
                                color = CyzerColors.TextPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        if (endIndex < 6) {
                            Spacer(modifier = Modifier.weight((6 - endIndex).toFloat()))
                        }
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
                    text = String.format(Locale.US, "%02d", i),
                    color = CyzerColors.TextMuted,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .offset(y = HourHeight * i - 7.dp)
                        .width(GutterWidth)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = GutterWidth)
            ) {
                weekDates.forEachIndexed { _, date ->
                    val dayOccurrences = timedSingleDay[date] ?: emptyList()
                    val positionedBlocks = remember(dayOccurrences) { DayLayout.layout(dayOccurrences) }
                    
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(date) {
                                detectTapGestures { offset ->
                                    val minuteOfDay = (offset.y / hourHeightPx * 60).toInt()
                                    onSlotTap(date, minuteOfDay.coerceIn(0, 1439))
                                }
                            }
                    ) {
                        val laneWidth = maxWidth
                        val laneWidthPx = with(density) { laneWidth.toPx() }
                        
                        positionedBlocks.forEach { block ->
                            val initialTop = HourHeight * (block.startMinute / 60f)
                            val height = HourHeight * ((block.endMinute - block.startMinute) / 60f)
                            val width = laneWidth / block.columnCount
                            
                            var dragOffset by remember { mutableStateOf(Offset.Zero) }
                            var heightDeltaPx by remember { mutableStateOf(0f) }
                            var isDragging by remember { mutableStateOf(false) }
                            var isResizing by remember { mutableStateOf(false) }
                            
                            val color = Color(calendarColors[block.occurrence.event.calendarId] ?: DefaultEventColor)

                            Box(
                                modifier = Modifier
                                    .width(width)
                                    .offset {
                                        val topPx = with(density) { initialTop.toPx() }
                                        val maxTopPx = with(density) { (HourHeight * 24).toPx() } - with(density) { height.toPx() }
                                        val clampedY = (topPx + dragOffset.y).coerceIn(0f, maxTopPx)
                                        IntOffset(
                                            (width.toPx() * block.column + dragOffset.x).roundToInt(),
                                            clampedY.roundToInt()
                                        )
                                    }
                                    .padding(horizontal = 0.5.dp)
                                    .height(height + with(density) { heightDeltaPx.toDp() })
                                    .clip(RoundedCornerShape(7.dp))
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
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .semantics {
                                        contentDescription = block.occurrence.event.title
                                        role = Role.Button
                                    }
                                    .pointerInput(block.occurrence) {
                                        detectDragGestures(
                                            onDragStart = { isDragging = true },
                                            onDragEnd = {
                                                isDragging = false
                                                val deltaMin = (dragOffset.y / hourHeightPx * 60).toInt()
                                                val snappedDeltaMin = (deltaMin / 15) * 15
                                                
                                                val deltaDays = (dragOffset.x / laneWidthPx).roundToInt()
                                                val newDate = date.plusDays(deltaDays.toLong())
                                                if (snappedDeltaMin != 0 || deltaDays != 0) {
                                                    onEventMove(block.occurrence, newDate, (block.startMinute + snappedDeltaMin).coerceIn(0, 1425))
                                                }
                                                dragOffset = Offset.Zero
                                            },
                                            onDragCancel = { isDragging = false; dragOffset = Offset.Zero },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffset += dragAmount
                                            }
                                        )
                                    }
                                    .clickable { onEventTap(block.occurrence) }
                                    .padding(1.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(start = 5.dp, top = 1.dp, end = 2.dp)
                                ) {
                                    Text(
                                        text = block.occurrence.event.title,
                                        color = CyzerColors.TextPrimary,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 11.sp,
                                        maxLines = ((height.value + heightDeltaPx / with(density) { 1.dp.toPx() }) / 12).toInt().coerceAtLeast(1)
                                    )
                                }

                                val blockHeightDp = height + with(density) { heightDeltaPx.toDp() }
                                if (blockHeightDp >= 24.dp) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .align(Alignment.BottomCenter)
                                            .pointerInput(block.occurrence) {
                                                detectDragGestures(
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
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        heightDeltaPx += dragAmount.y
                                                    }
                                                )
                                            },
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(bottom = 2.dp)
                                                .size(width = 16.dp, height = 2.5.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(color.copy(alpha = 0.5f))
                                        )
                                    }
                                }
                            }
                        }

                    }
                }
            }

            // High-contrast current-time line spanning the full week, with a solid node on the axis.
            if (weekContainsToday) {
                val nowMinutes = currentTime.hour * 60 + currentTime.minute
                val y = HourHeight * (nowMinutes / 60f)
                Box(
                    modifier = Modifier
                        .offset(x = GutterWidth / 2 - 8.dp, y = y - 8.dp)
                        .size(16.dp)
                        .background(NeonTimeLine.copy(alpha = 0.22f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .offset(x = GutterWidth / 2 - 4.dp, y = y - 4.dp)
                        .size(8.dp)
                        .background(NeonTimeLine, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = GutterWidth)
                        .offset(y = y - 0.75.dp)
                        .height(1.5.dp)
                        .background(NeonTimeLine.copy(alpha = 0.9f))
                )
            }
        }
    }
}
