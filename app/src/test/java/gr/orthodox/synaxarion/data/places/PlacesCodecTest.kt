package gr.orthodox.synaxarion.data.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesCodecTest {

    private val nicholas = SaintPlaces(
        id = "saintgr-2",
        title = "Άγιος Νικόλαος",
        month = 12,
        day = 6,
        points = listOf(
            PlacePoint(PointType.START, "Πάταρα", 36.26, 29.31),
            PlacePoint(PointType.END, "Μύρα", 36.26, 29.98, note = "Επίσκοπος", death = DeathManner.PEACE),
            PlacePoint(PointType.RELICS, "Μπάρι", 41.13, 16.87, note = "Ανακομιδή"),
        ),
    )
    private val george = SaintPlaces(
        id = "saintgr-1",
        title = "Άγιος Γεώργιος",
        month = 4,
        day = 23,
        beforePaschaMoveTo = 1,
        points = listOf(PlacePoint(PointType.END, "Νικομήδεια", 40.77, 29.92, death = DeathManner.MARTYRDOM)),
    )

    @Test
    fun `round trip keeps every field`() {
        val decoded = PlacesCodec.decode(PlacesCodec.encode(listOf(nicholas, george)))
        assertEquals(listOf(george, nicholas), decoded)
    }

    @Test
    fun `relics points are stored as relics`() {
        assertTrue(PlacesCodec.encode(listOf(nicholas)).contains("\"type\":\"relics\""))
    }

    @Test
    fun `one saint per line, sorted by id`() {
        val lines = PlacesCodec.encode(listOf(nicholas, george)).trimEnd().lines()
        assertEquals("{\"saints\": [", lines.first())
        assertEquals("]}", lines.last())
        assertEquals(4, lines.size)
        assertTrue(lines[1].contains("\"id\":\"saintgr-1\""))
        assertTrue(lines[2].contains("\"id\":\"saintgr-2\""))
    }

    @Test
    fun `enums use the documented names and absent fields are omitted`() {
        val text = PlacesCodec.encode(listOf(george))
        assertTrue(text.contains("\"type\":\"end\""))
        assertTrue(text.contains("\"death\":\"martyrdom\""))
        assertTrue(!text.contains("paschaOffset"))
        assertTrue(!text.contains("note"))
    }

    @Test
    fun `empty file and unknown keys`() {
        assertEquals(emptyList<SaintPlaces>(), PlacesCodec.decode(PlacesCodec.encode(emptyList())))
        assertEquals(emptyList<SaintPlaces>(), PlacesCodec.decode(""))
        val future = """{"version": 2, "saints": [{"id": "x", "title": "Χ", "extra": true, "points": []}]}"""
        assertEquals(listOf(SaintPlaces(id = "x", title = "Χ")), PlacesCodec.decode(future))
    }

    @Test
    fun `dates round-trip and are left out when absent`() {
        val dated = PlacePoint(PointType.END, "Σεβάστεια", 39.75, 37.02, date = "περ. 304", death = DeathManner.MARTYRDOM)
        val saints = listOf(SaintPlaces(id = "x", title = "x", points = listOf(dated, dated.copy(date = null))))
        val text = PlacesCodec.encode(saints)
        assertTrue(text.contains("\"date\":\"περ. 304\""))
        assertEquals(1, Regex("\"date\"").findAll(text).count())
        assertEquals(saints, PlacesCodec.decode(text))
    }
}
