package gr.orthodox.synaxarion.data.namedays

import gr.orthodox.synaxarion.data.model.SynaxarionJsonFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Runs against the bundled asset (decisions 66–68). */
class NamedaysTest {

    private val file: NamedaysFile = SynaxarionJsonFormat.decodeFromString(
        NamedaysFile.serializer(),
        File("src/main/assets/namedays.json").readText(),
    )

    private fun on(year: Int, month: Int, day: Int) = DayNamedays.on(file, LocalDate.of(year, month, day))

    @Test
    fun `every group has names and exactly one rule`() {
        assertTrue(file.groups.all { it.names.isNotEmpty() && it.names.all(String::isNotBlank) && it.rule() != null })
    }

    @Test
    fun `fixed namedays`() {
        assertTrue("Νικόλαος" in on(2026, 12, 6).mainNames)
        assertTrue("Βασίλειος" in on(2026, 1, 1).mainNames)
        assertTrue("Ιγνάτιος" in on(2026, 12, 20).mainNames)
    }

    @Test
    fun `st george and st mark follow pascha`() {
        // 2026: Pascha April 12 -> both on their own day.
        assertTrue("Γεώργιος" in on(2026, 4, 23).mainNames)
        assertTrue("Μάρκος" in on(2026, 4, 25).mainNames)
        // 2022: Pascha April 24 -> Bright Monday and Bright Tuesday.
        assertFalse("Γεώργιος" in on(2022, 4, 23).mainNames)
        assertTrue("Γεώργιος" in on(2022, 4, 25).mainNames)
        assertTrue("Μάρκος" in on(2022, 4, 26).mainNames)
    }

    @Test
    fun `movable namedays and all saints`() {
        // 2026: Pascha April 12.
        assertTrue("Αναστάσιος" in on(2026, 4, 12).mainNames)
        assertTrue("Θωμάς" in on(2026, 4, 19).mainNames)
        val allSaints = on(2026, 6, 7)
        assertTrue(allSaints.allSaints)
        assertFalse(allSaints.isEmpty)
    }

    @Test
    fun `upstream truncation is repaired`() {
        val names = file.groups.flatMap { it.names }.toSet()
        assertTrue("Νεφέλη" in names)
        assertFalse("Νεφέλ" in names)
        assertFalse("Λάζο" in names)
    }

    @Test
    fun `main names do not repeat`() {
        val main = on(2026, 12, 25).mainNames
        assertEquals(main.distinct(), main)
    }
}
