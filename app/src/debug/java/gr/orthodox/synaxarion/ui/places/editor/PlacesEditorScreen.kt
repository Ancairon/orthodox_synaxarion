package gr.orthodox.synaxarion.ui.places.editor

import gr.orthodox.synaxarion.ui.components.frameColor
import gr.orthodox.synaxarion.ui.components.InnerScreen
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import gr.orthodox.synaxarion.ui.places.MapFocus
import org.maplibre.android.geometry.LatLng
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.TextRange
import gr.orthodox.synaxarion.data.places.editor.PlaceSearchResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.places.DeathManner
import gr.orthodox.synaxarion.data.places.PlacePoint
import gr.orthodox.synaxarion.data.places.PointType
import gr.orthodox.synaxarion.ui.places.LegendToggleButton
import gr.orthodox.synaxarion.ui.places.MapLegend
import gr.orthodox.synaxarion.ui.places.MapLegendViewModel
import gr.orthodox.synaxarion.ui.places.SaintsMap
import gr.orthodox.synaxarion.ui.places.deathLabel
import gr.orthodox.synaxarion.ui.places.pointLabel
import java.util.Locale

/**
 * The point being added (index null) or edited, shown inline under the search bar (decision 58).
 * A later search pick or long-press moves it, keeping the name and note already typed.
 */
private class PointForm(val index: Int?, initial: PlacePoint) {
    var lat by mutableDoubleStateOf(initial.lat)
    var lon by mutableDoubleStateOf(initial.lon)
    var name by mutableStateOf(initial.name)
    var note by mutableStateOf(initial.note.orEmpty())
    var date by mutableStateOf(initial.date.orEmpty())
    var type by mutableStateOf(initial.type)
    var death by mutableStateOf(initial.death ?: DeathManner.UNKNOWN)

    fun moveTo(lat: Double, lon: Double, placeName: String) {
        this.lat = lat
        this.lon = lon
        if (name.isBlank()) name = placeName
    }

    fun toPoint() = PlacePoint(
        type = type,
        name = name.trim(),
        lat = lat,
        lon = lon,
        note = note.trim().ifBlank { null },
        date = date.trim().ifBlank { null },
        death = if (type == PointType.END) death else null,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlacesEditorScreen(
    onClose: () -> Unit,
    viewModel: PlacesEditorViewModel = hiltViewModel(),
    legend: MapLegendViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val legendVisible by legend.visible.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var form by remember { mutableStateOf<PointForm?>(null) }
    var focus by remember { mutableStateOf<MapFocus?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val saint = state.saint

    BackHandler(enabled = state.dirty) { confirmDiscard = true }

    // The status also stays in the Σημεία tab; the snackbar reaches the Κείμενο tab too (decision 54).
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.statusOutcomes.collect { outcome ->
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(statusMessage(context, outcome.status, outcome.failure), withDismissAction = true)
        }
    }

    fun search(text: String) {
        if (text.isNotBlank()) viewModel.search(text)
    }

    /** Opens the form at a place, or moves the open one there. */
    fun placeAt(name: String, lat: Double, lon: Double, fly: Boolean) {
        val open = form
        if (open != null) {
            open.moveTo(lat, lon, name)
        } else {
            val type = if (saint?.points.isNullOrEmpty()) PointType.START else PointType.VISITED
            form = PointForm(null, PlacePoint(type = type, name = name, lat = lat, lon = lon))
        }
        if (fly) focus = MapFocus(lat, lon)
    }

    fun editPoint(index: Int, point: PlacePoint) {
        form = PointForm(index, point)
        focus = MapFocus(point.lat, point.lon)
    }

    Scaffold(
        containerColor = frameColor(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = frameColor()),
                title = { Text(saint?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { if (state.dirty) confirmDiscard = true else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::save, enabled = state.dirty && !state.busy) {
                        Icon(Icons.Filled.Check, stringResource(R.string.editor_save))
                    }
                },
            )
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (saint == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.reader_not_found))
            }
            return@Scaffold
        }
        // Laid out above the keyboard, so the search, results and form stay reachable while typing.
        // Everything under the top bar sits in the rounded inner screen (decision 72).
        InnerScreen(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
        Column(Modifier.fillMaxSize()) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            // Fixed map on top, so places read below can be marked without scrolling (decision 53).
            // The point form opens beside it, no taller than the map, so the text keeps the room
            // above the keyboard (decision 58).
            BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight(0.3f)) {
            val formWidth = maxWidth / 2
            Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                SaintsMap(
                    saints = listOf(saint),
                    modifier = Modifier.fillMaxSize(),
                    onSaintClick = null,
                    onLongClick = { lat, lon -> placeAt("", lat, lon, fly = false) },
                    onPlaceClick = { name, lat, lon -> placeAt(name, lat, lon, fly = false) },
                    // Fit once; refitting on every edit would move the map under the user's finger.
                    fitKey = saint.id,
                    focus = focus,
                    pending = form?.let { LatLng(it.lat, it.lon) },
                    showDates = legendVisible,
                )
                LegendToggleButton(legendVisible, legend::toggle, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
            AnimatedVisibility(
                visible = form != null,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                // Keeps showing the closing form during the exit animation.
                var shown by remember { mutableStateOf(form) }
                form?.let { shown = it }
                shown?.let { current ->
                    PointFormPanel(
                        form = current,
                        modifier = Modifier.width(formWidth).fillMaxHeight(),
                        onCancel = { form = null },
                        onDelete = {
                            current.index?.let(viewModel::removePoint)
                            form = null
                        },
                        onConfirm = {
                            val point = current.toPoint()
                            if (current.index == null) viewModel.addPoint(point) else viewModel.updatePoint(current.index, point)
                            keyboard?.hide()
                            form = null
                        },
                    )
                }
            }
            }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.editor_search_hint)) },
                    trailingIcon = {
                        Row {
                            if (state.search != SearchState.Idle) {
                                IconButton(onClick = viewModel::clearSearch) {
                                    Icon(Icons.Filled.Close, stringResource(R.string.editor_search_close))
                                }
                            }
                            IconButton(onClick = { search(query) }) {
                                Icon(Icons.Filled.Search, stringResource(R.string.editor_search))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search(query) }),
                )
                // Fewer results while the form is open, so both fit above the keyboard.
                SearchResults(state.search, maxResults = if (form != null) 2 else Int.MAX_VALUE) { place ->
                    viewModel.clearSearch()
                    keyboard?.hide()
                    placeAt(place.name, place.lat, place.lon, fly = true)
                }
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.editor_tab_text)) })
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.editor_tab_points, saint.points.size)) },
                )
            }
            Crossfade(targetState = tab, modifier = Modifier.fillMaxWidth().weight(1f), label = "editor tab") { shownTab ->
                if (shownTab == 0) {
                    SaintText(state.text, onSearchSelection = { selected ->
                        query = selected
                        search(selected)
                    })
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item { StatusBlock(state, onSend = viewModel::send, onOpenPr = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) }
                        item {
                            Text(
                                stringResource(R.string.editor_long_press),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (saint.points.isEmpty()) item { Text(stringResource(R.string.editor_no_points)) }
                        itemsIndexed(saint.points) { index, point ->
                            PointRow(
                                point = point,
                                canMoveUp = index > 0,
                                canMoveDown = index < saint.points.lastIndex,
                                onClick = { editPoint(index, point) },
                                onMoveUp = { viewModel.movePoint(index, -1) },
                                onMoveDown = { viewModel.movePoint(index, 1) },
                            )
                        }
                        item {
                            AnimatedVisibility(legendVisible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                                MapLegend(Modifier.padding(top = 8.dp))
                            }
                        }
                        item { Spacer(Modifier.navigationBarsPadding()) }
                    }
                }
            }
        }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.editor_discard)) } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.editor_keep)) } },
        )
    }
}

/** Place search results under the search box; capped so the tabs stay in view. */
@Composable
private fun SearchResults(search: SearchState, maxResults: Int, onPick: (PlaceSearchResult) -> Unit) {
    AnimatedVisibility(
        visible = search != SearchState.Idle,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        // Keeps the last results on screen while they slide away.
        var shown by remember { mutableStateOf(search) }
        if (search != SearchState.Idle) shown = search
        Box(Modifier.animateContentSize()) { SearchResultsContent(shown, maxResults, onPick) }
    }
}

@Composable
private fun SearchResultsContent(search: SearchState, maxResults: Int, onPick: (PlaceSearchResult) -> Unit) {
    when (search) {
        SearchState.Idle -> Unit
        SearchState.Searching -> LinearProgressIndicator(Modifier.fillMaxWidth())
        SearchState.Failed -> Text(stringResource(R.string.editor_search_failed), color = MaterialTheme.colorScheme.error)
        is SearchState.Results -> {
            if (search.places.isEmpty()) {
                Text(stringResource(R.string.editor_search_empty))
            } else {
                Column(Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                    search.places.take(maxResults).forEach { place ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(place) }
                                .padding(vertical = 6.dp),
                        ) {
                            Text(place.name, style = MaterialTheme.typography.bodyLarge)
                            Text(place.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                // Nominatim's usage policy asks for this credit next to its results (decision 80).
                Text(
                    stringResource(R.string.editor_search_credit),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The saint's text, selectable, with an extra "search place" item in the selection menu (decision 53).
 * A read-only text field rather than SelectionContainer, because only a field exposes the selected range.
 */
@Composable
private fun SaintText(text: String?, onSearchSelection: (String) -> Unit) {
    if (text == null) {
        Text(
            stringResource(R.string.editor_text_missing),
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val fieldState = remember(text) { TextFieldState(text) }
    val searchLabel = stringResource(R.string.editor_search_selection)
    BasicTextField(
        state = fieldState,
        readOnly = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .navigationBarsPadding()
            .appendTextContextMenuComponents {
                separator()
                item(key = SearchSelectionKey, label = searchLabel) {
                    val range = fieldState.selection
                    val selected = fieldState.text.substring(range.min, range.max).trim { !it.isLetterOrDigit() }
                    // Collapse the selection so the handles go away with the menu.
                    fieldState.edit { selection = TextRange(range.max) }
                    close()
                    if (selected.isNotEmpty()) onSearchSelection(selected)
                }
                separator()
            },
    )
}

private data object SearchSelectionKey

private fun statusMessage(context: Context, status: EditorStatus, failure: String?): String = when (status) {
    EditorStatus.SAVED -> context.getString(R.string.editor_status_saved)
    EditorStatus.SENT -> context.getString(R.string.editor_status_sent)
    EditorStatus.NO_TOKEN -> context.getString(R.string.editor_status_no_token)
    EditorStatus.FAILED -> context.getString(R.string.editor_status_failed, failure.orEmpty())
    EditorStatus.NOTHING -> context.getString(R.string.editor_status_nothing)
}

@Composable
private fun StatusBlock(state: EditorUiState, onSend: () -> Unit, onOpenPr: (String) -> Unit) {
    val context = LocalContext.current
    val message = state.status?.let { statusMessage(context, it, state.failure) }
    if (message == null && state.unsent == 0 && state.pullRequestUrl == null) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (state.unsent > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pluralStringResource(R.plurals.editor_pending, state.unsent, state.unsent), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onSend, enabled = !state.busy) { Text(stringResource(R.string.editor_send)) }
                }
            }
            state.pullRequestUrl?.let { url ->
                TextButton(onClick = { onOpenPr(url) }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.editor_pr_open)) }
            }
        }
    }
}

@Composable
private fun PointRow(
    point: PlacePoint,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(point.name.ifBlank { "—" }, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "${pointLabel(point)} · ${coordinates(point)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp) { Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.editor_move_up)) }
            IconButton(onClick = onMoveDown, enabled = canMoveDown) { Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.editor_move_down)) }
        }
    }
}

private fun coordinates(point: PlacePoint) = String.format(Locale.ROOT, "%.4f, %.4f", point.lat, point.lon)

@Composable
private fun PointFormPanel(form: PointForm, modifier: Modifier, onCancel: () -> Unit, onDelete: () -> Unit, onConfirm: () -> Unit) {
    // Half the screen wide (decision 58): every row is laid out for a narrow column.
    Card(
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column {
                Text(
                    stringResource(if (form.index == null) R.string.editor_point_new else R.string.editor_point),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    String.format(Locale.ROOT, "%.4f, %.4f", form.lat, form.lon),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                form.name,
                { form.name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.editor_point_name)) },
                singleLine = true,
            )
            OutlinedTextField(
                form.date,
                { form.date = it },
                modifier = Modifier.fillMaxWidth(),
                // A wrapped label would make the field taller.
                label = { Text(stringResource(R.string.editor_point_date), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = { Text(stringResource(R.string.editor_point_date_hint)) },
                singleLine = true,
            )
            OutlinedTextField(
                form.note,
                { form.note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.editor_point_note), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
            Choice(
                options = PointType.entries,
                columns = 2,
                selected = form.type,
                onSelect = { form.type = it },
                label = {
                    stringResource(
                        when (it) {
                            PointType.START -> R.string.legend_start
                            PointType.VISITED -> R.string.legend_visited
                            PointType.END -> R.string.editor_end
                            PointType.RELICS -> R.string.legend_relics
                        },
                    )
                },
            )
            AnimatedVisibility(form.type == PointType.END, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.editor_death), style = MaterialTheme.typography.labelLarge)
                    Choice(options = DeathManner.entries, columns = 1, selected = form.death, onSelect = { form.death = it }, label = { deathLabel(it) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (form.index != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(R.string.editor_delete)) }
                }
                Spacer(Modifier.weight(1f))
                // Narrow padding so both buttons and the delete icon fit the half-width column.
                TextButton(onClick = onCancel, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(stringResource(android.R.string.cancel)) }
                TextButton(onClick = onConfirm, enabled = form.name.isNotBlank(), contentPadding = PaddingValues(horizontal = 8.dp)) { Text(stringResource(android.R.string.ok)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choice(options: List<T>, columns: Int, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    // A grid of [columns] per row, so the Greek labels fit the narrow form without breaking words.
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        options.chunked(columns).forEach { row ->
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == selected,
                        onClick = { onSelect(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, row.size),
                        icon = {},
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) { Text(label(option), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}
