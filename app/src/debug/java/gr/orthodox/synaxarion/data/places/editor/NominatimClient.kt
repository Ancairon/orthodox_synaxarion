package gr.orthodox.synaxarion.data.places.editor

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class PlaceSearchResult(val name: String, val description: String, val lat: Double, val lon: Double)

/**
 * Place search through OSM Nominatim (decision 36). Its usage policy asks for at most one request
 * per second and an identifying User-Agent; searches run only on an explicit submit.
 */
@Singleton
class NominatimClient @Inject constructor(private val httpClient: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private var lastRequestAt = 0L

    /** @throws IOException on network or HTTP errors. */
    suspend fun search(query: String): List<PlaceSearchResult> = mutex.withLock {
        val wait = lastRequestAt + MIN_INTERVAL_MS - SystemClock.elapsedRealtime()
        if (wait > 0) delay(wait)
        lastRequestAt = SystemClock.elapsedRealtime()
        val url = ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("limit", "8")
            .addQueryParameter("accept-language", "el")
            .build()
        val text = withContext(Dispatchers.IO) {
            httpClient.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Nominatim ${response.code}")
                response.body.string()
            }
        }
        json.parseToJsonElement(text).jsonArray.mapNotNull { element ->
            val item = element.jsonObject
            val lat = item["lat"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val lon = item["lon"]?.jsonPrimitive?.content?.toDoubleOrNull() ?: return@mapNotNull null
            val display = item["display_name"]?.jsonPrimitive?.content.orEmpty()
            val name = item["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: display.substringBefore(',')
            PlaceSearchResult(name, display, lat, lon)
        }
    }

    private companion object {
        const val ENDPOINT = "https://nominatim.openstreetmap.org/search"
        const val USER_AGENT = "OrthodoxSynaxarion/1.0 (gr.orthodox.synaxarion; places editor)"
        const val MIN_INTERVAL_MS = 1_100L
    }
}
