package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil

/**
 * Compact interactive 7x6 month grid embedded in the navigation drawer for rapid date jumps.
 * Purely local browse state (displayMonth) — only [onDayClick] pushes a date to the caller.
 */
@Composable
fun MiniMonthCalendar(
    displayMonth: LocalDate,
    selectedDate: LocalDate?,
    weekStartDay: DayOfWeek,
    isEnglish: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthStart = displayMonth.withDayOfMonth(1)
    val offset = weekOffsetOf(monthStart, weekStartDay)
    val daysInMonth = monthStart.lengthOfMonth()
    val totalCells = ceil((offset + daysInMonth) / 7.0).toInt() * 7
    val today = LocalDate.now()
    val labels = orderedWeekdayLabels(weekStartDay, isEnglish)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevMonth, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = null,
                    tint = CyzerColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = monthYearLabel(displayMonth, isEnglish),
                color = CyzerColors.TextPrimary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onNextMonth, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CyzerColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    text = label,
                    color = CyzerColors.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        for (rowStart in 0 until totalCells step 7) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0..6) {
                    val cellIndex = rowStart + col
                    val dayNum = cellIndex - offset + 1
                    val date = if (dayNum in 1..daysInMonth) monthStart.plusDays((dayNum - 1).toLong()) else null
                    val isSelected = date != null && date == selectedDate
                    val isToday = date != null && date == today
                    val cellDescription = date?.let { fullDateLabel(it, isEnglish) } ?: ""
                    val cellShape = RoundedCornerShape(8.dp)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(1.dp)
                            .clip(cellShape)
                            .background(
                                when {
                                    isToday -> CyzerColors.Accent
                                    isSelected -> CyzerColors.AccentSoft
                                    else -> Color.Transparent
                                }
                            )
                            .then(
                                if (isSelected && !isToday) {
                                    Modifier.border(1.dp, CyzerColors.AccentBorder, cellShape)
                                } else Modifier
                            )
                            .semantics { contentDescription = cellDescription }
                            .clickable(enabled = date != null, role = Role.Button) { date?.let(onDayClick) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (date != null) {
                            Text(
                                text = dayNum.toString(),
                                color = when {
                                    isToday -> Color.Black
                                    isSelected -> CyzerColors.Accent
                                    else -> CyzerColors.TextPrimary
                                },
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
