package com.cyzer.cyzercalendar.ui.screens.calendar

import android.app.Application
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.io.*
import com.cyzer.cyzercalendar.data.local.db.CyzerCalendarDatabase
import com.cyzer.cyzercalendar.data.local.entity.CalendarEntity
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.local.entity.HolidayEntity
import com.cyzer.cyzercalendar.data.recurrence.EventOccurrence
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import com.cyzer.cyzercalendar.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil

fun shiftedPeriodDate(date: LocalDate, mode: CalendarMode, step: Int): LocalDate = when (mode) {
    CalendarMode.MONTH -> date.plusMonths(step.toLong())
    CalendarMode.WEEK -> date.plusWeeks(step.toLong())
    CalendarMode.DAY -> date.plusDays(step.toLong())
    CalendarMode.LIST -> date
}

/** Offset (0..6) of [date] from the start of its grid week, given a configurable [weekStart]. */
fun weekOffsetOf(date: LocalDate, weekStart: DayOfWeek): Int =
    (date.dayOfWeek.value - weekStart.value + 7) % 7

/** Short weekday labels ordered starting at [weekStart], sourced from localized string resources. */
@Composable
fun orderedWeekdayLabels(weekStart: DayOfWeek, isEn: Boolean): List<String> {
    // Sunday-indexed labels; the in-app locale is applied by the localized CompositionLocal.
    val base = listOf(
        stringResource(R.string.weekday_short_sun),
        stringResource(R.string.weekday_short_mon),
        stringResource(R.string.weekday_short_tue),
        stringResource(R.string.weekday_short_wed),
        stringResource(R.string.weekday_short_thu),
        stringResource(R.string.weekday_short_fri),
        stringResource(R.string.weekday_short_sat)
    )
    val startIdx = weekStart.value % 7 // SUNDAY(7)->0, MONDAY(1)->1, SATURDAY(6)->6
    return (0..6).map { base[(startIdx + it) % 7] }
}

private val android.content.Context.dataStore by preferencesDataStore(name = "calendar_prefs")

data class DayInfo(
    val dayNumber: Int,
    val date: LocalDate,
    val events: List<EventOccurrence> = emptyList(),
    val holidays: List<HolidayEntity> = emptyList(),
    val densityWeight: Float = 0f
)

class CalendarViewModel(application: Application) : AndroidViewModel(application) {
    private val db = CyzerCalendarDatabase.getInstance(application)
    private val dao = db.calendarDao()

    private val dataStore = application.dataStore
    private val app: Application = application
    private val LOCALE_KEY = booleanPreferencesKey("is_locale_english")
    private val AUTO_RELOCK_KEY = booleanPreferencesKey("auto_relock_enabled")

    // Initialise from the device locale: Portuguese devices start in pt-BR, everything else in EN.
    private val deviceDefaultEnglish: Boolean =
        Locale.getDefault().language.lowercase(Locale.ROOT) != "pt"

    val mode = MutableStateFlow(CalendarMode.MONTH)
    val focusedDate = MutableStateFlow(LocalDate.now())

    val isLocaleEnglish: StateFlow<Boolean> = dataStore.data
        .map { it[LOCALE_KEY] ?: deviceDefaultEnglish }
        .stateIn(viewModelScope, SharingStarted.Eagerly, deviceDefaultEnglish)

    fun toggleLocale() {
        viewModelScope.launch {
            dataStore.edit { it[LOCALE_KEY] = !(it[LOCALE_KEY] ?: deviceDefaultEnglish) }
        }
    }

    /** Relock the app when it leaves the foreground (configurable in Settings). */
    val autoRelockEnabled: StateFlow<Boolean> = dataStore.data
        .map { it[AUTO_RELOCK_KEY] ?: true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setAutoRelockEnabled(enabled: Boolean) {
        viewModelScope.launch { dataStore.edit { it[AUTO_RELOCK_KEY] = enabled } }
    }

    private var lastKnownToday: LocalDate = LocalDate.now()

    /** Refreshes time-sensitive state after ON_RESUME and refreshes the grid across a date rollover. */
    fun onResume() {
        val today = LocalDate.now()
        if (today != lastKnownToday) {
            lastKnownToday = today
            if (focusedDate.value == selectedDate.value || selectedDate.value == null) {
                focusedDate.value = today
            }
            viewModelScope.launch {
                _allHolidays.value = withContext(Dispatchers.IO) { dao.getAllHolidays() }
            }
        }
    }

    private val WEEK_START_KEY = stringPreferencesKey("week_start_day")

    /** Global preference: which weekday grid views (Month/Week/Mini-calendar) start on. */
    val weekStartDay: StateFlow<DayOfWeek> = dataStore.data
        .map { prefs -> runCatching { DayOfWeek.valueOf(prefs[WEEK_START_KEY] ?: "SUNDAY") }.getOrDefault(DayOfWeek.SUNDAY) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, DayOfWeek.SUNDAY)

    fun setWeekStartDay(day: DayOfWeek) {
        viewModelScope.launch {
            dataStore.edit { it[WEEK_START_KEY] = day.name }
        }
    }

    val searchQuery = MutableStateFlow("")
    val selectedDate = MutableStateFlow<LocalDate?>(null)
    
    val showHolidays = MutableStateFlow(true)

    private val _allHolidays = MutableStateFlow<List<HolidayEntity>>(emptyList())
    val calendars = dao.getCalendars().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val calendarColors: StateFlow<Map<Long, Long>> = calendars.map { list ->
        list.associate { it.id to it.colorHex }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val visibleCalendarIds: StateFlow<Set<Long>> = calendars.map { list ->
        // Until calendars load (and on installs whose calendars table was never seeded) treat
        // the default calendar as visible so events are not silently filtered out of every view.
        resolveVisibleCalendarIds(list)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, setOf(DEFAULT_CALENDAR_ID))

    val allMasterEvents = dao.getAllEvents().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val allActiveEvents = dao.getEventsByState("ACTIVE")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * The month grid is expanded and bucketed once per input change on a background dispatcher.
     * Both the month grid and the "Visão Mensal" list consume this single cached model.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val monthGrid: StateFlow<MonthGrid> = combine(
        focusedDate, _allHolidays, allActiveEvents, visibleCalendarIds, showHolidays, weekStartDay
    ) { args ->
        val date = args[0] as LocalDate
        @Suppress("UNCHECKED_CAST") val holidaysList = args[1] as List<HolidayEntity>
        @Suppress("UNCHECKED_CAST") val eventsList = args[2] as List<EventEntity>
        @Suppress("UNCHECKED_CAST") val visibleIds = args[3] as Set<Long>
        val showHols = args[4] as Boolean
        val weekStart = args[5] as DayOfWeek
        OccurrenceIndex.buildMonthGrid(eventsList, date, weekStart, holidaysList, showHols, visibleIds)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthGrid.Empty)

    /** Legacy DayInfo grid derived from the same cached month bucket (used by selected-day APIs). */
    val days: StateFlow<List<DayInfo?>> = monthGrid
        .map { it.toDayInfoGrid() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dayOccurrences: StateFlow<List<EventOccurrence>> = combine(focusedDate, allActiveEvents, visibleCalendarIds) { date, events, visibleIds ->
        RecurrenceEngine.expand(events, date, date).filter { it.event.calendarId in visibleIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthLabel: StateFlow<String> = combine(focusedDate, isLocaleEnglish) { date, isEn ->
        val res = localizedResources(isEn)
        res.getString(R.string.month_year_label, res.getString(monthRes(date.monthValue)), date.year)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private fun localizedResources(isEn: Boolean): android.content.res.Resources {
        val configuration = Configuration(app.resources.configuration)
        configuration.setLocale(if (isEn) Locale.ENGLISH else Locale("pt", "BR"))
        return app.createConfigurationContext(configuration).resources
    }

    val selectedDayInfo: StateFlow<DayInfo?> = combine(selectedDate, monthGrid) { date, grid ->
        if (date == null) null else grid.cellFor(date)?.toDayInfo()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** "Visão Mensal" entries, filtered in-memory from the cached month bucket. */
    val filteredMonthEvents: StateFlow<List<EventOccurrence>> = combine(monthGrid, searchQuery) { grid, query ->
        if (query.isBlank()) {
            grid.monthOccurrences
        } else {
            grid.monthOccurrences.filter {
                it.event.title.contains(query, ignoreCase = true) ||
                    it.event.description.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // Repair installs whose calendars table is empty (see ensureDefaultCalendar).
                runCatching { dao.ensureDefaultCalendar() }
                _allHolidays.value = dao.getAllHolidays()
            }

            // Task M: Broaden cleanup to repair contradictory (span+timed) ghosts
            withContext(Dispatchers.IO) {
                runCatching {
                    val all = dao.getAllEvents().first()
                    val bad = all.filter { ev ->
                        // degenerate duration
                        (!ev.isAllDay && ev.endMinuteOfDay <= ev.startMinuteOfDay) ||
                        // contradictory: multi-day span on a timed (non-all-day) event
                        (!ev.isAllDay && ev.spanDays > 1)
                    }
                    bad.forEach { ev ->
                        if (!ev.isAllDay && ev.spanDays > 1 && ev.endMinuteOfDay > ev.startMinuteOfDay) {
                            dao.updateEvent(ev.copy(spanDays = 1))   // collapse to a single-day timed event
                        } else {
                            dao.deleteEvent(ev)
                        }
                    }
                }
            }
        }
    }

    fun jumpToToday() {
        focusedDate.value = LocalDate.now()
        selectedDate.value = LocalDate.now()
    }

    /** Shared by the prev/next buttons and horizontal grid swipes. */
    fun navigatePeriod(step: Int) {
        if (step == 0) return
        val currentMode = mode.value
        if (currentMode == CalendarMode.LIST) return
        focusedDate.value = shiftedPeriodDate(focusedDate.value, currentMode, step)
        if (currentMode == CalendarMode.MONTH) selectedDate.value = null
    }

    fun previousPeriod() = navigatePeriod(-1)

    fun nextPeriod() = navigatePeriod(1)

    fun previousMonth() = navigatePeriod(-1)

    fun nextMonth() = navigatePeriod(1)

    // --- Write operations ---------------------------------------------------------------
    // These are suspend functions that return Result so dialogs/actions can keep the UI open and
    // surface a concrete failure instead of dismissing optimistically. Each successful mutation
    // also reconciles reminder alarms idempotently.

    suspend fun createEvent(event: EventEntity): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val id = dao.insertEvent(event)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
            id
        }
    }

    suspend fun createEvents(events: List<EventEntity>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            events.forEach { dao.insertEvent(it) }
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun updateEvent(event: EventEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.updateEvent(event)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun deleteEvent(event: EventEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteEvent(event)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun batchArchive(ids: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.setStateForIds(ids, "ARCHIVED")
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun batchDelete(ids: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteByIds(ids)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun toggleCalendarVisibility(calendar: CalendarEntity): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.updateCalendar(calendar.copy(isVisible = !calendar.isVisible))
                runCatching { ReminderScheduler.reconcile(app) }
                Unit
            }
        }

    suspend fun createCalendar(name: String, colorHex: Long, reminderMinutes: Int = 10): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                dao.insertCalendar(
                    CalendarEntity(name = name, colorHex = colorHex, reminderMinutes = reminderMinutes)
                )
            }
        }

    suspend fun updateCalendar(calendar: CalendarEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.updateCalendar(calendar)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun deleteCalendar(calendar: CalendarEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            dao.deleteCalendarAndReassignEvents(calendar)
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    suspend fun exportData(passphrase: CharArray): String {
        val backup = BackupDto(
            calendars = calendars.value.map {
                CalendarDto(it.id, it.name, it.colorHex, it.isVisible, it.isDefault, it.reminderMinutes)
            },
            events = allMasterEvents.value.map { ev ->
                EventDto(
                    ev.title, ev.description, ev.startEpochDay, ev.startMinuteOfDay,
                    ev.endMinuteOfDay, ev.isAllDay, ev.spanDays, ev.recurrence,
                    ev.recurrenceInterval, ev.recurrenceEndType, ev.recurrenceEndCount,
                    ev.recurrenceEndEpochDay, ev.calendarId, ev.energyLevel, ev.state,
                    ev.exceptionEpochDays, ev.uuid, ev.reminderMinutes
                )
            }
        )
        return EncryptedBackup.export(backup, passphrase)
    }

    suspend fun importData(encoded: String, passphrase: CharArray, merge: Boolean) {
        val backup = EncryptedBackup.import(encoded, passphrase)
        withContext(Dispatchers.IO) {
            db.withTransaction {
                if (!merge) {
                    dao.deleteByIds(allMasterEvents.value.map { it.id })
                }

                // Map old calendar IDs to new ones if necessary, but here we just upsert
                backup.calendars.forEach {
                    dao.upsertCalendar(
                        CalendarEntity(
                            it.id, it.name, it.colorHex, it.isVisible, it.isDefault,
                            it.reminderMinutes
                        )
                    )
                }

                backup.events.forEach { dto ->
                    val existing = dao.getEventByUuid(dto.uuid)
                    val ev = EventEntity(
                        id = existing?.id ?: 0L,
                        title = dto.title, description = dto.description,
                        startEpochDay = dto.startEpochDay, startMinuteOfDay = dto.startMinuteOfDay,
                        endMinuteOfDay = dto.endMinuteOfDay, isAllDay = dto.isAllDay,
                        spanDays = dto.spanDays, recurrence = dto.recurrence,
                        recurrenceInterval = dto.recurrenceInterval, recurrenceEndType = dto.recurrenceEndType,
                        recurrenceEndCount = dto.recurrenceEndCount, recurrenceEndEpochDay = dto.recurrenceEndEpochDay,
                        calendarId = dto.calendarId, energyLevel = dto.energyLevel, state = dto.state,
                        exceptionEpochDays = dto.exceptionEpochDays,
                        uuid = dto.uuid,
                        reminderMinutes = dto.reminderMinutes
                    )
                    if (existing != null) dao.updateEvent(ev) else dao.insertEvent(ev)
                }
            }
            runCatching { ReminderScheduler.reconcile(app) }
            Unit
        }
    }

    internal fun buildDayGrid(
        focused: LocalDate, events: List<EventEntity>, holidays: List<HolidayEntity>,
        visibleIds: Set<Long>, showHols: Boolean, weekStart: DayOfWeek = DayOfWeek.SUNDAY
    ): List<DayInfo?> {
        // Delegate to the same cached index used by the month grid so tests and production UI
        // cannot drift apart.
        return OccurrenceIndex.buildMonthGrid(events, focused, weekStart, holidays, showHols, visibleIds)
            .toDayInfoGrid()
    }

    private fun MonthGrid.toDayInfoGrid(): List<DayInfo?> {
        val firstWeek = weeks.firstOrNull() ?: return emptyList()
        val leading = firstWeek.cells.indexOfFirst { it.inCurrentMonth }.coerceAtLeast(0)
        val currentMonthCells = allCells.filter { it.inCurrentMonth }
        val grid = ArrayList<DayInfo?>(leading + currentMonthCells.size + 6)
        repeat(leading) { grid.add(null) }
        currentMonthCells.forEach { grid.add(it.toDayInfo()) }
        // Dynamic row count: pad only to a full week (5 or 6 rows), never a fixed 42-cell block.
        val targetSize = ceil(grid.size / 7.0).toInt() * 7
        while (grid.size < targetSize) grid.add(null)
        return grid
    }

    private fun MonthCell.toDayInfo(): DayInfo =
        DayInfo(dayNumber, date, occurrences, holidays, densityWeight)
}
