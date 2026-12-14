package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.ui.components.CyzerCalendarHeader
import com.cyzer.cyzercalendar.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NavigationDrawerContent(
    viewModel: CalendarViewModel,
    onNavigateToSettings: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEn by viewModel.isLocaleEnglish.collectAsState()
    val calendars by viewModel.calendars.collectAsState()
    val showHolidays by viewModel.showHolidays.collectAsState()
    val weekStartDay by viewModel.weekStartDay.collectAsState()
    val focusedDate by viewModel.focusedDate.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()

    var showNewCalendarDialog by remember { mutableStateOf(false) }
    var calendarToEdit by remember { mutableStateOf<CalendarEntity?>(null) }
    var miniCalMonth by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }

    val snackbarHostState = remember { SnackbarHostState() }
    val writeFailed = stringResource(R.string.write_failed)

    fun showError(t: Throwable) {
        scope.launch {
            snackbarHostState.showSnackbar(String.format(writeFailed, t.message ?: ""))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(288.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            CyzerCalendarHeader(
                modifier = Modifier.padding(start = 4.dp, bottom = 18.dp),
                fontSize = 19.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CyzerColors.SurfaceElevated)
                    .border(1.dp, CyzerColors.Outline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                MiniMonthCalendar(
                    displayMonth = miniCalMonth,
                    selectedDate = selectedDate ?: focusedDate,
                    weekStartDay = weekStartDay,
                    isEnglish = isEn,
                    onPrevMonth = { miniCalMonth = miniCalMonth.minusMonths(1) },
                    onNextMonth = { miniCalMonth = miniCalMonth.plusMonths(1) },
                    onDayClick = { date ->
                        viewModel.focusedDate.value = date
                        viewModel.selectedDate.value = date
                        onCloseDrawer()
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.calendars),
                style = MaterialTheme.typography.labelMedium,
                color = CyzerColors.TextMuted,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(calendars) { cal ->
                    val calColor = Color(cal.colorHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                                onClick = {
                                    scope.launch { viewModel.toggleCalendarVisibility(cal).onFailure(::showError) }
                                },
                                onLongClick = { calendarToEdit = cal }
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(calColor)
                                .semantics {
                                    contentDescription = context.getString(R.string.calendar_color_desc, cal.name)
                                }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = cal.name,
                            color = CyzerColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Checkbox(
                            checked = cal.isVisible,
                            onCheckedChange = {
                                scope.launch { viewModel.toggleCalendarVisibility(cal).onFailure(::showError) }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = calColor,
                                uncheckedColor = CyzerColors.OutlineStrong
                            )
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showNewCalendarDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyzerColors.SurfaceHighlight,
                            contentColor = AccentGreen
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.new_calendar),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                item {
                    HorizontalDivider(
                        color = CyzerColors.Outline,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.showHolidays.value = !showHolidays }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = showHolidays,
                            onCheckedChange = { viewModel.showHolidays.value = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = AccentAmber,
                                uncheckedColor = CyzerColors.OutlineStrong
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.holidays_brazil),
                            color = CyzerColors.TextPrimary,
                            fontSize = 14.sp,
                            softWrap = true,
                            maxLines = 2
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { viewModel.toggleLocale() },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isEn) R.string.language_english else R.string.language_portuguese
                        ),
                        color = AccentGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                IconButton(onClick = {
                    onNavigateToSettings()
                    onCloseDrawer()
                }) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.settings_desc),
                        tint = CyzerColors.TextPrimary
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(12.dp),
                containerColor = CyzerColors.SurfaceHighlight,
                contentColor = CyzerColors.TextPrimary
            )
        }
    }

    if (showNewCalendarDialog) {
        CalendarEditDialog(
            isNew = true,
            isEn = isEn,
            onSave = { name, color, reminder ->
                scope.launch {
                    viewModel.createCalendar(name, color, reminder)
                        .onSuccess { showNewCalendarDialog = false }
                        .onFailure(::showError)
                }
            },
            onDismiss = { showNewCalendarDialog = false }
        )
    }

    if (calendarToEdit != null) {
        CalendarEditDialog(
            isNew = false,
            isEn = isEn,
            initialName = calendarToEdit!!.name,
            initialColor = calendarToEdit!!.colorHex,
            initialReminder = calendarToEdit!!.reminderMinutes,
            canDelete = calendarToEdit!!.id != 1L,
            onSave = { name, color, reminder ->
                val updated = calendarToEdit!!.copy(name = name, colorHex = color, reminderMinutes = reminder)
                scope.launch {
                    viewModel.updateCalendar(updated)
                        .onSuccess { calendarToEdit = null }
                        .onFailure(::showError)
                }
            },
            onDelete = {
                val target = calendarToEdit!!
                scope.launch {
                    viewModel.deleteCalendar(target)
                        .onSuccess { calendarToEdit = null }
                        .onFailure(::showError)
                }
            },
            onDismiss = { calendarToEdit = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarEditDialog(
    isNew: Boolean,
    isEn: Boolean,
    initialName: String = "",
    initialColor: Long = DefaultEventColor,
    initialReminder: Int = 10,
    canDelete: Boolean = false,
    onSave: (String, Long, Int) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedColor by remember { mutableStateOf(initialColor) }
    var reminder by remember { mutableIntStateOf(initialReminder) }
    var showReminderMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val presetColors = CalendarPresetColors
    val reminderOptions = listOf(
        -2 to stringResource(R.string.reminder_none),
        0 to stringResource(R.string.reminder_at_time),
        5 to stringResource(R.string.reminder_minutes_before, 5),
        10 to stringResource(R.string.reminder_minutes_before, 10),
        15 to stringResource(R.string.reminder_minutes_before, 15),
        30 to stringResource(R.string.reminder_minutes_before, 30),
        60 to stringResource(R.string.reminder_minutes_before, 60)
    )
    val reminderLabel = reminderOptions.firstOrNull { it.first == reminder }?.second
        ?: stringResource(R.string.reminder_minutes_before, reminder)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isNew) stringResource(R.string.new_calendar_title)
                else stringResource(R.string.edit_calendar_title),
                style = MaterialTheme.typography.headlineSmall,
                color = CyzerColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = {
                        Text(
                            stringResource(R.string.name_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = CyzerColors.OutlineStrong,
                        focusedTextColor = CyzerColors.TextPrimary,
                        unfocusedTextColor = CyzerColors.TextPrimary,
                        cursorColor = AccentGreen,
                        focusedContainerColor = CyzerColors.Surface,
                        unfocusedContainerColor = CyzerColors.Surface
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = CyzerColors.TextPrimary),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                )

                Text(
                    text = stringResource(R.string.color_palette),
                    style = MaterialTheme.typography.labelMedium,
                    color = CyzerColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    presetColors.forEachIndexed { index, colorHex ->
                        val swatchDesc = stringResource(R.string.calendar_color_desc, (index + 1).toString())
                        val isSelected = selectedColor == colorHex
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(colorHex).copy(alpha = if (isSelected) 1f else 0.85f))
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) CyzerColors.TextPrimary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable(role = Role.Button) { selectedColor = colorHex }
                                .semantics { contentDescription = swatchDesc }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.default_reminder),
                    style = MaterialTheme.typography.labelMedium,
                    color = CyzerColors.TextMuted,
                    fontWeight = FontWeight.SemiBold
                )
                Box {
                    OutlinedButton(
                        onClick = { showReminderMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyzerColors.OutlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CyzerColors.Surface,
                            contentColor = AccentGreen
                        )
                    ) {
                        Text(
                            reminderLabel,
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
                                    reminder = value
                                    showReminderMenu = false
                                },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, selectedColor, reminder) },
                enabled = name.isNotBlank(),
                modifier = Modifier.heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentGreen,
                    contentColor = Color.Black
                )
            ) {
                Text(stringResource(R.string.save), color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (!isNew && canDelete && onDelete != null) {
                    TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(stringResource(R.string.delete), color = AccentDanger, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
                }
            }
        },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    stringResource(R.string.delete_calendar_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
            },
            text = {
                Text(
                    stringResource(R.string.delete_calendar_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyzerColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete?.invoke()
                    },
                    modifier = Modifier.heightIn(min = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentDanger,
                        contentColor = Color.Black
                    )
                ) {
                    Text(stringResource(R.string.delete), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(stringResource(R.string.cancel), color = CyzerColors.TextSecondary)
                }
            },
            containerColor = CyzerColors.SurfaceElevated,
            shape = RoundedCornerShape(24.dp)
        )
    }
}
