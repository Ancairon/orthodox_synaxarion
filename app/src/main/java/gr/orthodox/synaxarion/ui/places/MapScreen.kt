package gr.orthodox.synaxarion.ui.places

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import gr.orthodox.synaxarion.ui.components.frameColor
import gr.orthodox.synaxarion.ui.components.InnerScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.ui.util.formatShortDate
import gr.orthodox.synaxarion.ui.util.toUtcMillis
import gr.orthodox.synaxarion.ui.util.utcMillisToLocalDate
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A per-saint key for more saints than this would cover the map. */
private const val MAX_KEY_SAINTS = 12

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onBack: () -> Unit,
    /** A place to fly to on opening; the map does not fit the saints over it until the filter changes. */
    initialFocus: MapFocus? = null,
    onOpenEntry: (String) -> Unit,
    viewModel: MapViewModel = hiltViewModel(),
    legend: MapLegendViewModel = hiltViewModel(),
    sharedPlacesModel: SharedPlacesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sharedPlaces by sharedPlacesModel.shared.collectAsStateWithLifecycle()
    val legendVisible by legend.visible.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    // The picked saint stays highlighted after its sheet closes, so the map can be explored (decision 75).
    var highlightId by rememberSaveable { mutableStateOf<String?>(null) }
    var canOpenSelected by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showRangePicker by rememberSaveable { mutableStateOf(false) }
    var mapFocus by remember { mutableStateOf(initialFocus) }
    var holdFocus by rememberSaveable { mutableStateOf(initialFocus != null) }
    var fitAllRequests by remember { mutableIntStateOf(0) }
    var showSaintList by rememberSaveable { mutableStateOf(false) }
    // A saint picked in a shared place's list that the filter does not show: drawn while it stays picked (decision 75).
    var extraId by rememberSaveable { mutableStateOf<String?>(null) }
    val extraSaint = remember(extraId, sharedPlaces) {
        extraId?.let { id -> sharedPlaces.firstNotNullOfOrNull { place -> place.saints.firstOrNull { it.id == id } } }
    }
    val shownSaints = remember(state.saints, extraSaint) {
        if (extraSaint == null || state.saints.any { it.id == extraSaint.id }) state.saints else state.saints + extraSaint
    }
    val selectSaint: (String) -> Unit = { id ->
        scope.launch {
            canOpenSelected = viewModel.existsLocally(id)
            highlightId = id
            selectedId = id
        }
    }
    // A new filter may drop the highlighted saint; nothing to highlight then.
    LaunchedEffect(state.saints) {
        if (!state.loading && highlightId != extraId && state.saints.none { it.id == highlightId }) highlightId = null
    }
    // The added saint leaves the map with its pick: cleared, or another saint picked.
    LaunchedEffect(highlightId) {
        if (extraId != null && extraId != highlightId) extraId = null
    }
    // A new filter means a new set of saints: fit them, whatever place was flown to.
    fun refilter(apply: () -> Unit) {
        holdFocus = false
        extraId = null
        apply()
    }

    Scaffold(
        containerColor = frameColor(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = frameColor()),
                title = {
                    Text(
                        if (state.singleSaint) state.saints.firstOrNull()?.title.orEmpty() else stringResource(R.string.map_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            if (!state.singleSaint) {
                FilterRow(
                    filter = state.filter,
                    onToday = { refilter { viewModel.showDay(LocalDate.now()) } },
                    onDate = { showDatePicker = true },
                    onStep = { days ->
                        (state.filter as? MapFilter.Day)?.let { day -> refilter { viewModel.showDay(day.date.plusDays(days)) } }
                    },
                    onRange = { showRangePicker = true },
                    onAll = { refilter(viewModel::showAll) },
                )
            }
            val panelShown = legendVisible && state.saints.isNotEmpty()
            // Map and legend in the rounded inner screen, above the navigation bar (decision 72).
            InnerScreen(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)) {
            Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SaintsMap(
                    saints = shownSaints,
                    modifier = Modifier.fillMaxSize(),
                    showDates = legendVisible,
                    focus = mapFocus,
                    fitKey = if (holdFocus) null else state.saints,
                    fitAllKey = fitAllRequests.takeIf { it > 0 },
                    selectedId = highlightId,
                    onSaintClick = selectSaint,
                    sharedPlaces = sharedPlaces,
                    onSharedSaintClick = { saint ->
                        if (state.saints.none { it.id == saint.id }) extraId = saint.id
                        selectSaint(saint.id)
                    },
                )
                if (state.saints.isNotEmpty()) {
                    Column(
                        Modifier.align(Alignment.TopStart).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LegendToggleButton(legendVisible, legend::toggle)
                        FilledTonalIconButton(onClick = { fitAllRequests++ }) {
                            Icon(painterResource(R.drawable.ic_zoom_out_map), stringResource(R.string.map_show_all))
                        }
                        if (state.saints.size > 1) {
                            FilledTonalIconButton(onClick = { showSaintList = true }) {
                                Icon(Icons.Filled.Search, stringResource(R.string.map_saints_title))
                            }
                        }
                    }
                }
                shownSaints.firstOrNull { it.id == highlightId }?.let { saint ->
                    HighlightChip(
                        title = saint.title,
                        onOpen = { selectSaint(saint.id) },
                        onClear = {
                            highlightId = null
                            selectedId = null
                        },
                        // Clear of the button column on the left.
                        modifier = Modifier.align(Alignment.TopCenter).padding(start = 64.dp, end = 8.dp, top = 8.dp),
                    )
                }
                if (!state.loading && state.saints.isEmpty()) {
                    Surface(
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                        shape = MaterialTheme.shapes.medium,
                        tonalElevation = 3.dp,
                    ) {
                        Text(stringResource(R.string.map_none_for_filter), Modifier.padding(16.dp))
                    }
                }
            }
            AnimatedVisibility(panelShown, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Surface(tonalElevation = 2.dp) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.saints.size in 2..MAX_KEY_SAINTS) SaintKey(state.saints)
                        MapLegend()
                    }
                }
            }
            }
            }
        }
    }

    selectedId?.let { id ->
        shownSaints.firstOrNull { it.id == id }?.let { saint ->
            SaintPlacesSheet(
                saint = saint,
                onDismiss = { selectedId = null },
                onPlaceClick = { point ->
                    selectedId = null
                    mapFocus = MapFocus(point.lat, point.lon)
                },
                onOpen = if (canOpenSelected) ({ onOpenEntry(id) }) else null,
            )
        }
    }

    if (showSaintList) {
        SaintListSheet(
            title = stringResource(R.string.map_saints_title),
            saints = state.saints,
            searchable = true,
            onDismiss = { showSaintList = false },
            onSaintClick = { saint ->
                showSaintList = false
                selectSaint(saint.id)
            },
        )
    }

    if (showDatePicker) {
        val initial = (state.filter as? MapFilter.Day)?.date ?: LocalDate.now()
        SingleDateDialog(
            initial = initial,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                refilter { viewModel.showDay(it) }
                showDatePicker = false
            },
        )
    }
    if (showRangePicker) {
        RangeDialog(
            onDismiss = { showRangePicker = false },
            onConfirm = { from, to ->
                refilter { viewModel.showRange(from, to) }
                showRangePicker = false
            },
        )
    }
}

/** The highlighted saint: tap to reopen its sheet, × to show every saint alike again (decision 75). */
@Composable
private fun HighlightChip(title: String, onOpen: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    InputChip(
        selected = true,
        onClick = onOpen,
        label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon = {
            IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.Close, stringResource(R.string.map_clear_selection), Modifier.size(18.dp))
            }
        },
        colors = InputChipDefaults.inputChipColors(selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier,
    )
}

@Composable
private fun FilterRow(
    filter: MapFilter,
    onToday: () -> Unit,
    onDate: () -> Unit,
    /** Moves a single-day filter by this many days (decision 75). */
    onStep: (days: Long) -> Unit,
    onRange: () -> Unit,
    onAll: () -> Unit,
) {
    val today = LocalDate.now()
    val isToday = filter is MapFilter.Day && filter.date == today
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(selected = isToday, onClick = onToday, label = { Text(stringResource(R.string.filter_today)) })
        if (filter is MapFilter.Day) DayStep(Icons.AutoMirrored.Filled.KeyboardArrowLeft, R.string.previous_day) { onStep(-1) }
        FilterChip(
            selected = filter is MapFilter.Day && !isToday,
            onClick = onDate,
            label = {
                Text(
                    // The shown day's date, which the arrows step; shorter than the label, so the row fits.
                    if (filter is MapFilter.Day) formatShortDate(filter.date) else stringResource(R.string.filter_date),
                )
            },
        )
        if (filter is MapFilter.Day) DayStep(Icons.AutoMirrored.Filled.KeyboardArrowRight, R.string.next_day) { onStep(1) }
        FilterChip(
            selected = filter is MapFilter.Range,
            onClick = onRange,
            label = {
                Text(
                    if (filter is MapFilter.Range) {
                        "${formatShortDate(filter.start)} – ${formatShortDate(filter.end)}"
                    } else {
                        stringResource(R.string.filter_range)
                    },
                )
            },
        )
        FilterChip(selected = filter is MapFilter.All, onClick = onAll, label = { Text(stringResource(R.string.filter_all)) })
    }
}

/** A compact ‹ or › beside the date chip (decision 75). */
@Composable
private fun DayStep(icon: ImageVector, description: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) { Icon(icon, stringResource(description)) }
}

@OptIn(ExperimentalMaterial3Api::class)
private object SupportedYears : SelectableDates {
    override fun isSelectableYear(year: Int) = year in OrthodoxCalendarCalculator.MIN_YEAR..OrthodoxCalendarCalculator.MAX_YEAR
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleDateDialog(initial: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        yearRange = OrthodoxCalendarCalculator.MIN_YEAR..OrthodoxCalendarCalculator.MAX_YEAR,
        selectableDates = SupportedYears,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { pickerState.selectedDateMillis?.let { onConfirm(utcMillisToLocalDate(it)) } ?: onDismiss() }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDialog(onDismiss: () -> Unit, onConfirm: (LocalDate, LocalDate) -> Unit) {
    val pickerState = rememberDateRangePickerState(
        yearRange = OrthodoxCalendarCalculator.MIN_YEAR..OrthodoxCalendarCalculator.MAX_YEAR,
        selectableDates = SupportedYears,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = pickerState.selectedStartDateMillis != null,
                onClick = {
                    val start = pickerState.selectedStartDateMillis?.let(::utcMillisToLocalDate) ?: return@TextButton
                    val end = pickerState.selectedEndDateMillis?.let(::utcMillisToLocalDate) ?: start
                    onConfirm(start, end)
                },
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DateRangePicker(state = pickerState, modifier = Modifier.weight(1f))
    }
}
