package gr.orthodox.synaxarion.data

import gr.orthodox.synaxarion.data.model.SynaxarionEntryJson
import gr.orthodox.synaxarion.data.model.SynaxarionJsonFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GreekNormalizerTest {

    @Test
    fun `accented and unaccented greek normalize to the same text`() {
        assertEquals(GreekNormalizer.normalize("Άγιος Νικόλαος"), GreekNormalizer.normalize("αγιος νικολαος"))
        assertEquals("ΑΓΙΟΣ ΝΙΚΟΛΑΟΣ", GreekNormalizer.normalize("Άγιος Νικόλαος"))
    }

    @Test
    fun `diaeresis and final sigma are folded`() {
        assertEquals("ΠΡΩΤΕΙΝΗ", GreekNormalizer.normalize("πρωτεΐνη"))
        assertEquals("ΤΡΟΠΑΙΟΦΟΡΟΣ", GreekNormalizer.normalize("Τροπαιοφόρος"))
        assertEquals("ΣΑΣ", GreekNormalizer.normalize("σας"))
    }

    @Test
    fun `fts query turns words into prefix matches and drops punctuation`() {
        assertEquals("\"ΑΓΙΟΣ*\" \"ΝΙΚΟΛ*\"", GreekNormalizer.toFtsQuery("  άγιος, νικόλ "))
        // Quotes, operators and wildcards from the user are neutralized.
        assertEquals("\"ΒΑΣΙΛΕΙΟΣ*\" \"OR*\"", GreekNormalizer.toFtsQuery("\"Βασίλειος\" or*"))
        assertNull(GreekNormalizer.toFtsQuery("  -* ' "))
    }

    @Test
    fun `json parsing applies defaults and ignores unknown fields`() {
        val entry = SynaxarionJsonFormat.decodeFromString(
            SynaxarionEntryJson.serializer(),
            """{"id":"a","month":1,"day":2,"title":"Τ","futureField":true}""",
        )
        assertEquals(1, entry.rev)
        assertEquals(5, entry.rank)
        assertEquals("Τ", entry.toEntity().searchTitle)
    }
}
