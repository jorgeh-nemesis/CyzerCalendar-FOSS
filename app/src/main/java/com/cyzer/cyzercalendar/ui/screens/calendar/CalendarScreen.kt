package com.cyzer.cyzercalendar.ui.screens.calendar

import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.ui.components.CyzerCalendarHeader
import com.cyzer.cyzercalendar.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    onOpenDrawer: () -> Unit,
    viewModel: CalendarViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val swipeState = rememberPeriodSwipeState()

    val mode by viewModel.mode.collectAsState()
    val focusedDate by viewModel.focusedDate.collectAsState()
    val allActiveEvents by viewModel.allActiveEvents.collectAsState()
    val allMasterEvents by viewModel.allMasterEvents.collectAsState()
    val monthGrid by viewModel.monthGrid.collectAsState()
    val dayOccurrences by viewModel.dayOccurrences.collectAsState()
    val calendarColors by viewModel.calendarColors.collectAsState()
    val calendars by viewModel.calendars.collectAsState()
    val monthLabel by viewModel.monthLabel.collectAsState()
    val filteredEvents by viewModel.filteredMonthEvents.collectAsState()
    val isEn by viewModel.isLocaleEnglish.collectAsState()
    val searchStr by viewModel.searchQuery.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val weekStartDay by viewModel.weekStartDay.collectAsState()
    val hazeState = rememberHazeState()

    // Changes once the content of the new period is ready, so slides never reveal stale content.
    val periodKey: Any = if (mode == CalendarMode.MONTH) monthGrid else focusedDate

    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var selectedOccurrenceDate by remember { mutableStateOf<LocalDate?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var showScopeDialog by remember { mutableStateOf(false) }
    var pendingMove by remember { mutableStateOf<Triple<EventOccurrence, LocalDate, Int>?>(null) }
    var pendingResize by remember { mutableStateOf<Pair<EventOccurrence, Int>?>(null) }
    var pendingUpdateEvent by remember { mutableStateOf<EventEntity?>(null) }
    var pendingDeleteEvent by remember { mutableStateOf<EventEntity?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var monthLayout by rememberSaveable { mutableStateOf(MonthLayout.GRID) }
    // Hidden while a batch selection is active so the FAB never covers the action bar.
    var listSelectionActive by remember { mutableStateOf(false) }
    val calendarNames = remember(calendars) { calendars.associate { it.id to it.name } }

    val deletedMessage = stringResource(R.string.event_deleted)
    val deletedManyMessage = stringResource(R.string.events_deleted)
    val undoLabel = stringResource(R.string.undo)
    val noEventsMonth = stringResource(R.string.no_events_month)
    val noEventsMonthHint = stringResource(R.string.no_events_month_hint)
    val createEventLabel = stringResource(R.string.create_event)

    fun reportFailure(t: Throwable) {
        val message = context.getString(R.string.write_failed, t.message ?: "")
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun openNewEvent(date: LocalDate, minute: Int? = null) {
        editingEvent = if (minute != null) {
            EventEntity(
                title = "",
                startEpochDay = date.toEpochDay(),
                startMinuteOfDay = minute,
                endMinuteOfDay = (minute + 60).coerceAtMost(1440)
            )
        } else {
            EventEntity(title = "", startEpochDay = date.toEpochDay())
        }
        selectedOccurrenceDate = date
        dialogError = null
        showDialog = true
    }

    LaunchedEffect(showDialog) {
        if (showDialog) dialogError = null
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = CyzerColors.GlassCardFill,
                                blurRadius = 22.dp,
                                tint = HazeTint(CyzerColors.Background.copy(alpha = 0.4f))
                            )
                        )
                        .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = Color.Transparent,
                    contentColor = CyzerColors.TextPrimary,
                    actionColor = CyzerColors.Accent
                )
            }
        },
        topBar = {
            TopAppBar(
                modifier = Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = CyzerColors.GlassCardFill,
                        blurRadius = 24.dp,
                        tint = HazeTint(CyzerColors.Background.copy(alpha = 0.4f))
                    )
                ),
                title = { CyzerCalendarHeader(fontSize = 19.sp) },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(R.string.open_menu),
                            tint = AccentGreen
                        )
                    }
                },
                actions = {
                    ViewModePill(
                        mode = mode,
                        onSelect = { viewModel.mode.value = it },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            val hideForSelection = mode == CalendarMode.LIST && listSelectionActive
            if (!hideForSelection) {
                FloatingActionButton(
                    onClick = { openNewEvent(selectedDate ?: focusedDate) },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = CyzerColors.Accent,
                    contentColor = Color.Black,
                    modifier = Modifier
                        .size(56.dp)
                        .semantics { contentDescription = createEventLabel },
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 10.dp
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black)
                }
            }
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .hazeSource(hazeState)
        ) {
            if (mode != CalendarMode.LIST) {
                val previousLabel = stringResource(R.string.previous)
                val nextLabel = stringResource(R.string.next)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { swipeState.navigate(-1) { viewModel.previousPeriod() } }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = previousLabel, tint = AccentGreen)
                    }

                    AnimatedContent(
                        targetState = monthLabel,
                        transitionSpec = {
                            // Slide with the swipe: forward moves the label left, back moves it right.
                            val dir = swipeState.direction
                            (fadeIn(tween(170)) + slideInHorizontally(tween(200)) { width -> dir * width / 4 }) togetherWith
                                (fadeOut(tween(100)) + slideOutHorizontally(tween(150)) { width -> -dir * width / 4 })
                        },
                        modifier = Modifier.weight(1f),
                        label = "monthLabel"
                    ) { label ->
                        Text(
                            text = label,
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    IconButton(onClick = { swipeState.navigate(1) { viewModel.nextPeriod() } }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = nextLabel, tint = AccentGreen)
                    }

                    Spacer(modifier = Modifier.width(4.dp))
                    TodayPill(onClick = { viewModel.jumpToToday() })
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (mode) {
                CalendarMode.MONTH -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthLayoutToggle(
                            layout = monthLayout,
                            onLayoutChange = { monthLayout = it },
                            modifier = Modifier.weight(1f)
                        )
                        if (monthLayout == MonthLayout.GRID && selectedDate != null) {
                            IconButton(onClick = {
                                viewModel.focusedDate.value = selectedDate ?: focusedDate
                                viewModel.mode.value = CalendarMode.DAY
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = stringResource(R.string.open_day),
                                    tint = AccentGreen
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    when (monthLayout) {
                        MonthLayout.GRID -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val weekLabels = orderedWeekdayLabels(weekStartDay, isEn)
                                weekLabels.forEach { dayLabel ->
                                    Text(
                                        text = dayLabel,
                                        color = CyzerColors.TextMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.2.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            PeriodSwipeContainer(
                                state = swipeState,
                                periodKey = periodKey,
                                onPrevious = { viewModel.previousPeriod() },
                                onNext = { viewModel.nextPeriod() },
                                modifier = Modifier.weight(1f)
                            ) {
                            MonthGridView(
                                grid = monthGrid,
                                calendarColors = calendarColors,
                                selectedDate = selectedDate,
                                isEnglish = isEn,
                                onDayClick = { date ->
                                    viewModel.selectedDate.value = date
                                    // Selecting an adjacent-month day is also a month jump; selecting
                                    // inside the current month must not rebuild the cached month bucket.
                                    if (date.year != focusedDate.year || date.month != focusedDate.month) {
                                        viewModel.focusedDate.value = date
                                    }
                                },
                                onDayLongClick = { date -> openNewEvent(date) },
                                onEventClick = { occurrence ->
                                    editingEvent = occurrence.event
                                    selectedOccurrenceDate = occurrence.date
                                    showDialog = true
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            }
                        }

                        MonthLayout.OVERVIEW -> {
                            MonthOverviewList(
                                grid = monthGrid,
                                events = filteredEvents,
                                calendarColors = calendarColors,
                                calendarNames = calendarNames,
                                isEnglish = isEn,
                                searchQuery = searchStr,
                                searchExpanded = searchExpanded,
                                onSearchToggle = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) viewModel.searchQuery.value = ""
                                },
                                onSearchQueryChange = { viewModel.searchQuery.value = it },
                                onEventClick = { occurrence ->
                                    editingEvent = occurrence.event
                                    selectedOccurrenceDate = occurrence.date
                                    showDialog = true
                                },
                                onHolidayClick = { date ->
                                    viewModel.selectedDate.value = date
                                    if (date.year != focusedDate.year || date.month != focusedDate.month) {
                                        viewModel.focusedDate.value = date
                                    }
                                    monthLayout = MonthLayout.GRID
                                },
                                onCreateEvent = { openNewEvent(focusedDate) },
                                swipeState = swipeState,
                                periodKey = periodKey,
                                onSwipePrevious = { viewModel.previousPeriod() },
                                onSwipeNext = { viewModel.nextPeriod() },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                CalendarMode.WEEK -> {
                    PeriodSwipeContainer(
                        state = swipeState,
                        periodKey = periodKey,
                        onPrevious = { viewModel.previousPeriod() },
                        onNext = { viewModel.nextPeriod() },
                        modifier = Modifier
                            .fillMaxSize()
                            .cyzerGlass(RoundedCornerShape(20.dp), CyzerColors.GlassCardFill)
                    ) {
                        WeekTimelineView(
                            focusedDate = focusedDate,
                            events = allActiveEvents,
                            calendarColors = calendarColors,
                            weekStartDay = weekStartDay,
                            onSlotTap = { date, min -> openNewEvent(date, min) },
                            onEventTap = { occ ->
                                editingEvent = occ.event
                                selectedOccurrenceDate = occ.date
                                showDialog = true
                            },
                            onEventMove = { occ, newDate, newMin ->
                                if (occ.event.recurrence == "NONE") {
                                    scope.launch {
                                        viewModel.updateEvent(
                                            occ.event.copy(
                                                startEpochDay = newDate.toEpochDay(),
                                                startMinuteOfDay = newMin,
                                                endMinuteOfDay = newMin + (occ.event.endMinuteOfDay - occ.event.startMinuteOfDay)
                                            )
                                        ).onFailure(::reportFailure)
                                    }
                                } else {
                                    pendingMove = Triple(occ, newDate, newMin)
                                    showScopeDialog = true
                                }
                            },
                            onEventResize = { occ, newEnd ->
                                if (occ.event.recurrence == "NONE") {
                                    scope.launch {
                                        viewModel.updateEvent(occ.event.copy(endMinuteOfDay = newEnd))
                                            .onFailure(::reportFailure)
                                    }
                                } else {
                                    pendingResize = occ to newEnd
                                    showScopeDialog = true
                                }
                            }
                        )
                    }
                }

                CalendarMode.DAY -> {
                    PeriodSwipeContainer(
                        state = swipeState,
                        periodKey = periodKey,
                        onPrevious = { viewModel.previousPeriod() },
                        onNext = { viewModel.nextPeriod() },
                        modifier = Modifier
                            .fillMaxSize()
                            .cyzerGlass(RoundedCornerShape(20.dp), CyzerColors.GlassCardFill)
                    ) {
                        DayTimelineView(
                            date = focusedDate,
                            occurrences = dayOccurrences,
                            calendarColors = calendarColors,
                            isEnglish = isEn,
                            onSlotTap = { min -> openNewEvent(focusedDate, min) },
                            onEventTap = { occ ->
                                editingEvent = occ.event
                                selectedOccurrenceDate = occ.date
                                showDialog = true
                            },
                            onEventMove = { occ, newMin ->
                                if (occ.event.recurrence == "NONE") {
                                    scope.launch {
                                        viewModel.updateEvent(
                                            occ.event.copy(
                                                startMinuteOfDay = newMin,
                                                endMinuteOfDay = newMin + (occ.event.endMinuteOfDay - occ.event.startMinuteOfDay)
                                            )
                                        ).onFailure(::reportFailure)
                                    }
                                } else {
                                    pendingMove = Triple(occ, occ.date, newMin)
                                    showScopeDialog = true
                                }
                            },
                            onEventResize = { occ, newEnd ->
                                if (occ.event.recurrence == "NONE") {
                                    scope.launch {
                                        viewModel.updateEvent(occ.event.copy(endMinuteOfDay = newEnd))
                                            .onFailure(::reportFailure)
                                    }
                                } else {
                                    pendingResize = occ to newEnd
                                    showScopeDialog = true
                                }
                            }
                        )
                    }
                }

                CalendarMode.LIST -> {
                    EventListView(
                        events = allMasterEvents,
                        calendarColors = calendarColors,
                        onEventClick = {
                            editingEvent = it
                            showDialog = true
                        },
                        onBatchArchive = { ids ->
                            scope.launch { viewModel.batchArchive(ids).onFailure(::reportFailure) }
                        },
                        onBatchDelete = { ids ->
                            val removed = allMasterEvents.filter { it.id in ids }
                            scope.launch {
                                val result = viewModel.batchDelete(ids)
                                if (result.isSuccess) {
                                    val snackbar = snackbarHostState.showSnackbar(
                                        message = deletedManyMessage,
                                        actionLabel = undoLabel
                                    )
                                    if (snackbar == SnackbarResult.ActionPerformed) {
                                        viewModel.createEvents(removed.map { it.copy(id = 0L) })
                                            .onFailure(::reportFailure)
                                    }
                                } else {
                                    reportFailure(result.exceptionOrNull() ?: Exception())
                                }
                            }
                        },
                        onCreateEvent = { openNewEvent(LocalDate.now()) },
                        isEn = isEn,
                        calendarNames = calendarNames,
                        onSelectionActiveChange = { listSelectionActive = it }
                    )
                }
            }
        }
    }

    if (showDialog) {
        EventDialog(
            event = editingEvent,
            onSave = { updated ->
                val isNew = updated.id == 0L
                if (updated.recurrence == "NONE" || (editingEvent != null && editingEvent!!.id == 0L)) {
                    scope.launch {
                        val result = if (isNew) viewModel.createEvent(updated) else viewModel.updateEvent(updated)
                        if (result.isSuccess) {
                            showDialog = false
                            dialogError = null
                        } else {
                            dialogError = context.getString(
                                R.string.write_failed,
                                result.exceptionOrNull()?.message ?: ""
                            )
                        }
                    }
                } else {
                    pendingUpdateEvent = updated
                    showScopeDialog = true
                    showDialog = false
                }
            },
            onDelete = { toDelete ->
                if (toDelete.recurrence == "NONE") {
                    scope.launch {
                        val result = viewModel.deleteEvent(toDelete)
                        if (result.isSuccess) {
                            showDialog = false
                            val snackbar = snackbarHostState.showSnackbar(
                                message = deletedMessage,
                                actionLabel = undoLabel
                            )
                            if (snackbar == SnackbarResult.ActionPerformed) {
                                viewModel.createEvent(toDelete.copy(id = 0L)).onFailure(::reportFailure)
                            }
                        } else {
                            dialogError = context.getString(
                                R.string.write_failed,
                                result.exceptionOrNull()?.message ?: ""
                            )
                        }
                    }
                } else {
                    pendingDeleteEvent = toDelete
                    showScopeDialog = true
                    showDialog = false
                }
            },
            onDismiss = { showDialog = false },
            calendars = calendars,
            isEnglish = isEn,
            externalError = dialogError
        )
    }

    if (showScopeDialog) {
        EditScopeDialog(
            onScopeSelected = { scopeValue ->
                scope.launch {
                    var failure: Throwable? = null
                    var deletedEvent: EventEntity? = null

                    if (pendingMove != null) {
                        val (occ, newDate, newMin) = pendingMove!!
                        val duration = occ.event.endMinuteOfDay - occ.event.startMinuteOfDay
                        if (scopeValue == "ALL") {
                            viewModel.updateEvent(
                                occ.event.copy(
                                    startEpochDay = newDate.toEpochDay(),
                                    startMinuteOfDay = newMin,
                                    endMinuteOfDay = newMin + duration
                                )
                            ).onFailure { failure = it }
                        } else {
                            val newException = if (occ.event.exceptionEpochDays.isBlank())
                                occ.date.toEpochDay().toString()
                            else "${occ.event.exceptionEpochDays},${occ.date.toEpochDay()}"
                            viewModel.updateEvent(occ.event.copy(exceptionEpochDays = newException))
                                .onFailure { failure = it }
                            viewModel.createEvent(
                                occ.event.copy(
                                    id = 0L,
                                    startEpochDay = newDate.toEpochDay(),
                                    startMinuteOfDay = newMin,
                                    endMinuteOfDay = newMin + duration,
                                    recurrence = "NONE"
                                )
                            ).onFailure { failure = it }
                        }
                        pendingMove = null
                    } else if (pendingResize != null) {
                        val (occ, newEnd) = pendingResize!!
                        if (scopeValue == "ALL") {
                            viewModel.updateEvent(occ.event.copy(endMinuteOfDay = newEnd))
                                .onFailure { failure = it }
                        } else {
                            val newException = if (occ.event.exceptionEpochDays.isBlank())
                                occ.date.toEpochDay().toString()
                            else "${occ.event.exceptionEpochDays},${occ.date.toEpochDay()}"
                            viewModel.updateEvent(occ.event.copy(exceptionEpochDays = newException))
                                .onFailure { failure = it }
                            viewModel.createEvent(
                                occ.event.copy(id = 0L, endMinuteOfDay = newEnd, recurrence = "NONE")
                            ).onFailure { failure = it }
                        }
                        pendingResize = null
                    } else if (pendingUpdateEvent != null) {
                        if (scopeValue == "ALL") {
                            viewModel.updateEvent(pendingUpdateEvent!!).onFailure { failure = it }
                        } else {
                            val orig = editingEvent!!
                            val date = LocalDate.ofEpochDay(pendingUpdateEvent!!.startEpochDay)
                            val newException = if (orig.exceptionEpochDays.isBlank())
                                date.toEpochDay().toString()
                            else "${orig.exceptionEpochDays},${date.toEpochDay()}"
                            viewModel.updateEvent(orig.copy(exceptionEpochDays = newException))
                                .onFailure { failure = it }
                            viewModel.createEvent(pendingUpdateEvent!!.copy(id = 0L, recurrence = "NONE"))
                                .onFailure { failure = it }
                        }
                        pendingUpdateEvent = null
                        editingEvent = null
                    } else if (pendingDeleteEvent != null) {
                        val ev = pendingDeleteEvent!!
                        if (scopeValue == "ALL") {
                            val result = viewModel.deleteEvent(ev)
                            result.onFailure { failure = it }
                            if (result.isSuccess) deletedEvent = ev
                        } else {
                            val occDate = selectedOccurrenceDate ?: LocalDate.ofEpochDay(ev.startEpochDay)
                            val newException = if (ev.exceptionEpochDays.isBlank())
                                occDate.toEpochDay().toString()
                            else "${ev.exceptionEpochDays},${occDate.toEpochDay()}"
                            viewModel.updateEvent(ev.copy(exceptionEpochDays = newException))
                                .onFailure { failure = it }
                        }
                        pendingDeleteEvent = null
                        selectedOccurrenceDate = null
                    }

                    showScopeDialog = false
                    if (failure != null) {
                        reportFailure(failure!!)
                    } else if (deletedEvent != null) {
                        val target = deletedEvent!!
                        val snackbar = snackbarHostState.showSnackbar(
                            message = deletedMessage,
                            actionLabel = undoLabel
                        )
                        if (snackbar == SnackbarResult.ActionPerformed) {
                            viewModel.createEvent(target.copy(id = 0L)).onFailure(::reportFailure)
                        }
                    }
                }
            },
            onDismiss = {
                showScopeDialog = false
                pendingMove = null
                pendingResize = null
                pendingUpdateEvent = null
                pendingDeleteEvent = null
            },
            isEnglish = isEn
        )
    }
}

/** Compact rounded view selector in the app bar. */
@Composable
private fun ViewModePill(
    mode: CalendarMode,
    onSelect: (CalendarMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        Triple(CalendarMode.MONTH, Icons.Default.DateRange, R.string.mode_month),
        Triple(CalendarMode.WEEK, Icons.Default.ViewWeek, R.string.mode_week),
        Triple(CalendarMode.DAY, Icons.Default.Today, R.string.mode_day),
        Triple(CalendarMode.LIST, Icons.Default.List, R.string.mode_list)
    )
    val current = options.firstOrNull { it.first == mode } ?: options.first()

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CyzerColors.SurfaceElevated)
                .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
                .clickable(role = Role.Button) { expanded = true }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = current.second,
                contentDescription = null,
                tint = AccentGreen,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(current.third),
                style = MaterialTheme.typography.labelMedium,
                color = CyzerColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = CyzerColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
        GlassDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (optionMode, icon, labelRes) ->
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (optionMode == mode) AccentGreen else CyzerColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CyzerColors.TextPrimary
                            )
                        }
                    },
                    onClick = {
                        onSelect(optionMode)
                        expanded = false
                    },
                    trailingIcon = if (optionMode == mode) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun TodayPill(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.today),
            style = MaterialTheme.typography.labelMedium,
            color = AccentGreen,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
