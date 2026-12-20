package gr.orthodox.synaxarion.data.places

import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PlacesQueriesTest {

    private val point = PlacePoint(PointType.END, "Μύρα", 36.26, 29.98, death = DeathManner.PEACE)
    private val nicholas = SaintPlaces(id = "n", title = "Νικόλαος", month = 12, day = 6, points = listOf(point))
    private val basil = SaintPlaces(id = "b", title = "Βασίλειος", month = 1, day = 1, points = listOf(point))
    private val noPoints = SaintPlaces(id = "e", title = "Χωρίς σημεία", month = 12, day = 6)
    private val pentecost = SaintPlaces(id = "p", title = "Πεντηκοστή", paschaOffset = 49, points = listOf(point))
    private val all = listOf(nicholas, basil, noPoints, pentecost)

    @Test
    fun `fixed date, and saints without points are left out`() {
        assertEquals(listOf(nicholas), all.onDate(LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun `movable date follows Pascha`() {
        val pentecost2027 = OrthodoxCalendarCalculator.pascha(2027).plusDays(49)
        assertEquals(listOf(pentecost), all.onDate(pentecost2027))
    }

    @Test
    fun `range across the new year`() {
        val result = all.inRange(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 5))
        assertEquals(setOf(nicholas, basil), result.toSet())
    }

    @Test
    fun `reversed range is accepted`() {
        assertEquals(listOf(nicholas), all.inRange(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 6)))
    }

    @Test
    fun `range outside every commemoration is empty`() {
        assertEquals(emptyList<SaintPlaces>(), all.inRange(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 2)))
    }
}
