package gr.orthodox.synaxarion.ui.home

import gr.orthodox.synaxarion.ui.places.MapActivity.Companion.withFocus
import gr.orthodox.synaxarion.ui.components.ChipShape
import gr.orthodox.synaxarion.ui.components.frameColor
import gr.orthodox.synaxarion.ui.components.InnerScreen
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Place
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.ui.components.SaintAvatar
import gr.orthodox.synaxarion.ui.places.MapActivity
import gr.orthodox.synaxarion.ui.places.PlacesMapCard
import gr.orthodox.synaxarion.ui.places.SaintPlacesSheet
import gr.orthodox.synaxarion.ui.places.withoutPlacesText
import androidx.compose.ui.platform.LocalContext
import gr.orthodox.synaxarion.ui.util.formatLongDate
import gr.orthodox.synaxarion.ui.util.labelRes
import gr.orthodox.synaxarion.ui.util.toUtcMillis
import gr.orthodox.synaxarion.ui.util.utcMillisToLocalDate
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenEntry: (entryId: String) -> Unit,
    bottomInset: Dp,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var selectedSaintId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNamedays by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = frameColor(),
        topBar = {
            CenterAlignedTopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = frameColor(),
                    scrolledContainerColor = frameColor(),
                ),
                navigationIcon = {
                    IconButton(onClick = viewModel::previousDay, enabled = state.canGoBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_day))
                    }
                },
                title = {
                    DateTitle(date = state.date, onClick = { showDatePicker = true })
                },
                actions = {
                    IconButton(onClick = viewModel::nextDay, enabled = state.canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_day))
                    }
                },
            )
        },
    ) { padding ->
        // The list scrolls inside the rounded inner screen, between the bars (decision 72).
        InnerScreen(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), bottom = bottomInset)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfoChip(
                            label = stringResource(state.season.labelRes()),
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        state.fasting.labelRes()?.let { label ->
                            InfoChip(
                                label = stringResource(label),
                                container = MaterialTheme.colorScheme.tertiaryContainer,
                                content = MaterialTheme.colorScheme.onTertiaryContainer,
                                icon = R.drawable.ic_fasting,
                            )
                        }
                        if (!state.namedays.isEmpty) {
                            NamedaysChip(state.namedays, onClick = { showNamedays = true })
                        }
                        // In the chip row rather than the top bar, so the date keeps its width (decision 49).
                        FilterChip(
                            selected = state.mapVisible,
                            onClick = viewModel::toggleMap,
                            shape = ChipShape,
                            label = { Text(stringResource(R.string.map_chip)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_map), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                        if (!state.isToday) {
                            AssistChip(
                                onClick = viewModel::today,
                                shape = ChipShape,
                                label = { Text(stringResource(R.string.today)) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    labelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                border = null,
                            )
                        }
                    }
                }
                if (state.mapVisible) {
                    item(key = "map") {
                        PlacesMapCard(
                            saints = state.mapSaints,
                            onExpand = { context.startActivity(MapActivity.dayIntent(context, state.date)) },
                            emptyMessage = stringResource(R.string.map_none_for_day),
                            footer = withoutPlacesText(state.withoutPlaces).takeIf { state.mapSaints.isNotEmpty() },
                        )
                    }
                }
                remoteNotice(state, onRetry = viewModel::retry)
                when {
                    state.loading || (state.remote == RemoteStatus.LOADING && state.entries.isEmpty()) -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    state.entries.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.home_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
                        )
                    }
                    else -> items(state.entries, key = { it.entryId }) { entry ->
                        SynaxarionCard(
                            entry = entry,
                            read = entry.entryId in state.readIds,
                            onClick = { onOpenEntry(entry.entryId) },
                            onShowPlaces = if (entry.entryId in state.placeIds) {
                                { selectedSaintId = entry.entryId }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }

    selectedSaintId?.let { id ->
        state.mapSaints.firstOrNull { it.id == id }?.let { saint ->
            SaintPlacesSheet(
                saint = saint,
                onDismiss = { selectedSaintId = null },
                // The card is only a preview: the full map flies to the place (decisions 73–74).
                onPlaceClick = { point ->
                    selectedSaintId = null
                    context.startActivity(MapActivity.dayIntent(context, state.date).withFocus(point.lat, point.lon))
                },
                onOpen = if (state.entries.any { it.entryId == id }) {
                    {
                        selectedSaintId = null
                        onOpenEntry(id)
                    }
                } else {
                    null
                },
            )
        }
    }

    if (showNamedays) {
        NamedaysSheet(state.namedays, onDismiss = { showNamedays = false })
    }

    if (showDatePicker) {
        SynaxarionDatePicker(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                viewModel.selectDate(it)
                showDatePicker = false
            },
        )
    }
}

private fun LazyListScope.remoteNotice(state: HomeUiState, onRetry: () -> Unit) {
    val message = when (state.remote) {
        RemoteStatus.FAILED -> R.string.remote_failed
        RemoteStatus.OTHER_YEAR -> R.string.remote_other_year
        else -> return
    }
    item {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.remote == RemoteStatus.FAILED) {
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
private fun DateTitle(date: LocalDate, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable(onClickLabel = stringResource(R.string.pick_date), onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(
            Icons.Filled.DateRange,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(
            text = formatLongDate(date),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoChip(label: String, container: Color, content: Color, @DrawableRes icon: Int? = null) {
    Surface(color = container, contentColor = content, shape = ChipShape) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            icon?.let { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(16.dp)) }
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SynaxarionCard(entry: SynaxarionEntity, read: Boolean, onClick: () -> Unit, onShowPlaces: (() -> Unit)?) {
    Card(
        onClick = onClick,
        // Read this year: greyed until 1 January (decision 62).
        modifier = Modifier.fillMaxWidth().alpha(if (read) READ_ALPHA else 1f),
        // Primary-tinted cards: the wallpaper (or liturgical) color carries through the list.
        colors = CardDefaults.cardColors(
            containerColor = if (read) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            },
        ),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = if (onShowPlaces != null) 4.dp else 16.dp)) {
            SaintAvatar(title = entry.title, iconUrl = entry.iconUrl, size = 56.dp)
            // Title only: the summary filled in once a saint was read and cluttered the list (decision 64).
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Serif,
                color = if (entry.rank <= 1 && !read) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(start = 16.dp),
            )
            onShowPlaces?.let { show ->
                IconButton(onClick = show, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Filled.Place,
                        contentDescription = stringResource(R.string.show_places),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

private const val READ_ALPHA = 0.55f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SynaxarionDatePicker(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val selectable = remember {
        object : SelectableDates {
            override fun isSelectableYear(year: Int) =
                year in OrthodoxCalendarCalculator.MIN_YEAR..OrthodoxCalendarCalculator.MAX_YEAR
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        yearRange = OrthodoxCalendarCalculator.MIN_YEAR..OrthodoxCalendarCalculator.MAX_YEAR,
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let { onConfirm(utcMillisToLocalDate(it)) } ?: onDismiss() },
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}
