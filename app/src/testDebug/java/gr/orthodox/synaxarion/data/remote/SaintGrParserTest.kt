package gr.orthodox.synaxarion.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixtures copy the structure of saint.gr's markup (Nov 2026) with short placeholder text. */
class SaintGrParserTest {

    private fun card(id: Int, img: String, name: String) =
        """<div class="w3-quarter w3-left-align w3-padding-4"> <a style="text-decoration:none;" href="/$id/saint.aspx">
           <div class="w3-border"> <div class="w3-left"> <img src="$img" class="w3-circle" alt="$name" title= "$name" /> </div>
           <div style="margin-left:100px;">$name </div> </div></a> </div>"""

    private val dayPage = """
        <a href="/3200/saint.aspx"><img src="/images/OsiosPaisios04b.jpg" alt="Sidebar" /></a>
        <h2 class="myHeading">Στις 24 Νοεμβρίου 2026 εορτάζουν:</h2>
        ${card(2987, "https://files.saint.gr/photos/standard/1124/AgiosKlimis01s.jpg", "Άγιος Κλήμης &amp; Πέτρος")}
        ${card(1759, "https://files.saint.gr/filesnew/04/1759/photos/Analipsi12s.jpg", "Της Αναλήψεως")}
        ${card(2625, "/images/nophoto.png", "Όσιος Μερκούριος ο νηστευτής")}
        <strong>Νηστεία - Επιτρέπεται το ψάρι</strong>
        <a href="/11/23/index.aspx">&#10094;</a>&nbsp;&nbsp;Προηγούμενη ημέρα
        <a style="text-decoration:none;" href="/9999/saint.aspx"><img src="/x.jpg" alt="Footer link" /></a>
    """

    @Test
    fun `day page lists only the day's saints in order`() {
        val saints = SaintGrParser.parseDay(dayPage)
        assertEquals(listOf(2987, 1759, 2625), saints.map { it.id })
        assertEquals("Άγιος Κλήμης & Πέτρος", saints[0].name)
    }

    @Test
    fun `icons use the large version only for the old url pattern`() {
        val saints = SaintGrParser.parseDay(dayPage)
        assertEquals("https://files.saint.gr/photos/standard/1124/AgiosKlimis01.jpg", saints[0].iconUrl)
        assertEquals("https://files.saint.gr/filesnew/04/1759/photos/Analipsi12s.jpg", saints[1].iconUrl)
        assertNull(saints[2].iconUrl)
    }

    private fun saintPage(type: String, bio: String) = """
        <table class="w3-table mySynopsisTable"><tbody>
        <tr><td class="w3-right-align mySynopsisTableLeft">Τύπος εορτής:</td><td class="mySynopsisTableRight">$type</td></tr>
        </tbody></table>
        <h2 class="w3-border-bottom w3-border-gray myHeading">Βιογραφία</h2>
        <p class="w3-center"><strong>Στίχος.</strong><br /></p><div class="myLink" id="Biography"><p class="myReadMore">$bio</p></div>
        <h2 class="w3-border-bottom w3-border-gray myHeading">Σχετικές συνδέσεις</h2>
    """

    @Test
    fun `fixed feast has no pascha offset and keeps paragraphs`() {
        val page = SaintGrParser.parseSaint(
            saintPage(
                "<strong>Σταθερή.</strong> Εορτάζει στις 24 Νοεμβρίου εκάστου έτους.",
                "Πρώτη παράγραφος.<br /><br />Δεύτερη &laquo;x&raquo; &#8220;y&#8221;.",
            ),
        )
        assertNull(page.paschaOffset)
        assertEquals("Πρώτη παράγραφος.", page.summary)
        assertTrue(page.body.startsWith("Πρώτη παράγραφος.\n\nΔεύτερη"))
        assertTrue(page.body.contains("“y”"))
    }

    @Test
    fun `pascha based feasts give signed offsets`() {
        val after = SaintGrParser.parseSaint(saintPage("<strong>Με βάση το Πάσχα.</strong> Εορτάζει 39 ημέρες μετά το Άγιο Πάσχα.", "x"))
        assertEquals(39, after.paschaOffset)
        val before = SaintGrParser.parseSaint(saintPage("<strong>Με βάση το Πάσχα.</strong> Εορτάζει 48 ημέρες πριν το Άγιο Πάσχα.", "x"))
        assertEquals(-48, before.paschaOffset)
    }

    @Test
    fun `biography without related section stops before the back link and footer`() {
        val html = """
            <div class="myLink" id="Biography"><p class="myReadMore">Ο Όσιος απεβίωσε ειρηνικά.</p></div><br /><br /> </div>
            <div style="text-align:center"><a id="contentPlaceHolder_lnkBack" href="javascript: history.go(-1)">Επιστροφή</a></div>
            <footer id="myFooter"><p>Ο παρών ιστοχώρος</p></footer><script>${'$'}readMoreJS.init({});</script>
        """
        assertEquals("Ο Όσιος απεβίωσε ειρηνικά.", SaintGrParser.parseSaint(html).body)
    }

    @Test
    fun `long first paragraph is shortened at a sentence`() {
        val first = "Α".repeat(100) + ". " + "Β".repeat(150) + "."
        val page = SaintGrParser.parseSaint(saintPage("Σταθερή.", first))
        assertEquals("Α".repeat(100) + ".", page.summary)
    }
}
