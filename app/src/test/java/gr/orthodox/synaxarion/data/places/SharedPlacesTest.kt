package gr.orthodox.synaxarion.data.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPlacesTest {

    private fun saint(id: String, vararg points: PlacePoint) = SaintPlaces(id = id, title = id, points = points.toList())
    private fun at(name: String, lat: Double, lon: Double) = PlacePoint(PointType.VISITED, name, lat, lon)

    private val constantinople = at("Κωνσταντινούπολη", 41.006381, 28.9758715)

    @Test
    fun `a place used by three saints is shared, two is not`() {
        val rome = at("Ρώμη", 41.89, 12.48)
        val saints = listOf(
            saint("a", constantinople, rome),
            saint("b", constantinople, rome),
            saint("c", constantinople),
        )
        val shared = saints.sharedPlaces()
        assertEquals(listOf("Κωνσταντινούπολη"), shared.map { it.name })
        assertEquals(listOf("a", "b", "c"), shared.single().saints.map { it.id })
    }

    @Test
    fun `a saint passing twice counts once`() {
        val saints = listOf(saint("a", constantinople, constantinople), saint("b", constantinople))
        assertTrue(saints.sharedPlaces().isEmpty())
    }

    @Test
    fun `same name nearby merges, far away or other names do not`() {
        val saints = listOf(
            saint("a", constantinople),
            // ~9.5 km away (another geocode of the city), different spacing and case: same place.
            saint("b", at(" κωνσταντινούπολη ", 41.0707456, 29.0509414)),
            // A shrine inside the city keeps its own name (decision 71, option A).
            saint("c", at("Πατριαρχείο Κωνσταντινουπόλεως", 41.029, 28.951)),
            // Same name, other continent.
            saint("d", at("Κωνσταντινούπολη", 10.0, 10.0)),
        )
        assertTrue(saints.sharedPlaces().isEmpty())
        val withThird = saints + saint("e", constantinople)
        assertEquals(listOf("a", "b", "e"), withThird.sharedPlaces().single().saints.map { it.id })
    }
}
