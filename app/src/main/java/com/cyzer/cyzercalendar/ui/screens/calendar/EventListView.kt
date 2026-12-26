package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.data.local.entity.EventEntity
import com.cyzer.cyzercalendar.data.recurrence.RecurrenceEngine
import com.cyzer.cyzercalendar.ui.theme.*
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import java.time.LocalDate

@Composable
fun EventListView(
    events: List<EventEntity>,
    calendarColors: Map<Long, Long>,
    onEventClick: (EventEntity) -> Unit,
    onBatchArchive: (List<Long>) -> Unit,
    onBatchDelete: (List<Long>) -> Unit,
    onCreateEvent: () -> Unit = {},
    isEn: Boolean = true,
    calendarNames: Map<Long, String> = emptyMap(),
    onSelectionActiveChange: (Boolean) -> Unit = {}
) {
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    val listHazeState = rememberHazeState()
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var filterStates by remember { mutableStateOf(setOf("ACTIVE")) }
    var sortBy by remember { mutableStateOf("CREATION") }

    val selectionActive = selectedIds.isNotEmpty()
    LaunchedEffect(selectionActive) { onSelectionActiveChange(selectionActive) }
    DisposableEffect(Unit) { onDispose { onSelectionActiveChange(false) } }

    val today = LocalDate.now()

    val filtered = remember(events, searchQuery, filterStates, sortBy) {
        events.filter {
            (searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)) &&
                (filterStates.contains(it.state))
        }.sortedWith { a, b ->
            when (sortBy) {
                "CREATION" -> b.id.compareTo(a.id)
                "FREQ" -> a.recurrence.compareTo(b.recurrence)
                "NEXT" -> {
                    val nextA = RecurrenceEngine.expand(listOf(a), today, today.plusYears(1)).firstOrNull()?.date ?: LocalDate.MAX
                    val nextB = RecurrenceEngine.expand(listOf(b), today, today.plusYears(1)).firstOrNull()?.date ?: LocalDate.MAX
                    nextA.compareTo(nextB)
                }
                else -> 0
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = searchExpanded,
                enter = fadeIn(tween(160)) + expandVertically(tween(160)),
                exit = fadeOut(tween(100)) + shrinkVertically(tween(120)),
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            stringResource(R.string.filter_titles_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CyzerColors.TextMuted
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = CyzerColors.TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = CyzerColors.GlassLayerBorder,
                        focusedContainerColor = CyzerColors.GlassLayerFill,
                        unfocusedContainerColor = CyzerColors.GlassLayerFill,
                        cursorColor = AccentGreen
                    )
                )
            }
            if (!searchExpanded) {
                Text(
                    text = stringResource(R.string.events),
                    style = MaterialTheme.typography.titleMedium,
                    color = CyzerColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
            IconButton(
                onClick = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) searchQuery = ""
                }
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = if (searchExpanded) CyzerColors.TextSecondary else AccentGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("ACTIVE", "DRAFT", "ARCHIVED").forEach { s ->
                    val label = when (s) {
                        "ACTIVE" -> stringResource(R.string.state_active)
                        "DRAFT" -> stringResource(R.string.state_draft)
                        "ARCHIVED" -> stringResource(R.string.state_archived)
                        else -> s
                    }
                    val isSelected = filterStates.contains(s)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            filterStates = if (isSelected) filterStates - s else filterStates + s
                        },
                        label = {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CyzerColors.GlassLayerFill,
                            labelColor = CyzerColors.TextSecondary,
                            selectedContainerColor = CyzerColors.AccentSoft,
                            selectedLabelColor = AccentGreen
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = CyzerColors.GlassLayerBorder,
                            selectedBorderColor = CyzerColors.AccentBorder
                        ),
                        modifier = Modifier.heightIn(min = 40.dp)
                    )
                }
            }

            SortMenuPill(
                sortBy = sortBy,
                onSelect = { sortBy = it }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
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
                    stringResource(R.string.no_events_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = CyzerColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    stringResource(R.string.no_events_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyzerColors.TextMuted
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
                        stringResource(R.string.create_event),
                        color = Color.Black,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(listHazeState),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    // Keeps the last row reachable above the FAB / selection bar.
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filtered, key = { it.id }) { ev ->
                        val selected = selectedIds.contains(ev.id)
                        val color = Color(calendarColors[ev.calendarId] ?: DefaultEventColor)
                        val next = remember(ev) {
                            RecurrenceEngine.expand(listOf(ev), today, today.plusYears(1)).firstOrNull()?.date
                        }

                        EventListRow(
                            event = ev,
                            color = color,
                            selected = selected,
                            selectionActive = selectedIds.isNotEmpty(),
                            searchQuery = searchQuery,
                            isEn = isEn,
                            calendarName = calendarNames[ev.calendarId] ?: stringResource(R.string.personal),
                            nextDate = next,
                            onClick = {
                                if (selectedIds.isNotEmpty()) {
                                    selectedIds = if (selected) selectedIds - ev.id else selectedIds + ev.id
                                } else {
                                    onEventClick(ev)
                                }
                            },
                            onSelectClick = { selectedIds = setOf(ev.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedIds.isNotEmpty(),
                    enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .hazeEffect(
                                state = listHazeState,
                                style = HazeStyle(
                                    backgroundColor = CyzerColors.GlassCardFill,
                                    blurRadius = 22.dp,
                                    tint = HazeTint(CyzerColors.Background.copy(alpha = 0.45f))
                                )
                            )
                            .border(1.dp, CyzerColors.GlassLayerBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                Text(
                    stringResource(R.string.selected_count, selectedIds.size),
                    color = CyzerColors.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
                Row {
                    TextButton(
                        onClick = { onBatchArchive(selectedIds.toList()); selectedIds = emptySet() },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            stringResource(R.string.archive),
                            color = AccentAmber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = { onBatchDelete(selectedIds.toList()); selectedIds = emptySet() },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            stringResource(R.string.delete),
                            color = AccentDanger,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = { selectedIds = emptySet() },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            stringResource(R.string.exit_selection),
                            color = CyzerColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
                }
            }
        }
    }
}

@Composable
private fun EventListRow(
    event: EventEntity,
    color: Color,
    selected: Boolean,
    selectionActive: Boolean,
    searchQuery: String,
    isEn: Boolean,
    calendarName: String,
    nextDate: LocalDate?,
    onClick: () -> Unit,
    onSelectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "eventRowScale"
    )
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .cyzerGlass(
                shape,
                if (selected) CyzerColors.GlassCardSelected else CyzerColors.GlassCardFill
            )
            .then(
                if (selected) Modifier.border(1.dp, CyzerColors.AccentBorder, shape)
                else Modifier
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightMatches(event.title, searchQuery),
                color = CyzerColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatrixTag(text = calendarName, color = color)
                Text(
                    recurrenceDescription(event, isEn),
                    color = AccentGreen,
                    fontSize = 10.5.sp,
                    fontFamily = InterFontFamily,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                if (nextDate != null) "${stringResource(R.string.next_event)}: $nextDate"
                else stringResource(R.string.no_upcoming),
                color = CyzerColors.TextMuted,
                fontSize = 10.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
        if (selectionActive) {
            Checkbox(checked = selected, onCheckedChange = null)
        } else {
            IconButton(onClick = onSelectClick) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.select_event),
                    tint = CyzerColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Compact sort selector: shows the current criterion and opens a dropdown with every
 * option, so sorting stays visible instead of being pushed off-screen by the filter chips.
 */
@Composable
private fun SortMenuPill(
    sortBy: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        "CREATION" to R.string.sort_creation,
        "NEXT" to R.string.sort_next,
        "FREQ" to R.string.sort_freq
    )
    val currentRes = options.firstOrNull { it.first == sortBy }?.second ?: R.string.sort_creation
    val currentLabel = stringResource(currentRes)
    val pillShape = RoundedCornerShape(12.dp)

    Box {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .widthIn(max = 170.dp)
                .cyzerGlass(pillShape, CyzerColors.GlassCardFill)
                .clickable(role = Role.Button) { expanded = true }
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${stringResource(R.string.sort_label)}: $currentLabel",
                color = AccentGreen,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = AccentGreen,
                modifier = Modifier.size(18.dp)
            )
        }

        GlassDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, res) ->
                val selected = key == sortBy
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(res),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) AccentGreen else CyzerColors.TextPrimary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = AccentGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        onSelect(key)
                        expanded = false
                    },
                    modifier = Modifier.heightIn(min = 44.dp)
                )
            }
        }
    }
}
