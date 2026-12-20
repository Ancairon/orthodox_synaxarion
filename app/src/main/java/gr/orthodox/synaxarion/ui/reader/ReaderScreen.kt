package gr.orthodox.synaxarion.ui.reader

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import gr.orthodox.synaxarion.ui.components.frameColor
import gr.orthodox.synaxarion.ui.components.InnerScreen
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.res.painterResource
import gr.orthodox.synaxarion.ui.places.MapActivity
import gr.orthodox.synaxarion.ui.places.PlacesMapCard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.ui.components.DropCapParagraph
import gr.orthodox.synaxarion.ui.components.SaintAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    /** Debug builds only (decision 35). */
    onEditPlaces: (() -> Unit)?,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showFontControls by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = frameColor(),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = frameColor(),
                    scrolledContainerColor = frameColor(),
                ),
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state.hasPlaces) {
                        IconButton(onClick = viewModel::toggleMap) {
                            Icon(
                                painterResource(R.drawable.ic_map),
                                stringResource(if (state.mapVisible) R.string.map_hide else R.string.map_show),
                                tint = if (state.mapVisible) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        }
                    }
                    onEditPlaces?.let { edit ->
                        IconButton(onClick = edit) { Icon(Icons.Filled.Edit, stringResource(R.string.edit_places)) }
                    }
                    TextButton(onClick = { showFontControls = !showFontControls }) {
                        Text(
                            text = stringResource(R.string.font_size_short),
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    state.entry?.let { entry ->
                        IconButton(onClick = { shareEntry(context, entry) }) {
                            Icon(Icons.Filled.Share, stringResource(R.string.share))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            AnimatedVisibility(visible = showFontControls) {
                FontScaleControl(fontScale = state.fontScale, onChange = viewModel::setFontScale)
            }
            // The text sits in the rounded inner screen, above the navigation bar (decision 72).
            InnerScreen(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
            when {
                state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.entry == null -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.reader_not_found), style = MaterialTheme.typography.bodyLarge)
                }
                else -> ReaderContent(
                    state = state,
                    entry = state.entry!!,
                    onExpandMap = { context.startActivity(MapActivity.saintIntent(context, state.entry!!.entryId)) },
                )
            }
            }
        }
    }
}

@Composable
private fun ReaderContent(
    state: ReaderUiState,
    entry: SynaxarionEntity,
    onExpandMap: () -> Unit,
) {
    val bodyStyle = MaterialTheme.typography.bodyLarge.let {
        it.copy(
            fontFamily = FontFamily.Serif,
            fontSize = it.fontSize * state.fontScale,
            lineHeight = it.lineHeight * state.fontScale * 1.15f,
        )
    }
    val scrollState = rememberScrollState()
    // Stock scrolling shows no stretch when the text fits; drive the effect by hand then (decision 65).
    val fits = scrollState.maxValue == 0
    val overscroll = rememberOverscrollEffect()
    val dragState = rememberDraggableState { delta ->
        overscroll?.applyToScroll(Offset(0f, delta), NestedScrollSource.UserInput) { Offset.Zero }
    }
    val shortTextStretch = if (fits) {
        Modifier
            .overscroll(overscroll)
            .draggable(
                dragState,
                Orientation.Vertical,
                onDragStopped = { velocity -> overscroll?.applyToFling(Velocity(0f, velocity)) { Velocity.Zero } },
            )
    } else {
        Modifier
    }
    Box(
        Modifier.fillMaxSize().then(shortTextStretch).verticalScroll(scrollState, enabled = !fits),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Only a real icon here; the drop cap below already provides the decorative letter.
            SaintAvatar(title = entry.title, iconUrl = entry.iconUrl, size = 96.dp, showMonogram = false)
            Text(
                text = entry.title,
                style = MaterialTheme.typography.headlineSmall.let { it.copy(fontSize = it.fontSize * state.fontScale) },
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.primary,
            )
            state.readMinutes?.let { minutes ->
                Text(
                    text = pluralStringResource(R.plurals.reading_time, minutes, minutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val places = state.places
            if (state.mapVisible && places != null && state.hasPlaces) {
                PlacesMapCard(
                    saints = listOf(places),
                    onExpand = onExpandMap,
                    showSaintKey = false,
                )
            }

            if (entry.body.isBlank() && entry.summary.isBlank()) {
                when (state.text) {
                    RemoteText.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    RemoteText.FAILED -> Text(stringResource(R.string.remote_failed), style = MaterialTheme.typography.bodyLarge)
                    RemoteText.READY -> Unit
                }
            }
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val paragraphs = entry.body.ifBlank { entry.summary }
                        .split(Regex("\\n\\s*\\n"))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    paragraphs.forEachIndexed { index, paragraph ->
                        if (index == 0) {
                            DropCapParagraph(paragraph, style = bodyStyle, capColor = MaterialTheme.colorScheme.primary)
                        } else {
                            Text(paragraph, style = bodyStyle)
                        }
                    }
                }
            }

            entry.source?.let { source ->
                HorizontalDivider(Modifier.padding(top = 16.dp))
                Text(
                    text = stringResource(R.string.source_attribution, source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontScaleControl(fontScale: Float, onChange: (Float) -> Unit) {
    // Slider owns the value while dragging; it is persisted once the gesture ends.
    val sliderState = rememberSliderState(
        value = fontScale,
        steps = 9,
        trackRange = ReaderViewModel.MIN_SCALE..ReaderViewModel.MAX_SCALE,
    )
    Surface(color = frameColor()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("A", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Serif)
            Slider(
                state = sliderState,
                onValueChange = { sliderState.value = it },
                onValueChangeFinished = { onChange(sliderState.value) },
                modifier = Modifier.weight(1f),
            )
            Text("A", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
        }
    }
}

private fun shareEntry(context: Context, entry: SynaxarionEntity) {
    val text = buildString {
        append(entry.title)
        append("\n\n")
        append(entry.body.ifBlank { entry.summary })
        entry.source?.let { append("\n\n").append(context.getString(R.string.source_attribution, it)) }
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, entry.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
}
