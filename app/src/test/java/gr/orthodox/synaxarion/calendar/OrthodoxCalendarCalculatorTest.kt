package gr.orthodox.synaxarion.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class OrthodoxCalendarCalculatorTest {

    private val calc = OrthodoxCalendarCalculator

    @Test
    fun `pascha matches published Orthodox dates`() {
        val known = mapOf(
            2020 to LocalDate.of(2020, 4, 19),
            2021 to LocalDate.of(2021, 5, 2),
            2022 to LocalDate.of(2022, 4, 24),
            2023 to LocalDate.of(2023, 4, 16),
            2024 to LocalDate.of(2024, 5, 5),
            2025 to LocalDate.of(2025, 4, 20),
            2026 to LocalDate.of(2026, 4, 12),
            2027 to LocalDate.of(2027, 5, 2),
            2028 to LocalDate.of(2028, 4, 16),
            2029 to LocalDate.of(2029, 4, 8),
            2030 to LocalDate.of(2030, 4, 28),
        )
        known.forEach { (year, expected) -> assertEquals("Pascha $year", expected, calc.pascha(year)) }
    }

    @Test
    fun `pascha is always a Sunday between April 4 and May 8 across the supported range`() {
        for (year in calc.MIN_YEAR..calc.MAX_YEAR) {
            val p = calc.pascha(year)
            assertEquals("$year", DayOfWeek.SUNDAY, p.dayOfWeek)
            assertTrue("$year: $p", !p.isBefore(LocalDate.of(year, 4, 4)) && !p.isAfter(LocalDate.of(year, 5, 8)))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `pascha rejects years outside the supported range`() {
        calc.pascha(2100)
    }

    @Test
    fun `movable feasts are offsets from pascha`() {
        // Pascha 2026 = April 12
        assertEquals(LocalDate.of(2026, 2, 23), calc.dateInYear(FeastRule.Movable(-48), 2026)) // Clean Monday
        assertEquals(LocalDate.of(2026, 5, 21), calc.dateInYear(FeastRule.Movable(39), 2026)) // Ascension
        assertEquals(LocalDate.of(2026, 5, 31), calc.dateInYear(FeastRule.Movable(49), 2026)) // Pentecost
        assertEquals(LocalDate.of(2026, 6, 7), calc.dateInYear(FeastRule.Movable(56), 2026)) // All Saints
        assertEquals(-48, calc.paschaOffset(LocalDate.of(2026, 2, 23)))
    }

    @Test
    fun `st george moves to bright monday when it falls before pascha`() {
        val george = FeastRule.FixedWithTransfer(4, 23, 1)
        // 2024: Pascha May 5, so April 23 is in Holy Week -> Bright Monday May 6.
        assertEquals(LocalDate.of(2024, 5, 6), calc.dateInYear(george, 2024))
        assertFalse(calc.occursOn(george, LocalDate.of(2024, 4, 23)))
        // 2026: Pascha April 12, so April 23 stays.
        assertEquals(LocalDate.of(2026, 4, 23), calc.dateInYear(george, 2026))
        // 2028: Pascha April 16 -> stays on April 23.
        assertEquals(LocalDate.of(2028, 4, 23), calc.dateInYear(george, 2028))
        // 2006: Pascha is April 23 itself -> Bright Monday April 24.
        assertEquals(LocalDate.of(2006, 4, 24), calc.dateInYear(george, 2006))
    }

    @Test
    fun `st mark moves to bright tuesday when it falls before it`() {
        val mark = FeastRule.FixedWithTransfer(4, 25, 2)
        // 2022: Pascha April 24, so April 25 is Bright Monday (St George's) -> Bright Tuesday April 26.
        assertEquals(LocalDate.of(2022, 4, 26), calc.dateInYear(mark, 2022))
        // 2024: Pascha May 5 -> Bright Tuesday May 7.
        assertEquals(LocalDate.of(2024, 5, 7), calc.dateInYear(mark, 2024))
        // 2006: Pascha April 23, so April 25 is already Bright Tuesday.
        assertEquals(LocalDate.of(2006, 4, 25), calc.dateInYear(mark, 2006))
        // 2026: Pascha April 12 -> stays.
        assertEquals(LocalDate.of(2026, 4, 25), calc.dateInYear(mark, 2026))
    }

    @Test
    fun `sunday window picks the sunday inside the window`() {
        val forefathers = FeastRule.SundayInWindow(12, 11, 7)
        val d2026 = calc.dateInYear(forefathers, 2026)!!
        assertEquals(LocalDate.of(2026, 12, 13), d2026)
        for (year in 2000..2050) {
            val d = calc.dateInYear(forefathers, year)!!
            assertEquals(DayOfWeek.SUNDAY, d.dayOfWeek)
            assertTrue(d.dayOfMonth in 11..17 && d.monthValue == 12)
        }
        // A window shorter than a week may contain no Sunday.
        assertNull(calc.dateInYear(FeastRule.SundayInWindow(12, 14, 3), 2026)) // Dec 14-16 2026: Mon-Wed
    }

    @Test
    fun `feb 29 is read on feb 28 in non leap years`() {
        val cassian = FeastRule.Fixed(2, 29)
        assertEquals(LocalDate.of(2026, 2, 28), calc.dateInYear(cassian, 2026))
        assertEquals(LocalDate.of(2028, 2, 29), calc.dateInYear(cassian, 2028))
        assertFalse(calc.occursOn(cassian, LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun `seasons follow pascha and fixed fasts`() {
        // Pascha 2026 = April 12
        assertEquals(LiturgicalSeason.TRIODION, calc.season(LocalDate.of(2026, 2, 1))) // P-70
        assertEquals(LiturgicalSeason.GREAT_LENT, calc.season(LocalDate.of(2026, 2, 23))) // Clean Monday
        assertEquals(LiturgicalSeason.GREAT_LENT, calc.season(LocalDate.of(2026, 4, 5))) // Palm Sunday
        assertEquals(LiturgicalSeason.HOLY_WEEK, calc.season(LocalDate.of(2026, 4, 10))) // Holy Friday
        assertEquals(LiturgicalSeason.BRIGHT_WEEK, calc.season(LocalDate.of(2026, 4, 12)))
        assertEquals(LiturgicalSeason.PENTECOSTARION, calc.season(LocalDate.of(2026, 5, 31)))
        assertEquals(LiturgicalSeason.APOSTLES_FAST, calc.season(LocalDate.of(2026, 6, 8)))
        assertEquals(LiturgicalSeason.ORDINARY, calc.season(LocalDate.of(2026, 6, 29)))
        assertEquals(LiturgicalSeason.DORMITION_FAST, calc.season(LocalDate.of(2026, 8, 1)))
        assertEquals(LiturgicalSeason.ORDINARY, calc.season(LocalDate.of(2026, 8, 15)))
        assertEquals(LiturgicalSeason.NATIVITY_FAST, calc.season(LocalDate.of(2026, 11, 24)))
        assertEquals(LiturgicalSeason.DODECAEMERON, calc.season(LocalDate.of(2026, 12, 25)))
        assertEquals(LiturgicalSeason.DODECAEMERON, calc.season(LocalDate.of(2027, 1, 4)))
        assertEquals(LiturgicalSeason.ORDINARY, calc.season(LocalDate.of(2027, 1, 6)))
    }

    @Test
    fun `apostles fast does not exist when all saints is after june 28`() {
        // 2027: Pascha May 2, All Saints June 27, Apostles' Fast is only June 28.
        assertEquals(LiturgicalSeason.APOSTLES_FAST, calc.season(LocalDate.of(2027, 6, 28)))
        // 2024: Pascha May 5, All Saints June 30 -> June 28 is still Pentecostarion, no fast.
        assertEquals(LiturgicalSeason.PENTECOSTARION, calc.season(LocalDate.of(2024, 6, 28)))
        assertEquals(LiturgicalSeason.ORDINARY, calc.season(LocalDate.of(2024, 7, 1)))
    }

    @Test
    fun `rule mapping from storage fields`() {
        assertEquals(FeastRule.Movable(-48), FeastRule.from(null, null, -48, null, null))
        assertEquals(FeastRule.Fixed(12, 6), FeastRule.from(12, 6, null, null, null))
        assertEquals(FeastRule.SundayInWindow(12, 11, 7), FeastRule.from(12, 11, null, 7, null))
        assertEquals(FeastRule.FixedWithTransfer(4, 23, 1), FeastRule.from(4, 23, null, null, 1))
        assertNull(FeastRule.from(null, null, null, null, null))
    }
}
