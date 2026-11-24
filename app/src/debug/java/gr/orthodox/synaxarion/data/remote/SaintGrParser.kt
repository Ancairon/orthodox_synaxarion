package gr.orthodox.synaxarion.data.remote

/** A saint as listed on a saint.gr day page. */
data class SaintGrListing(val id: Int, val name: String, val iconUrl: String?)

/** What a saint.gr saint page adds: the text and, for movable feasts, the offset from Pascha. */
data class SaintGrPage(val summary: String, val body: String, val paschaOffset: Int?)

/**
 * Parses saint.gr's HTML (debug builds only). The markup is regular and server-rendered, so
 * targeted regular expressions are enough; there is no HTML library dependency.
 */
object SaintGrParser {

    private val listingItem = Regex(
        """<a style="text-decoration:none;" href="/(\d+)/saint\.aspx">.*?<img src="([^"]*)"[^>]*alt="([^"]*)"""",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val feastType = Regex("""Τύπος εορτής:</td>\s*<td[^>]*>(.*?)</td>""", RegexOption.DOT_MATCHES_ALL)
    private val paschaDays = Regex("""(\d+)\s+ημέρ\S*\s+(μετά|πριν)""")
    private val tag = Regex("<[^>]+>")
    private val unfinishedTag = Regex("<[^>]*$")
    private val lineBreak = Regex("""<br\s*/?>|</p>""", RegexOption.IGNORE_CASE)
    private val spaces = Regex("""[ \t ]+""")
    private val BIOGRAPHY_ENDS = listOf("id=\"Related\"", "<h2", "<a id=\"contentPlaceHolder_lnkBack\"", "<footer", "<script")

    /** Bump when parsing changes, so texts cached by an older version are fetched again. */
    const val VERSION = 2

    private val numericEntity = Regex("""&#(x?)([0-9a-fA-F]+);""")

    /** Saints of the day, in page order. Only the "εορτάζουν" section is read, not the sidebars. */
    fun parseDay(html: String): List<SaintGrListing> {
        val start = html.indexOf("εορτάζουν:")
        if (start < 0) return emptyList()
        val end = html.indexOf("Προηγούμενη ημέρα", start).takeIf { it > 0 } ?: html.length
        return listingItem.findAll(html.substring(start, end))
            .map { m ->
                val (id, src, alt) = m.destructured
                SaintGrListing(id.toInt(), unescape(alt).trim(), iconUrl(src))
            }
            .distinctBy { it.id }
            .toList()
    }

    fun parseSaint(html: String): SaintGrPage {
        val type = feastType.find(html)?.groupValues?.get(1)?.let(::plainText).orEmpty()
        val offset = if (type.contains("Πάσχα")) {
            paschaDays.find(type)?.let { m ->
                val days = m.groupValues[1].toInt()
                if (m.groupValues[2] == "πριν") -days else days
            }
        } else {
            null
        }

        val bioStart = html.indexOf("id=\"Biography\"")
        val body = if (bioStart < 0) {
            ""
        } else {
            val from = html.indexOf('>', bioStart) + 1
            // The biography ends at the next section, or at the page's back link / footer / scripts
            // when there is no further section.
            val to = BIOGRAPHY_ENDS.map { html.indexOf(it, from) }
                .filter { it > 0 }
                .minOrNull() ?: html.length
            paragraphs(html.substring(from, to))
        }
        return SaintGrPage(summary = summaryOf(body), body = body, paschaOffset = offset)
    }

    /** Old-style icons have a larger version without the "s" suffix; newer ones only the small one. */
    private fun iconUrl(src: String): String? {
        if (src.contains("nophoto")) return null
        val absolute = if (src.startsWith("http")) src else "https://www.saint.gr$src"
        return if (absolute.contains("/photos/standard/")) absolute.replace(Regex("""s\.jpg$"""), ".jpg") else absolute
    }

    private fun paragraphs(fragment: String): String =
        // A cut can end inside a tag (e.g. `<div id="Related"`); drop that unfinished tag too.
        unescape(fragment.replace(lineBreak, "\n").replace(tag, "").replace(unfinishedTag, ""))
            .lines()
            .map { it.replace(spaces, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")

    /** First sentence(s) of the text, up to about 180 characters, for cards and the notification. */
    private fun summaryOf(body: String): String {
        val first = body.substringBefore("\n\n")
        if (first.length <= 180) return first
        val period = first.lastIndexOf('.', 180)
        if (period > 60) return first.substring(0, period + 1)
        val space = first.lastIndexOf(' ', 180).takeIf { it > 0 } ?: 180
        return first.substring(0, space).trimEnd() + "…"
    }

    private fun plainText(fragment: String): String = unescape(fragment.replace(tag, " ")).replace(spaces, " ").trim()

    private fun unescape(text: String): String =
        text.replace(numericEntity) { m ->
            val code = m.groupValues[2].toIntOrNull(if (m.groupValues[1].isEmpty()) 10 else 16)
            code?.let { String(Character.toChars(it)) } ?: m.value
        }
            .replace("&nbsp;", " ")
            .replace("&thinsp;", " ")
            .replace("&laquo;", "«")
            .replace("&raquo;", "»")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
}
