package gr.orthodox.synaxarion.calendar

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FastingTest {

    private val codes = mapOf(
        'N' to FastingLevel.NONE,
        'S' to FastingLevel.STRICT,
        'O' to FastingLevel.OIL_WINE,
        'F' to FastingLevel.FISH,
        'D' to FastingLevel.DAIRY,
        'X' to FastingLevel.FAST_FREE,
    )

    /** saint.gr's own fasting calendar, one letter per day (see the file's _comment). */
    private val reference: Map<Int, String> by lazy {
        val text = javaClass.classLoader!!.getResource("saint_gr_fasting.json")!!.readText()
        Json.parseToJsonElement(text).jsonObject.getValue("years").jsonObject
            .mapKeys { it.key.toInt() }
            .mapValues { it.value.jsonPrimitive.content }
    }

    @Test
    fun `matches saint gr for every day of every reference year`() {
        assertTrue("reference years", reference.size >= 30)
        val mismatches = mutableListOf<String>()
        for ((year, days) in reference) {
            var date = LocalDate.of(year, 1, 1)
            for (code in days) {
                val expected = codes.getValue(code)
                val actual = Fasting.level(date)
                if (actual != expected) mismatches += "$date (${date.dayOfWeek}): expected $expected, got $actual"
                date = date.plusDays(1)
            }
            assertEquals("days in $year", year + 1, date.year)
        }
        assertTrue(mismatches.take(20).joinToString("\n"), mismatches.isEmpty())
    }

    @Test
    fun `examples from 2026`() {
        assertEquals(FastingLevel.FISH, Fasting.level(LocalDate.of(2026, 11, 24))) // Nativity Fast weekday
        assertEquals(FastingLevel.OIL_WINE, Fasting.level(LocalDate.of(2026, 11, 25))) // St. Catherine on a Wednesday
        assertEquals(FastingLevel.STRICT, Fasting.level(LocalDate.of(2026, 2, 23))) // Clean Monday
        assertEquals(FastingLevel.FISH, Fasting.level(LocalDate.of(2026, 4, 5))) // Palm Sunday
        assertEquals(FastingLevel.DAIRY, Fasting.level(LocalDate.of(2026, 2, 18))) // Cheesefare Wednesday
        assertEquals(FastingLevel.FAST_FREE, Fasting.level(LocalDate.of(2026, 4, 17))) // Bright Friday
        assertEquals(FastingLevel.NONE, Fasting.level(LocalDate.of(2026, 7, 6))) // ordinary Monday
    }
}
