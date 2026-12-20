package gr.orthodox.synaxarion.ui.places

import gr.orthodox.synaxarion.data.places.DeathManner
import gr.orthodox.synaxarion.data.places.PlacePoint
import gr.orthodox.synaxarion.data.places.PointType
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.data.places.SharedPlace
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Map styling (decisions 45–46). Saint colours avoid the gold, red and grey reserved for the
 * manner of death, so an end marker never looks like another saint's line.
 */
object MapStyling {

    val saintColors = listOf("#1E88E5", "#8E24AA", "#00897B", "#3949AB", "#7CB342", "#D81B60", "#00ACC1", "#6D4C41")

    /** Line patterns: solid, dashed, dotted, dash-dot (dash and gap lengths in line widths). */
    val linePatterns: List<List<Number>?> = listOf(null, listOf(3, 2), listOf(0.5, 2), listOf(4, 2, 1, 2))

    // Light blue, so peace is not mistaken for the yellow of relics (decision 55).
    const val PEACE = "#4FC3F7"
    const val MARTYRDOM = "#C62828"
    const val UNKNOWN = "#9E9E9E"
    const val RELICS = "#FDD835"

    data class SaintStyle(val color: String, val pattern: Int)

    /**
     * Colour cycles first; the pattern shifts once per colour cycle, so the first
     * colours × patterns saints all differ in at least one of the two.
     */
    fun styleFor(index: Int): SaintStyle {
        val colors = saintColors.size
        return SaintStyle(saintColors[index % colors], (index + index / colors) % linePatterns.size)
    }

    fun deathColor(manner: DeathManner?): String = when (manner) {
        DeathManner.PEACE -> PEACE
        DeathManner.MARTYRDOM -> MARTYRDOM
        DeathManner.UNKNOWN, null -> UNKNOWN
    }

    const val KIND_POINT = "point"
    fun lineKind(pattern: Int) = "line$pattern"

    /**
     * One GeoJSON FeatureCollection with every saint's line and points. Each feature carries its
     * own colours and sizes, so the map layers only read properties. Points also carry their
     * place name ("n") and [label] ("l", reason and date) for the selected saint (decision 75).
     */
    fun geoJson(saints: List<SaintPlaces>, label: (PlacePoint) -> String = { "" }): String = buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            saints.forEachIndexed { index, saint ->
                val style = styleFor(index)
                val path = arcedPath(saint.points)
                // A line needs two distinct places; MapLibre rejects the whole collection otherwise (decision 60).
                if (path.distinct().size > 1) {
                    add(
                        feature(
                            geometry = buildJsonObject {
                                put("type", "LineString")
                                put("coordinates", JsonArray(path.map { (lon, lat) -> coordinates(lon, lat) }))
                            },
                            props = mapOf("sid" to saint.id, "k" to lineKind(style.pattern), "c" to style.color),
                        ),
                    )
                }
                saint.points.forEach { point ->
                    val (fill, fillOpacity, radius) = when (point.type) {
                        PointType.START -> Triple(style.color, 0.0, 6)
                        PointType.VISITED -> Triple(style.color, 1.0, 5)
                        PointType.END -> Triple(deathColor(point.death), 1.0, 8)
                        PointType.RELICS -> Triple(RELICS, 1.0, 7)
                    }
                    add(
                        feature(
                            geometry = buildJsonObject {
                                put("type", "Point")
                                put("coordinates", coordinates(point.lon, point.lat))
                            },
                            props = buildMap {
                                put("sid", saint.id)
                                put("k", KIND_POINT)
                                put("c", fill)
                                put("s", style.color)
                                put("o", fillOpacity)
                                put("r", radius)
                                point.date?.takeIf { it.isNotBlank() }?.let { put("d", it) }
                                put("n", point.name)
                                put("l", label(point))
                            },
                        ),
                    )
                }
            }
        }
    }.toString()

    /** Shared places as points carrying their index ("i") and number of saints ("n"). */
    fun sharedGeoJson(places: List<SharedPlace>): String = buildJsonObject {
        put("type", "FeatureCollection")
        putJsonArray("features") {
            places.forEachIndexed { index, place ->
                add(
                    feature(
                        geometry = buildJsonObject {
                            put("type", "Point")
                            put("coordinates", coordinates(place.lon, place.lat))
                        },
                        props = mapOf("i" to index, "n" to place.saints.size.toString()),
                    ),
                )
            }
        }
    }.toString()

    /** How far each leg bows out, as a share of its length. */
    private const val ARC_BEND = 0.2
    private const val ARC_STEPS = 32

    /**
     * The journey as smooth arcs, one per leg, all bowing to the same side of the direction of
     * travel (a flight-route look). Quadratic Bézier in lon/lat space, as (lon, lat) pairs.
     */
    fun arcedPath(points: List<PlacePoint>): List<Pair<Double, Double>> {
        if (points.isEmpty()) return emptyList()
        val path = mutableListOf(points.first().lon to points.first().lat)
        points.zipWithNext { a, b ->
            val dx = b.lon - a.lon
            val dy = b.lat - a.lat
            if (dx == 0.0 && dy == 0.0) return@zipWithNext
            // Control point: the leg's midpoint pushed sideways (perpendicular to the leg).
            val cx = (a.lon + b.lon) / 2 - dy * ARC_BEND * 2
            val cy = (a.lat + b.lat) / 2 + dx * ARC_BEND * 2
            for (step in 1..ARC_STEPS) {
                val t = step.toDouble() / ARC_STEPS
                val u = 1 - t
                path += (u * u * a.lon + 2 * u * t * cx + t * t * b.lon) to (u * u * a.lat + 2 * u * t * cy + t * t * b.lat)
            }
        }
        return path
    }

    private fun coordinates(lon: Double, lat: Double) = buildJsonArray {
        add(JsonPrimitive(lon))
        add(JsonPrimitive(lat))
    }

    private fun feature(geometry: kotlinx.serialization.json.JsonObject, props: Map<String, Any>) = buildJsonObject {
        put("type", "Feature")
        put("geometry", geometry)
        putJsonObject("properties") {
            props.forEach { (key, value) ->
                when (value) {
                    is String -> put(key, value)
                    is Number -> put(key, value)
                }
            }
        }
    }
}
