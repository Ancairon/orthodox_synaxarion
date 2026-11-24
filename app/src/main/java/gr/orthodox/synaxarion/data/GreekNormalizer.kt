package gr.orthodox.synaxarion.data

import java.text.Normalizer
import java.util.Locale

/**
 * Accent- and case-insensitive form of Greek (and Latin) text, used for both the
 * stored search columns and the search query, so "αγιος νικολαος" matches "Άγιος Νικόλαος".
 * SQLite's FTS tokenizers do not fold Greek case or accents, so this is done before indexing.
 */
object GreekNormalizer {

    private val combiningMarks = Regex("\\p{Mn}+")
    private val nonWord = Regex("[^\\p{L}\\p{N}]+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .uppercase(Locale.ROOT)

    /**
     * Turns free user input into an FTS4 MATCH expression: every word becomes a prefix
     * match and all words must match. Returns null when there is nothing to search.
     * Punctuation is dropped and each token is quoted, so user input can never form FTS
     * syntax (uppercased "or"/"and"/"not" would otherwise become operators).
     */
    fun toFtsQuery(input: String): String? {
        val tokens = normalize(input).split(nonWord).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "\"$it*\"" }
    }
}
