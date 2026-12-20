package gr.orthodox.synaxarion.ui.places

import gr.orthodox.synaxarion.data.GreekNormalizer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.Icons
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import gr.orthodox.synaxarion.data.places.SharedPlace
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.places.DeathManner
import gr.orthodox.synaxarion.data.places.PlacePoint
import gr.orthodox.synaxarion.data.places.PointType
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.ui.util.formatShortDate
import java.time.LocalDate

/** About the height of three saint cards on Σήμερα (decision 40). */
val MAP_CARD_HEIGHT: Dp = 280.dp

fun hexColor(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

/** Inline map card used on Σήμερα and in the reader. */
@Composable
fun PlacesMapCard(
    saints: List<SaintPlaces>,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String? = null,
    footer: String? = null,
    showSaintKey: Boolean = true,
    legend: MapLegendViewModel = hiltViewModel(),
) {
    val legendVisible by legend.visible.collectAsStateWithLifecycle()
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(Modifier.fillMaxWidth().height(MAP_CARD_HEIGHT).clip(CardDefaults.shape)) {
            // A still preview: swipes scroll the page, any tap opens the full map (decision 74).
            SaintsMap(
                saints = saints,
                modifier = Modifier.fillMaxWidth().height(MAP_CARD_HEIGHT),
                showDates = legendVisible,
                interactive = false,
            )
            val expandLabel = stringResource(R.string.map_expand)
            Box(Modifier.matchParentSize().clickable(onClickLabel = expandLabel, onClick = onExpand))
            FilledTonalIconButton(
                onClick = onExpand,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            ) {
                Icon(painterResource(R.drawable.ic_fullscreen), stringResource(R.string.map_expand))
            }
            if (saints.isNotEmpty()) {
                LegendToggleButton(legendVisible, legend::toggle, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (saints.isEmpty() && emptyMessage != null) {
                Text(emptyMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AnimatedVisibility(legendVisible && saints.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (showSaintKey && saints.size > 1) SaintKey(saints)
                    MapLegend()
                }
            }
            footer?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun withoutPlacesText(count: Int): String? =
    if (count > 0) pluralStringResource(R.plurals.map_without_places, count, count) else null

/** Shows or hides the legend and saint key on every map (decision 52). */
@Composable
fun LegendToggleButton(visible: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(onClick = onToggle, modifier = modifier) {
        Crossfade(visible, label = "legend icon") { shown ->
            Icon(
                painterResource(if (shown) R.drawable.ic_legend_hide else R.drawable.ic_legend),
                stringResource(if (shown) R.string.legend_hide else R.string.legend_show),
            )
        }
    }
}

/** What the marker colours mean (decision 46). */
@Composable
fun MapLegend(modifier: Modifier = Modifier) {
    val saintColor = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LegendItem(stringResource(R.string.legend_start)) { Dot(fill = null, stroke = saintColor) }
        LegendItem(stringResource(R.string.legend_visited)) { Dot(fill = saintColor, stroke = saintColor, size = 10.dp) }
        LegendItem(stringResource(R.string.legend_peace)) { Dot(fill = hexColor(MapStyling.PEACE), stroke = saintColor) }
        LegendItem(stringResource(R.string.legend_martyrdom)) { Dot(fill = hexColor(MapStyling.MARTYRDOM), stroke = saintColor) }
        LegendItem(stringResource(R.string.legend_unknown)) { Dot(fill = hexColor(MapStyling.UNKNOWN), stroke = saintColor) }
        LegendItem(stringResource(R.string.legend_relics)) { Dot(fill = hexColor(MapStyling.RELICS), stroke = saintColor) }
    }
}

/** Which line belongs to which saint: colour and pattern, in map order. */
@Composable
fun SaintKey(saints: List<SaintPlaces>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        saints.forEachIndexed { index, saint ->
            LegendItem(saint.title) { LineSwatch(MapStyling.styleFor(index)) }
        }
    }
}

@Composable
private fun LegendItem(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatch()
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Dot(fill: Color?, stroke: Color, size: Dp = 14.dp) {
    Canvas(Modifier.size(size)) {
        val radius = this.size.minDimension / 2
        fill?.let { drawCircle(it, radius) }
        drawCircle(stroke, radius - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    }
}

@Composable
private fun LineSwatch(style: MapStyling.SaintStyle) {
    val color = hexColor(style.color)
    Canvas(Modifier.width(28.dp).height(10.dp)) {
        val width = 3.dp.toPx()
        val effect = MapStyling.linePatterns[style.pattern]?.let { dashes ->
            PathEffect.dashPathEffect(dashes.map { it.toFloat() * width }.toFloatArray())
        }
        drawLine(
            color = color,
            start = Offset(0f, center.y),
            end = Offset(this.size.width, center.y),
            strokeWidth = width,
            cap = StrokeCap.Round,
            pathEffect = effect,
        )
    }
}

/** Marker tap: the saint's places, and the reader when the saint is on this device (decision 44). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaintPlacesSheet(
    saint: SaintPlaces,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)?,
    /** Flies a visible map to the place (decision 73); null where no map is shown. */
    onPlaceClick: ((PlacePoint) -> Unit)? = null,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                saint.title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.primary,
            )
            saint.rule()?.let { OrthodoxCalendarCalculator.dateInYear(it, LocalDate.now().year) }?.let {
                Text(formatShortDate(it), style = MaterialTheme.typography.labelLarge)
            }
            saint.points.forEach { point -> PointRow(point, onClick = onPlaceClick?.let { click -> { click(point) } }) }
            onOpen?.let { open -> Button(onClick = open) { Text(stringResource(R.string.open_entry)) } }
        }
    }
}

/** A shared place's saints (decision 71); each opens its places sheet. */
@Composable
fun SharedPlaceSheet(place: SharedPlace, onDismiss: () -> Unit, onSaintClick: (SaintPlaces) -> Unit) {
    SaintListSheet(
        title = place.name,
        subtitle = pluralStringResource(R.plurals.shared_place_saints, place.saints.size, place.saints.size),
        saints = place.saints,
        onDismiss = onDismiss,
        onSaintClick = onSaintClick,
    )
}

/**
 * Saints to pick from, with their feast dates: a shared place's saints, the saints under a
 * tap, or every saint on the map with a search field (decision 75).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaintListSheet(
    title: String,
    saints: List<SaintPlaces>,
    onDismiss: () -> Unit,
    onSaintClick: (SaintPlaces) -> Unit,
    subtitle: String? = null,
    searchable: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(saints, query) {
        val needle = GreekNormalizer.normalize(query.trim())
        if (needle.isEmpty()) saints else saints.filter { GreekNormalizer.normalize(it.title).contains(needle) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Serif,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 24.dp))
            }
            if (searchable) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.map_saints_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                items(shown, key = { it.id }) { saint ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSaintClick(saint) }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(saint.title, style = MaterialTheme.typography.bodyLarge)
                        saint.rule()?.let { OrthodoxCalendarCalculator.dateInYear(it, LocalDate.now().year) }?.let {
                            Text(
                                formatShortDate(it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PointRow(point: PlacePoint, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 4.dp).size(12.dp).clip(CircleShape)) {
            Dot(
                fill = when (point.type) {
                    PointType.START -> null
                    PointType.VISITED -> MaterialTheme.colorScheme.onSurfaceVariant
                    PointType.END -> hexColor(MapStyling.deathColor(point.death))
                    PointType.RELICS -> hexColor(MapStyling.RELICS)
                },
                stroke = MaterialTheme.colorScheme.onSurfaceVariant,
                size = 12.dp,
            )
        }
        Column {
            Text(point.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                pointLabel(point),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            point.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

/** The point's kind, then its date when it has one, e.g. "Μαρτύριο · 304". */
@Composable
fun pointLabel(point: PlacePoint): String {
    val kind = when (point.type) {
        PointType.START -> stringResource(R.string.legend_start)
        PointType.VISITED -> stringResource(R.string.legend_visited)
        PointType.END -> deathLabel(point.death)
        PointType.RELICS -> stringResource(R.string.legend_relics)
    }
    return point.date?.takeIf { it.isNotBlank() }?.let { "$kind · $it" } ?: kind
}

@Composable
fun deathLabel(manner: DeathManner?): String = stringResource(
    when (manner) {
        DeathManner.PEACE -> R.string.legend_peace
        DeathManner.MARTYRDOM -> R.string.legend_martyrdom
        DeathManner.UNKNOWN, null -> R.string.legend_unknown
    },
)
