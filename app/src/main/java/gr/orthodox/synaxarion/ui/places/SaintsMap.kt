package gr.orthodox.synaxarion.ui.places

import gr.orthodox.synaxarion.data.places.PointType
import gr.orthodox.synaxarion.data.places.DeathManner
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.expressions.Expression.switchCase
import org.maplibre.android.style.expressions.Expression.product
import org.maplibre.android.style.expressions.Expression.neq
import org.maplibre.android.style.expressions.Expression.concat
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import gr.orthodox.synaxarion.R
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.data.places.SharedPlace
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.all
import org.maplibre.android.style.expressions.Expression.any
import org.maplibre.android.style.expressions.Expression.has
import org.maplibre.android.style.layers.PropertyFactory.textOpacity
import org.maplibre.android.style.expressions.Expression.coalesce
import org.maplibre.android.style.expressions.Expression.eq
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.toColor
import org.maplibre.android.style.expressions.Expression.toNumber
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.textAnchor
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textMaxWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textOptional
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource

/** OpenFreeMap styles (decision 47). */
private const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
private const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

/** Eastern Mediterranean: where most saints lived. Used when there is nothing to fit. */
private val DEFAULT_CAMERA = CameraPosition.Builder().target(LatLng(37.0, 28.0)).zoom(3.0).build()

/** A single point would otherwise be fitted at street level. */
private const val MAX_FIT_ZOOM = 8.0
/** Degrees around a lone point when fitting it with uneven padding: about MAX_FIT_ZOOM. */
private const val SINGLE_POINT_SPAN = 2.0
private const val SOURCE_ID = "saints"
private const val DATES_LAYER = "saint-dates"
private const val PENDING_SOURCE = "pending-point"
private const val PENDING_LAYER = "pending-point"
private const val PENDING_RADIUS = 9f
private const val EMPTY_COLLECTION = """{"type":"FeatureCollection","features":[]}"""
/** Street level, where churches show (decision 57). */
private const val FOCUS_ZOOM = 14.0
private const val FLY_MILLIS = 900

/** A place to fly to; each new instance flies, even to the same coordinates. */
class MapFocus(val lat: Double, val lon: Double)
private const val POINTS_LAYER = "saint-points"
private const val LABELS_LAYER = "saint-labels"
/** How visible the other saints stay while one is selected (decision 75). */
private const val FADED = 0.2f
/** Share of the map height a saint's sheet covers. */
private const val SHEET_SHARE = 0.6f
private const val CHURCH_LAYER = "churches"
private const val SHARED_SOURCE = "shared-places"
private const val SHARED_LAYER = "shared-places"
private const val SHARED_COUNT_LAYER = "shared-places-count"
/** The vector source both OpenFreeMap styles name. */
private const val MAP_DATA_SOURCE = "openmaptiles"
private const val CHURCH_MIN_ZOOM = 14f
private fun lineLayerId(pattern: Int) = "saint-lines-$pattern"

/**
 * Saints' journeys on a map: one line per saint plus its points (decisions 45–46, 48).
 *
 * @param fitKey the camera fits all points again whenever this changes.
 */
@Composable
fun SaintsMap(
    saints: List<SaintPlaces>,
    modifier: Modifier = Modifier,
    onSaintClick: ((saintId: String) -> Unit)? = null,
    onLongClick: ((lat: Double, lon: Double) -> Unit)? = null,
    /** A tapped church or country capital (decision 70); editor only. */
    onPlaceClick: ((name: String, lat: Double, lon: Double) -> Unit)? = null,
    fitKey: Any? = saints,
    focus: MapFocus? = null,
    pending: LatLng? = null,
    /** Date labels beside the points; follows the legend toggle (decision 59). */
    showDates: Boolean = false,
    /** False for the inline previews: no gestures and no taps (decision 74). */
    interactive: Boolean = true,
    /** The saint whose sheet is open: fitted above the sheet, labelled, the rest faded (decision 75). */
    selectedId: String? = null,
    /** Each new non-null value fits every saint again, animated ("show all"). */
    fitAllKey: Any? = null,
    /** Places shared by several saints, counted over all saints; only the full map passes them (decision 71). */
    sharedPlaces: List<SharedPlace> = emptyList(),
    /** A saint picked in a shared place's list, which may not be on this map (decision 75). */
    onSharedSaintClick: ((SaintPlaces) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current.density
    val styleUrl = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) STYLE_DARK else STYLE_LIGHT
    val startLabel = stringResource(R.string.legend_start)
    val visitedLabel = stringResource(R.string.legend_visited)
    val relicsLabel = stringResource(R.string.legend_relics)
    val deathLabels = DeathManner.entries.associateWith { deathLabel(it) }
    val unknownLabel = deathLabel(null)
    val data = remember(saints, startLabel) {
        MapStyling.geoJson(saints) { point ->
            val kind = when (point.type) {
                PointType.START -> startLabel
                PointType.VISITED -> visitedLabel
                PointType.END -> point.death?.let(deathLabels::get) ?: unknownLabel
                PointType.RELICS -> relicsLabel
            }
            point.date?.takeIf { it.isNotBlank() }?.let { "$kind · $it" } ?: kind
        }
    }
    // Only the hubs this map's saints pass through, so a day's map is not filled with unrelated ones.
    val hubs = remember(saints, sharedPlaces) {
        val shown = saints.mapTo(HashSet()) { it.id }
        sharedPlaces.filter { hub -> hub.saints.any { it.id in shown } }
    }
    val hubData = remember(hubs) { MapStyling.sharedGeoJson(hubs) }
    var openHub by remember { mutableStateOf<SharedPlace?>(null) }
    // Several saints under one tap (decision 75).
    var tappedSaints by remember { mutableStateOf<List<SaintPlaces>>(emptyList()) }
    val currentHubs by rememberUpdatedState(hubs)
    val currentSaints by rememberUpdatedState(saints)
    val currentSaintClick by rememberUpdatedState(onSaintClick)
    val currentLongClick by rememberUpdatedState(onLongClick)
    val currentPlaceClick by rememberUpdatedState(onPlaceClick)

    val mapView = remember {
        MapLibre.getInstance(context)
        // TextureView mode: a SurfaceView would ignore the card's clipping and scroll badly in lists.
        MapView(context, MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
            // Replaced by the always-visible credit below (decision 51).
            .logoEnabled(false)
            .attributionEnabled(false)).apply { onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    var flying by remember { mutableStateOf(false) }
    val currentPending by rememberUpdatedState(pending)
    var style by remember { mutableStateOf<Style?>(null) }
    // Frames one saint's whole journey (decision 73).
    // The sheet covers a little over half the map, so the journey is fitted above it (decision 75).
    val fitSaint: (SaintPlaces) -> Unit = { saint ->
        map?.let {
            val edge = (64 * density).toInt()
            fitCamera(it, listOf(saint), intArrayOf(edge, edge, edge, edge + (mapView.height * SHEET_SHARE).toInt()), animate = true)
        }
    }

    MapViewLifecycle(mapView, lifecycle)

    LaunchedEffect(mapView) {
        mapView.getMapAsync { loaded ->
            loaded.cameraPosition = DEFAULT_CAMERA
            // Nothing on these maps needs a turned or tilted view, and a turned map is easy to get lost in.
            loaded.uiSettings.isRotateGesturesEnabled = false
            loaded.uiSettings.isTiltGesturesEnabled = false
            if (!interactive) loaded.uiSettings.setAllGesturesEnabled(false)
            loaded.addOnMapClickListener { point ->
                if (!interactive) return@addOnMapClickListener false
                val screen = loaded.projection.toScreenLocation(point)
                val slop = 12 * density
                currentPlaceClick?.let { placeClick ->
                    tappedPlace(loaded, RectF(screen.x - slop, screen.y - slop, screen.x + slop, screen.y + slop))?.let { (name, at) ->
                        placeClick(name, at.latitude(), at.longitude().wrapLongitude())
                        return@addOnMapClickListener true
                    }
                }
                loaded.queryRenderedFeatures(RectF(screen.x - slop, screen.y - slop, screen.x + slop, screen.y + slop), SHARED_LAYER)
                    .mapNotNull { feature -> feature.getNumberProperty("i")?.toInt()?.let(currentHubs::getOrNull) }
                    // Neighbouring hubs can both fall inside the slop; take the one nearest the finger.
                    .minByOrNull { hub ->
                        val at = loaded.projection.toScreenLocation(LatLng(hub.lat, hub.lon))
                        (at.x - screen.x) * (at.x - screen.x) + (at.y - screen.y) * (at.y - screen.y)
                    }
                    ?.let { hub ->
                        openHub = hub
                        return@addOnMapClickListener true
                    }
                val click = currentSaintClick ?: return@addOnMapClickListener false
                val layers = arrayOf(POINTS_LAYER) + MapStyling.linePatterns.indices.map(::lineLayerId)
                val ids = loaded.queryRenderedFeatures(
                    RectF(screen.x - slop, screen.y - slop, screen.x + slop, screen.y + slop),
                    *layers,
                ).mapNotNullTo(LinkedHashSet()) { feature -> feature.getStringProperty("sid") }
                when (ids.size) {
                    0 -> return@addOnMapClickListener false
                    1 -> click(ids.first())
                    // Overlapping saints: let the user pick instead of guessing.
                    else -> tappedSaints = currentSaints.filter { it.id in ids }
                }
                true
            }
            loaded.addOnMapLongClickListener { point ->
                val longClick = currentLongClick ?: return@addOnMapLongClickListener false
                longClick(point.latitude, point.longitude.wrapLongitude())
                true
            }
            map = loaded
        }
    }

    LaunchedEffect(map, styleUrl) {
        val loaded = map ?: return@LaunchedEffect
        style = null
        loaded.setStyle(Style.Builder().fromUri(styleUrl)) { ready ->
            ready.addSource(GeoJsonSource(SOURCE_ID, data))
            addSaintLayers(ready)
            addDateLayer(ready, dark = styleUrl == STYLE_DARK)
            addLabelLayer(ready, dark = styleUrl == STYLE_DARK)
            addChurchLayer(ready, dark = styleUrl == STYLE_DARK)
            ready.addSource(GeoJsonSource(SHARED_SOURCE, hubData))
            addSharedLayers(ready, dark = styleUrl == STYLE_DARK)
            addPendingLayer(ready)
            applySelection(ready, selectedId)
            style = ready
        }
    }

    // Before the focus effects: an initial focus must win over the first fit.
    LaunchedEffect(map, fitKey) {
        val loaded = map ?: return@LaunchedEffect
        // Room for the arcs' bulge, the expand button and the attribution.
        fitCamera(loaded, saints, padding = (64 * density).toInt())
    }

    LaunchedEffect(map, fitAllKey) {
        val loaded = map ?: return@LaunchedEffect
        if (fitAllKey == null) return@LaunchedEffect
        val edge = (64 * density).toInt()
        fitCamera(loaded, saints, intArrayOf(edge, edge, edge, edge), animate = true)
    }

    LaunchedEffect(map, selectedId) {
        if (map == null) return@LaunchedEffect
        saints.firstOrNull { it.id == selectedId }?.let(fitSaint)
    }

    LaunchedEffect(style, selectedId) {
        style?.let { applySelection(it, selectedId) }
    }

    // Flies to a picked place (decision 58); a new MapFocus instance flies again to the same spot.
    LaunchedEffect(map, focus) {
        val loaded = map ?: return@LaunchedEffect
        val target = focus ?: return@LaunchedEffect
        flying = true
        loaded.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(target.lat, target.lon), FOCUS_ZOOM),
            FLY_MILLIS,
            object : MapLibreMap.CancelableCallback {
                override fun onFinish() { flying = false }
                override fun onCancel() { flying = false }
            },
        )
    }

    // The editor narrows the map beside its point form (decision 58): keep the pending point in view.
    LaunchedEffect(map, mapSize) {
        val loaded = map ?: return@LaunchedEffect
        val target = currentPending ?: return@LaunchedEffect
        // The camera keeps its centre on a resize, so a fly to the point already ends in view.
        if (flying) return@LaunchedEffect
        // The map's visible region follows the new size on the next frame.
        withFrameNanos { }
        if (!loaded.projection.visibleRegion.latLngBounds.contains(target)) {
            loaded.animateCamera(CameraUpdateFactory.newLatLng(target), FLY_MILLIS / 2)
        }
    }

    // Fades with the legend it belongs to.
    LaunchedEffect(style, showDates) {
        val layer = style?.getLayer(DATES_LAYER) ?: return@LaunchedEffect
        val from = if (showDates) 0f else 1f
        animate(from, 1f - from, animationSpec = tween(250)) { opacity, _ -> layer.setProperties(textOpacity(opacity)) }
    }

    // Where the point being edited will go, popping in with a small spring.
    LaunchedEffect(style, pending) {
        val ready = style ?: return@LaunchedEffect
        val source = ready.getSourceAs<GeoJsonSource>(PENDING_SOURCE) ?: return@LaunchedEffect
        val layer = ready.getLayer(PENDING_LAYER) ?: return@LaunchedEffect
        if (pending == null) {
            source.setGeoJson(EMPTY_COLLECTION)
            return@LaunchedEffect
        }
        source.setGeoJson(org.maplibre.geojson.Point.fromLngLat(pending.longitude, pending.latitude))
        animate(0f, PENDING_RADIUS, animationSpec = spring(dampingRatio = 0.45f, stiffness = 300f)) { radius, _ ->
            layer.setProperties(circleRadius(radius.coerceAtLeast(0f)))
        }
    }

    LaunchedEffect(style, data) {
        style?.getSourceAs<GeoJsonSource>(SOURCE_ID)?.setGeoJson(data)
    }

    LaunchedEffect(style, hubData) {
        style?.getSourceAs<GeoJsonSource>(SHARED_SOURCE)?.setGeoJson(hubData)
    }


    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.matchParentSize().onSizeChanged { mapSize = it })
        // OpenStreetMap (ODbL) and OpenFreeMap require a credit visible without interaction.
        Text(
            text = stringResource(R.string.map_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }

    openHub?.let { hub ->
        SharedPlaceSheet(
            place = hub,
            onDismiss = { openHub = null },
            onSaintClick = { saint ->
                openHub = null
                onSharedSaintClick?.invoke(saint)
            },
        )
    }
    if (tappedSaints.isNotEmpty()) {
        SaintListSheet(
            title = stringResource(R.string.map_saints_here),
            saints = tappedSaints,
            onDismiss = { tappedSaints = emptyList() },
            onSaintClick = { saint ->
                tappedSaints = emptyList()
                currentSaintClick?.invoke(saint.id)
            },
        )
    }
}

/** Forwards the screen's lifecycle to the MapView, and destroys it when it leaves composition. */
@Composable
private fun MapViewLifecycle(mapView: MapView, lifecycle: Lifecycle) {
    DisposableEffect(mapView, lifecycle) {
        var state = Lifecycle.State.CREATED
        fun moveTo(target: Lifecycle.State) {
            if (state < Lifecycle.State.STARTED && target >= Lifecycle.State.STARTED) mapView.onStart()
            if (state < Lifecycle.State.RESUMED && target >= Lifecycle.State.RESUMED) mapView.onResume()
            if (state >= Lifecycle.State.RESUMED && target < Lifecycle.State.RESUMED) mapView.onPause()
            if (state >= Lifecycle.State.STARTED && target < Lifecycle.State.STARTED) mapView.onStop()
            state = target
        }
        // Adding the observer replays the events up to the current state.
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_DESTROY) moveTo(event.targetState)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            moveTo(Lifecycle.State.CREATED)
            mapView.onDestroy()
        }
    }
}

/** Layers read every colour and size from feature properties (see MapStyling.geoJson). */
private fun addSaintLayers(style: Style) {
    MapStyling.linePatterns.forEachIndexed { pattern, dashes ->
        val layer = LineLayer(lineLayerId(pattern), SOURCE_ID)
            .withFilter(eq(get("k"), literal(MapStyling.lineKind(pattern))))
        layer.setProperties(
            lineColor(toColor(get("c"))),
            lineWidth(3f),
            lineCap(Property.LINE_CAP_ROUND),
            lineJoin(Property.LINE_JOIN_ROUND),
        )
        dashes?.let { layer.setProperties(lineDasharray(it.map(Number::toFloat).toTypedArray())) }
        style.addLayer(layer)
    }
    style.addLayer(
        CircleLayer(POINTS_LAYER, SOURCE_ID)
            .withFilter(eq(get("k"), literal(MapStyling.KIND_POINT)))
            .withProperties(
                circleColor(toColor(get("c"))),
                circleOpacity(toNumber(get("o"))),
                circleRadius(toNumber(get("r"))),
                circleStrokeColor(toColor(get("s"))),
                circleStrokeWidth(2.5f),
            ),
    )
}

private fun addDateLayer(style: Style, dark: Boolean) {
    style.addLayer(
        SymbolLayer(DATES_LAYER, SOURCE_ID)
            .withFilter(all(eq(get("k"), literal(MapStyling.KIND_POINT)), has("d")))
            .withProperties(
                textField(get("d")),
                textFont(arrayOf("Noto Sans Regular")),
                textSize(12f),
                textAnchor(Property.TEXT_ANCHOR_LEFT),
                textOffset(arrayOf(0.9f, 0f)),
                // Dates may overlap on busy maps; let the map drop the ones that collide.
                textOptional(true),
                textColor(if (dark) "#FFFFFF" else "#212121"),
                textHaloColor(if (dark) "#000000" else "#FFFFFF"),
                textHaloWidth(1.5f),
                textOpacity(0f),
            ),
    )
}

/** The selected saint's place names, reasons and dates (decision 75); hidden until one is selected. */
private fun addLabelLayer(style: Style, dark: Boolean) {
    style.addLayer(
        SymbolLayer(LABELS_LAYER, SOURCE_ID)
            .withFilter(literal(false))
            .withProperties(
                textField(concat(get("n"), literal("\n"), get("l"))),
                textFont(arrayOf("Noto Sans Regular")),
                textSize(12f),
                textAnchor(Property.TEXT_ANCHOR_TOP),
                textOffset(arrayOf(0f, 0.9f)),
                textMaxWidth(10f),
                // One saint has few points; every label should show.
                textAllowOverlap(true),
                textColor(if (dark) "#FFFFFF" else "#212121"),
                textHaloColor(if (dark) "#000000" else "#FFFFFF"),
                textHaloWidth(1.5f),
            ),
    )
}

/** Fades every saint but [selectedId] and labels its points; null shows all saints alike. */
private fun applySelection(style: Style, selectedId: String?) {
    val pointsAndLines = MapStyling.linePatterns.indices.map(::lineLayerId)
    if (selectedId == null) {
        pointsAndLines.forEach { id -> style.getLayer(id)?.setProperties(lineOpacity(1f)) }
        style.getLayer(POINTS_LAYER)?.setProperties(circleOpacity(toNumber(get("o"))), circleStrokeOpacity(1f))
        (style.getLayer(DATES_LAYER) as? SymbolLayer)?.setFilter(all(eq(get("k"), literal(MapStyling.KIND_POINT)), has("d")))
        (style.getLayer(LABELS_LAYER) as? SymbolLayer)?.setFilter(literal(false))
        return
    }
    val isSelected = eq(get("sid"), literal(selectedId))
    val alpha = switchCase(isSelected, literal(1f), literal(FADED))
    pointsAndLines.forEach { id -> style.getLayer(id)?.setProperties(lineOpacity(alpha)) }
    style.getLayer(POINTS_LAYER)?.setProperties(
        circleOpacity(product(toNumber(get("o")), alpha)),
        circleStrokeOpacity(alpha),
    )
    // The selected saint's dates are in its labels; the others' would only add clutter.
    (style.getLayer(DATES_LAYER) as? SymbolLayer)?.setFilter(all(eq(get("k"), literal(MapStyling.KIND_POINT)), has("d"), neq(get("sid"), literal(selectedId))))
    (style.getLayer(LABELS_LAYER) as? SymbolLayer)?.setFilter(all(eq(get("k"), literal(MapStyling.KIND_POINT)), isSelected))
}

/**
 * Churches and monasteries at street zoom, in both themes (decision 57): the dark style draws
 * no points of interest, and the light one only from zoom 15. The map data has no religion
 * field, so every place of worship shows, with the style's neutral icon, under the saints' layers.
 */
private fun addChurchLayer(style: Style, dark: Boolean) {
    style.addLayerBelow(
        SymbolLayer(CHURCH_LAYER, MAP_DATA_SOURCE)
            .withSourceLayer("poi")
            .withFilter(
                any(
                    eq(get("class"), literal("place_of_worship")),
                    eq(get("subclass"), literal("monastery")),
                ),
            )
            .withProperties(
                iconImage("place_of_worship"),
                textField(coalesce(get("name:el"), get("name:nonlatin"), get("name"))),
                textFont(arrayOf("Noto Sans Regular")),
                textSize(12f),
                textAnchor(Property.TEXT_ANCHOR_TOP),
                textOffset(arrayOf(0f, 0.8f)),
                textMaxWidth(9f),
                textOptional(true),
                textColor(if (dark) "#E0E0E0" else "#424242"),
                textHaloColor(if (dark) "#000000" else "#FFFFFF"),
                textHaloWidth(1f),
            ),
        lineLayerId(0),
    )
    style.getLayer(CHURCH_LAYER)?.minZoom = CHURCH_MIN_ZOOM
}

/** Shared places: a ring with the number of saints, above the saints' markers (decision 71). */
private fun addSharedLayers(style: Style, dark: Boolean) {
    val fill = if (dark) "#212121" else "#FFFFFF"
    val ink = if (dark) "#FFFFFF" else "#212121"
    style.addLayer(
        CircleLayer(SHARED_LAYER, SHARED_SOURCE).withProperties(
            circleColor(fill),
            circleRadius(11f),
            circleStrokeColor(ink),
            circleStrokeWidth(2.5f),
        ),
    )
    style.addLayer(
        SymbolLayer(SHARED_COUNT_LAYER, SHARED_SOURCE).withProperties(
            textField(get("n")),
            textFont(arrayOf("Noto Sans Regular")),
            textSize(11f),
            textColor(ink),
            textAllowOverlap(true),
            textIgnorePlacement(true),
        ),
    )
}

private fun addPendingLayer(style: Style) {
    style.addSource(GeoJsonSource(PENDING_SOURCE, EMPTY_COLLECTION))
    style.addLayer(
        CircleLayer(PENDING_LAYER, PENDING_SOURCE).withProperties(
            circleColor("#FFFFFF"),
            circleOpacity(0.9f),
            circleRadius(PENDING_RADIUS),
            circleStrokeColor("#212121"),
            circleStrokeWidth(2.5f),
        ),
    )
}

private fun fitCamera(map: MapLibreMap, saints: List<SaintPlaces>, padding: Int) =
    fitCamera(map, saints, intArrayOf(padding, padding, padding, padding))

/** Frames every point of [saints] inside [padding] (left, top, right, bottom); [animate] glides there (decision 73). */
private fun fitCamera(map: MapLibreMap, saints: List<SaintPlaces>, padding: IntArray, animate: Boolean = false) {
    val points = saints.flatMap { saint -> saint.points.map { LatLng(it.lat, it.lon) } }
    val camera = when {
        points.isEmpty() -> return
        // LatLngBounds needs two distinct points; uneven padding (room for a sheet) needs bounds to honour it.
        points.distinct().size == 1 && padding.distinct().size == 1 ->
            CameraPosition.Builder().target(points.first()).zoom(MAX_FIT_ZOOM).build()
        else -> {
            val corners = if (points.distinct().size == 1) {
                val at = points.first()
                listOf(LatLng(at.latitude - SINGLE_POINT_SPAN, at.longitude - SINGLE_POINT_SPAN), LatLng(at.latitude + SINGLE_POINT_SPAN, at.longitude + SINGLE_POINT_SPAN))
            } else {
                points
            }
            val bounds = LatLngBounds.Builder().includes(corners).build()
            val fitted = map.getCameraForLatLngBounds(bounds, padding) ?: return
            if (fitted.zoom > MAX_FIT_ZOOM) CameraPosition.Builder(fitted).zoom(MAX_FIT_ZOOM).build() else fitted
        }
    }
    if (animate) map.animateCamera(CameraUpdateFactory.newCameraPosition(camera), FLY_MILLIS) else map.cameraPosition = camera
}

/** OpenMapTiles marks national capitals with `capital = 2` in its place layer. */
private const val NATIONAL_CAPITAL = 2

/** A church (our church layer) or a country capital under [area], with its Greek name when the data has one. */
private fun tappedPlace(map: MapLibreMap, area: RectF): Pair<String, org.maplibre.geojson.Point>? {
    fun org.maplibre.geojson.Feature.namedPoint(): Pair<String, org.maplibre.geojson.Point>? {
        val point = geometry() as? org.maplibre.geojson.Point ?: return null
        val name = listOf("name:el", "name:nonlatin", "name")
            .firstNotNullOfOrNull { key -> if (hasNonNullValueForProperty(key)) getStringProperty(key) else null }
            ?.takeIf { it.isNotBlank() } ?: return null
        return name to point
    }
    map.queryRenderedFeatures(area, CHURCH_LAYER).firstNotNullOfOrNull { it.namedPoint() }?.let { return it }
    return map.queryRenderedFeatures(area)
        .filter { it.hasNonNullValueForProperty("capital") && it.getNumberProperty("capital")?.toInt() == NATIONAL_CAPITAL }
        .firstNotNullOfOrNull { it.namedPoint() }
}

/** Taps may land in a neighbouring world copy (longitude beyond ±180°). */
private fun Double.wrapLongitude(): Double = ((this + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
