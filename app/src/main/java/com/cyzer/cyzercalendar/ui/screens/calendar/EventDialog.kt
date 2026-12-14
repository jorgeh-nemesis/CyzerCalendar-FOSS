package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import com.cyzer.cyzercalendar.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDialog(
    event: EventEntity?,
    onSave: (EventEntity) -> Unit,
    onDelete: (EventEntity) -> Unit,
    onDismiss: () -> Unit,
    calendars: List<CalendarEntity>,
    isEnglish: Boolean = true,
    externalError: String? = null
) {
    var title by remember { mutableStateOf(event?.title ?: "") }
    var description by remember { mutableStateOf(event?.description ?: "") }
    var calendarId by remember { mutableLongStateOf(event?.calendarId ?: calendars.firstOrNull { it.isDefault }?.id ?: 1L) }

    var startDate by remember { mutableStateOf(if (event != null) LocalDate.ofEpochDay(event.startEpochDay) else LocalDate.now()) }
    var spanDays by remember { mutableIntStateOf(event?.spanDays ?: 1) }

    var startMin by remember { mutableIntStateOf(event?.startMinuteOfDay ?: 540) }
    var endMin by remember { mutableIntStateOf(event?.endMinuteOfDay ?: 600) }
    var isAllDay by remember { mutableStateOf(event?.isAllDay ?: false) }

    var recurrence by remember { mutableStateOf(event?.recurrence ?: "NONE") }
    var recurrenceInterval by remember { mutableIntStateOf(event?.recurrenceInterval ?: 1) }
    var recurrenceEndType by remember { mutableStateOf(event?.recurrenceEndType ?: "NEVER") }
    var recurrenceEndCount by remember { mutableIntStateOf(event?.recurrenceEndCount ?: 1) }
    var recurrenceEndEpochDay by remember { mutableStateOf(event?.recurrenceEndEpochDay ?: LocalDate.now().plusMonths(1).toEpochDay()) }

    var priority by remember { mutableStateOf(event?.energyLevel ?: "MODERATE") }
    var state by remember { mutableStateOf(event?.state ?: "ACTIVE") }
    var reminderMinutes by remember { mutableIntStateOf(event?.reminderMinutes ?: EventEntity.REMINDER_INHERIT) }

    var showRecurrenceEditor by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showReminderMenu by remember { mutableStateOf(false) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    val reminderOptions = listOf(
        EventEntity.REMINDER_INHERIT to stringResource(R.string.reminder_calendar_default),
        EventEntity.REMINDER_NONE to stringResource(R.string.reminder_none),
        0 to stringResource(R.string.reminder_at_time),
        5 to stringResource(R.string.reminder_minutes_before, 5),
        10 to stringResource(R.string.reminder_minutes_before, 10),
        15 to stringResource(R.string.reminder_minutes_before, 15),
        30 to stringResource(R.string.reminder_minutes_before, 30),
        60 to stringResource(R.string.reminder_minutes_before, 60)
    )
    val reminderLabel = reminderOptions.firstOrNull { it.first == reminderMinutes }?.second
        ?: stringResource(R.string.reminder_calendar_default)
    val titleRequired = stringResource(R.string.title_required)
    val minDuration = stringResource(R.string.min_duration)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (event == null || event.id == 0L) stringResource(R.string.new_event)
                else stringResource(R.string.edit_event),
                style = MaterialTheme.typography.headlineSmall,
                color = CyzerColors.TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Calendar picker
                SectionLabel(stringResource(R.string.calendar_label))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    calendars.forEach { cal ->
                        val desc = stringResource(R.string.calendar_color_desc, cal.name)
                        val selectedCal = calendarId == cal.id
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(cal.colorHex).copy(alpha = 0.22f))
                                .border(
                                    width = if (selectedCal) 2.dp else 1.dp,
                                    color = if (selectedCal) Color(cal.colorHex) else CyzerColors.Outline,
                                    shape = CircleShape
                                )
                                .semantics { contentDescription = desc }
                                .clickable(role = Role.Button) { calendarId = cal.id },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(cal.colorHex))
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = {
                        Text(
                            stringResource(R.string.title_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    colors = cyzerFieldColors(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = CyzerColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        stringResource(R.string.all_day),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyzerColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isAllDay,
                        onCheckedChange = {
                            isAllDay = it
                            if (!it) spanDays = 1
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = AccentGreen,
                            uncheckedThumbColor = CyzerColors.TextMuted,
                            uncheckedTrackColor = CyzerColors.SurfaceHighlight,
                            uncheckedBorderColor = CyzerColors.Outline
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        stringResource(R.string.date_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = CyzerColors.TextSecondary,
                        modifier = Modifier.width(72.dp)
                    )
                    val pickDateLabel = stringResource(R.string.pick_date)
                    val dateLabel = startDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .semantics { contentDescription = "$dateLabel. $pickDateLabel" },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CyzerColors.OutlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CyzerColors.Surface,
                            contentColor = CyzerColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = pickDateLabel,
                            tint = AccentGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = dateLabel,
                            color = CyzerColors.TextPrimary,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                if (isAllDay) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            stringResource(R.string.span_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = CyzerColors.TextSecondary,
                            maxLines = 1, softWrap = false,
                            modifier = Modifier.width(72.dp)
                        )
                        TextButton(
                            onClick = { if (spanDays > 1) spanDays-- },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) { Text("−", color = AccentGreen, fontSize = 18.sp) }
                        val dayWord = if (spanDays == 1) stringResource(R.string.day_singular)
                        else stringResource(R.string.day_plural)
                        Text(
                            "$spanDays $dayWord",
                            color = CyzerColors.TextPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { spanDays++ },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) { Text("+", color = AccentGreen, fontSize = 18.sp) }
                    }
                }

                if (!isAllDay) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        TimeChip(
                            label = stringResource(R.string.start),
                            minutes = startMin,
                            onClick = { showStartPicker = true },
                            modifier = Modifier.weight(1f)
                        )
                        Text("→", color = CyzerColors.TextMuted, fontSize = 15.sp, modifier = Modifier.padding(bottom = 16.dp))
                        TimeChip(
                            label = stringResource(R.string.end),
                            minutes = endMin,
                            onClick = { showEndPicker = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Reminder lead time
                SectionLabel(stringResource(R.string.reminder_label))
                Box {
                    OutlinedButton(
                        onClick = { showReminderMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CyzerColors.OutlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CyzerColors.Surface,
                            contentColor = AccentGreen
                        )
                    ) {
                        Text(
                            reminderLabel,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    DropdownMenu(
                        expanded = showReminderMenu,
                        onDismissRequest = { showReminderMenu = false },
                        modifier = Modifier.background(CyzerColors.SurfaceElevated)
                    ) {
                        reminderOptions.forEach { (value, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CyzerColors.TextPrimary
                                    )
                                },
                                onClick = {
                                    reminderMinutes = value
                                    showReminderMenu = false
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                        }
                    }
                }

                // Recurrence summary
                val tempEntity = EventEntity(
                    title = "", startEpochDay = startDate.toEpochDay(),
                    recurrence = recurrence, recurrenceInterval = recurrenceInterval,
                    recurrenceEndType = recurrenceEndType, recurrenceEndCount = recurrenceEndCount,
                    recurrenceEndEpochDay = recurrenceEndEpochDay
                )
                SectionLabel(stringResource(R.string.recurrence_label))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CyzerColors.Surface)
                        .border(1.dp, CyzerColors.OutlineStrong, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { showRecurrenceEditor = !showRecurrenceEditor }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = recurrenceDescription(tempEntity, isEnglish),
                        color = AccentGreen,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showRecurrenceEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = CyzerColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showRecurrenceEditor,
                    enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(100)) + shrinkVertically(tween(140))
                ) {
                    RecurrenceSubEditor(
                        recurrence, { recurrence = it },
                        recurrenceInterval, { recurrenceInterval = it },
                        recurrenceEndType, { recurrenceEndType = it },
                        recurrenceEndCount, { recurrenceEndCount = it },
                        recurrenceEndEpochDay, { recurrenceEndEpochDay = it },
                        isEnglish
                    )
                }

                SectionLabel(stringResource(R.string.priority_label))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("PEAK", "MODERATE", "LOW").forEach { level ->
                        val selected = priority == level
                        val levelLabel = when (level) {
                            "PEAK" -> stringResource(R.string.priority_high)
                            "MODERATE" -> stringResource(R.string.priority_medium)
                            "LOW" -> stringResource(R.string.priority_low)
                            else -> level
                        }
                        val levelColor = when (level) {
                            "PEAK" -> CyzerColors.Danger
                            "MODERATE" -> CyzerColors.Warning
                            else -> CyzerColors.Accent
                        }
                        val pillShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 46.dp)
                                .clip(pillShape)
                                .background(
                                    if (selected) levelColor.copy(alpha = 0.16f) else CyzerColors.Surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) levelColor.copy(alpha = 0.6f) else CyzerColors.Outline,
                                    pillShape
                                )
                                .clickable(role = Role.Button) { priority = level }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                levelLabel,
                                color = if (selected) levelColor else CyzerColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        stringResource(R.string.active),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state == "ACTIVE") AccentGreen else CyzerColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state == "ACTIVE",
                        onCheckedChange = { state = if (it) "ACTIVE" else "DRAFT" },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = AccentGreen,
                            uncheckedThumbColor = CyzerColors.TextMuted,
                            uncheckedTrackColor = CyzerColors.SurfaceHighlight,
                            uncheckedBorderColor = CyzerColors.Outline
                        )
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = {
                        Text(
                            stringResource(R.string.notes_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    colors = cyzerFieldColors(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = CyzerColors.TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp)
                )

                (externalError ?: errorMessage)?.let {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyzerColors.DangerSoft)
                            .border(1.dp, CyzerColors.Danger.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = it,
                            color = CyzerColors.Danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = titleRequired
                        return@Button
                    }
                    if (!isAllDay && endMin < startMin + 15) {
                        errorMessage = minDuration
                        return@Button
                    }

                    val safeSpanDays = if (isAllDay) spanDays else 1

                    val finalEvent = (event ?: EventEntity(title = title, startEpochDay = startDate.toEpochDay())).copy(
                        title = title,
                        description = description,
                        calendarId = calendarId,
                        startEpochDay = startDate.toEpochDay(),
                        spanDays = safeSpanDays,
                        startMinuteOfDay = startMin,
                        endMinuteOfDay = endMin,
                        isAllDay = isAllDay,
                        recurrence = recurrence,
                        recurrenceInterval = recurrenceInterval,
                        recurrenceEndType = recurrenceEndType,
                        recurrenceEndCount = recurrenceEndCount,
                        recurrenceEndEpochDay = recurrenceEndEpochDay,
                        energyLevel = priority,
                        state = state,
                        reminderMinutes = reminderMinutes
                    )
                    onSave(finalEvent)
                },
                modifier = Modifier.heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentGreen,
                    contentColor = Color.Black
                )
            ) {
                Text(
                    stringResource(R.string.save),
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            Row {
                if (event != null && event.id != 0L) {
                    TextButton(
                        onClick = { onDelete(event) },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            stringResource(R.string.delete),
                            color = AccentDanger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(
                        stringResource(R.string.cancel),
                        color = CyzerColors.TextSecondary
                    )
                }
            }
        },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )

    if (showStartPicker) {
        TimeDialWrapper(
            initialMinutes = startMin,
            title = stringResource(R.string.start_time),
            onConfirm = { newMin ->
                startMin = newMin
                if (endMin < startMin + 15) endMin = (startMin + 15).coerceAtMost(1439)
                showStartPicker = false
            },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        TimeDialWrapper(
            initialMinutes = endMin,
            title = stringResource(R.string.end_time),
            onConfirm = { newMin ->
                endMin = newMin.coerceAtLeast(startMin + 15).coerceAtMost(1439)
                showEndPicker = false
            },
            onDismiss = { showEndPicker = false }
        )
    }
    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        startDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.ok), color = AccentGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState, title = {
                Text(
                    stringResource(R.string.date_picker_title),
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                )
            })
        }
    }
}

@Composable
private fun TimeChip(label: String, minutes: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = CyzerColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CyzerColors.Surface)
                .border(1.dp, CyzerColors.OutlineStrong, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { onClick() }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60),
                color = CyzerColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialWrapper(
    initialMinutes: Int,
    title: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(R.string.ok), color = AccentGreen, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
            }
        },
        title = {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = CyzerColors.TextPrimary
            )
        },
        text = { TimePicker(state = state) },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = CyzerColors.TextMuted,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun cyzerFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AccentGreen,
    unfocusedBorderColor = CyzerColors.OutlineStrong,
    focusedTextColor = CyzerColors.TextPrimary,
    unfocusedTextColor = CyzerColors.TextPrimary,
    cursorColor = AccentGreen,
    focusedContainerColor = CyzerColors.Surface,
    unfocusedContainerColor = CyzerColors.Surface
)

@Composable
fun RecurrenceSubEditor(
    freq: String, onFreq: (String) -> Unit,
    interval: Int, onInterval: (Int) -> Unit,
    endType: String, onEndType: (String) -> Unit,
    endCount: Int, onEndCount: (Int) -> Unit,
    untilDay: Long, onUntil: (Long) -> Unit,
    isEn: Boolean
) {
    val frequencies = listOf(
        "NONE" to stringResource(R.string.frequency_none),
        "DAILY" to stringResource(R.string.frequency_daily),
        "WEEKLY" to stringResource(R.string.frequency_weekly),
        "MONTHLY" to stringResource(R.string.frequency_monthly),
        "YEARLY" to stringResource(R.string.frequency_yearly)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CyzerColors.Surface)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            stringResource(R.string.frequency_label),
            style = MaterialTheme.typography.labelMedium,
            color = CyzerColors.TextMuted,
            fontWeight = FontWeight.SemiBold
        )
        frequencies.forEach { (value, label) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.RadioButton) { onFreq(value) }
            ) {
                RadioButton(
                    selected = freq == value,
                    onClick = { onFreq(value) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentGreen,
                        unselectedColor = CyzerColors.TextMuted
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    label,
                    color = if (freq == value) CyzerColors.TextPrimary else CyzerColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (freq != "NONE") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(
                    stringResource(R.string.every_label),
                    color = CyzerColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(64.dp)
                )
                TextButton(
                    onClick = { if (interval > 1) onInterval(interval - 1) },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("−", color = AccentGreen, fontSize = 16.sp) }
                Text(
                    "$interval",
                    color = CyzerColors.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = { onInterval(interval + 1) },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) { Text("+", color = AccentGreen, fontSize = 16.sp) }
            }

            Text(
                stringResource(R.string.ends_label),
                style = MaterialTheme.typography.labelMedium,
                color = CyzerColors.TextMuted,
                fontWeight = FontWeight.SemiBold
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("NEVER", "COUNT", "UNTIL").forEach { t ->
                    val selected = endType == t
                    val typeLabel = when (t) {
                        "NEVER" -> stringResource(R.string.ends_never)
                        "COUNT" -> stringResource(R.string.ends_count)
                        "UNTIL" -> stringResource(R.string.ends_until)
                        else -> t
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.RadioButton) { onEndType(t) }
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onEndType(t) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = AccentGreen,
                                unselectedColor = CyzerColors.TextMuted
                            )
                        )
                        Text(
                            typeLabel,
                            color = if (selected) CyzerColors.TextPrimary else CyzerColors.TextSecondary,
                            fontSize = 11.5.sp
                        )

                        if (t == "COUNT" && selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { if (endCount > 1) onEndCount(endCount - 1) }) {
                                Text("−", color = AccentGreen, fontSize = 15.sp)
                            }
                            Text(
                                "$endCount",
                                color = CyzerColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            TextButton(onClick = { onEndCount(endCount + 1) }) {
                                Text("+", color = AccentGreen, fontSize = 15.sp)
                            }
                        }
                        if (t == "UNTIL" && selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            val d = LocalDate.ofEpochDay(untilDay)
                            TextButton(onClick = { onUntil(d.minusMonths(1).toEpochDay()) }) {
                                Text("‹", color = AccentGreen, fontSize = 15.sp)
                            }
                            Text(
                                d.format(DateTimeFormatter.ISO_LOCAL_DATE),
                                color = CyzerColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            TextButton(onClick = { onUntil(d.plusMonths(1).toEpochDay()) }) {
                                Text("›", color = AccentGreen, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
