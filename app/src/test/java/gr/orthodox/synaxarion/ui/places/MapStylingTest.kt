package gr.orthodox.synaxarion.ui.places

import gr.orthodox.synaxarion.data.places.DeathManner
import gr.orthodox.synaxarion.data.places.PlacePoint
import gr.orthodox.synaxarion.data.places.PointType
import gr.orthodox.synaxarion.data.places.SaintPlaces
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStylingTest {

    @Test
    fun `colour and pattern pairs differ for the first colours times patterns saints`() {
        val count = MapStyling.saintColors.size * MapStyling.linePatterns.size
        val styles = (0 until count).map { MapStyling.styleFor(it) }
        assertEquals(count, styles.toSet().size)
    }

    @Test
    fun `arcs start and end on the points and bow out between them`() {
        val a = PlacePoint(PointType.START, "A", lat = 0.0, lon = 0.0)
        val b = PlacePoint(PointType.END, "B", lat = 0.0, lon = 10.0)
        val path = MapStyling.arcedPath(listOf(a, b))
        assertEquals(0.0 to 0.0, path.first())
        assertEquals(10.0 to 0.0, path.last())
        // Halfway along an eastward leg the arc sits north of the straight line.
        val middle = path[path.size / 2]
        assertEquals(5.0, middle.first, 1e-9)
        assertTrue(middle.second > 1.0)
    }

    @Test
    fun `repeated points add no arc`() {
        val a = PlacePoint(PointType.START, "A", lat = 1.0, lon = 1.0)
        assertEquals(listOf(1.0 to 1.0), MapStyling.arcedPath(listOf(a, a)))
    }

    @Test
    fun `a saint whose points are all in one place gets no line`() {
        // A one-coordinate LineString made MapLibre reject every saint on the map (decision 60).
        val rome = PlacePoint(PointType.START, "Ρώμη", lat = 41.89, lon = 12.48)
        val saint = SaintPlaces(id = "s", title = "Σ", points = listOf(rome, rome.copy(type = PointType.END), rome.copy(type = PointType.RELICS)))
        val features = Json.parseToJsonElement(MapStyling.geoJson(listOf(saint)))
            .jsonObject.getValue("features").jsonArray.map { it.jsonObject }
        val geometries = features.map { it.getValue("geometry").jsonObject.getValue("type").jsonPrimitive.content }
        assertEquals(listOf("Point", "Point", "Point"), geometries)
    }

    @Test
    fun `every line has at least two distinct coordinates`() {
        fun p(lat: Double, lon: Double, type: PointType = PointType.VISITED) = PlacePoint(type, "x", lat, lon)
        val saints = listOf(
            SaintPlaces(id = "a", title = "A", points = listOf(p(1.0, 1.0), p(1.0, 1.0))),
            SaintPlaces(id = "b", title = "B", points = listOf(p(1.0, 1.0), p(2.0, 2.0), p(2.0, 2.0))),
            SaintPlaces(id = "c", title = "C", points = listOf(p(3.0, 3.0))),
        )
        val lines = Json.parseToJsonElement(MapStyling.geoJson(saints))
            .jsonObject.getValue("features").jsonArray.map { it.jsonObject.getValue("geometry").jsonObject }
            .filter { it.getValue("type").jsonPrimitive.content == "LineString" }
        assertEquals(1, lines.size)
        assertTrue(lines.all { it.getValue("coordinates").jsonArray.distinct().size >= 2 })
    }

    @Test
    fun `saint colours never use the manner-of-death colours`() {
        val reserved = setOf(MapStyling.PEACE, MapStyling.MARTYRDOM, MapStyling.UNKNOWN, MapStyling.RELICS)
        assertFalse(MapStyling.saintColors.any { it in reserved })
    }

    @Test
    fun `features carry line, point kinds and death colours`() {
        val saint = SaintPlaces(
            id = "s",
            title = "Σ",
            points = listOf(
                PlacePoint(PointType.START, "A", 1.0, 2.0),
                PlacePoint(PointType.END, "B", 3.0, 4.0, death = DeathManner.MARTYRDOM),
            ),
        )
        val single = SaintPlaces(id = "t", title = "Τ", points = listOf(PlacePoint(PointType.VISITED, "C", 5.0, 6.0)))
        val features = Json.parseToJsonElement(MapStyling.geoJson(listOf(saint, single)))
            .jsonObject.getValue("features").jsonArray.map { it.jsonObject }

        val kinds = features.map { it.getValue("properties").jsonObject.getValue("k").jsonPrimitive.content }
        // A line only for the saint with two points; one point feature per point.
        assertEquals(listOf(MapStyling.lineKind(0), "point", "point", "point"), kinds)

        val end = features[2].getValue("properties").jsonObject
        assertEquals(MapStyling.MARTYRDOM, end.getValue("c").jsonPrimitive.content)
        assertEquals(MapStyling.styleFor(0).color, end.getValue("s").jsonPrimitive.content)
        // GeoJSON order is longitude, latitude.
        assertEquals("[4.0,3.0]", features[2].getValue("geometry").jsonObject.getValue("coordinates").toString())
    }
}
