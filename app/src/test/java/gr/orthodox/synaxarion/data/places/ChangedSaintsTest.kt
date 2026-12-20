package gr.orthodox.synaxarion.data.places

import org.junit.Assert.assertEquals
import org.junit.Test

class ChangedSaintsTest {

    private fun saint(id: String, vararg names: String) = SaintPlaces(
        id = id,
        title = id,
        month = 12,
        day = 6,
        points = names.map { PlacePoint(type = PointType.VISITED, name = it, lat = 1.0, lon = 2.0) },
    )

    private fun of(vararg saints: SaintPlaces) = saints.associateBy { it.id }

    @Test
    fun `identical files report no change`() {
        assertEquals(0, changedSaints(of(saint("a", "Μύρα")), of(saint("a", "Μύρα"))))
    }

    @Test
    fun `added, edited and removed saints are each counted once`() {
        val old = of(saint("kept", "Ρώμη"), saint("edited", "290 92"), saint("removed", "Κιέβο"))
        val new = of(saint("kept", "Ρώμη"), saint("edited", "Μονή Στροφάδων"), saint("added", "Μόσχα"))
        assertEquals(3, changedSaints(old, new))
    }

    @Test
    fun `first download counts every saint`() {
        assertEquals(2, changedSaints(emptyMap(), of(saint("a"), saint("b"))))
    }
}
