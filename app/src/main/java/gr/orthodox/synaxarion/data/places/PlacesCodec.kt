package gr.orthodox.synaxarion.data.places

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The whole `places.json` file. */
@Serializable
data class PlacesFile(val saints: List<SaintPlaces> = emptyList())

/**
 * Reads and writes `places.json`. The written form keeps one saint per line, sorted by id, so
 * that edits to different saints touch different lines and merge cleanly in git (decision 33).
 */
object PlacesCodec {

    private val reader = Json { ignoreUnknownKeys = true }
    private val writer = Json { encodeDefaults = false; explicitNulls = false }

    fun decode(text: String): List<SaintPlaces> =
        if (text.isBlank()) emptyList() else reader.decodeFromString(PlacesFile.serializer(), text).saints

    fun encode(saints: Collection<SaintPlaces>): String {
        val lines = saints.sortedBy { it.id }.map { writer.encodeToString(SaintPlaces.serializer(), it) }
        return if (lines.isEmpty()) {
            "{\"saints\": []}\n"
        } else {
            lines.joinToString(separator = ",\n", prefix = "{\"saints\": [\n", postfix = "\n]}\n")
        }
    }
}
