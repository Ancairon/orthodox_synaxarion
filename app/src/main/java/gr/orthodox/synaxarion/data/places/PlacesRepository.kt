package gr.orthodox.synaxarion.data.places

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import gr.orthodox.synaxarion.BuildConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saint places (decision 42): the published `places.json` kept as a file and held in memory,
 * with local drafts laid over it. Until a download exists, the copy bundled in the APK is used.
 */
@Singleton
class PlacesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
    drafts: PlacesDrafts,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val published = MutableStateFlow<Map<String, SaintPlaces>?>(null)
    private val file = File(context.filesDir, FILE_NAME)
    private val writeMutex = Mutex()

    init {
        scope.launch { published.compareAndSet(null, loadStored()) }
    }

    /** Every known saint by id, drafts included. */
    val places: Flow<Map<String, SaintPlaces>> =
        combine(published.filterNotNull(), drafts.drafts) { base, local -> base + local }

    fun observe(id: String): Flow<SaintPlaces?> = places.map { it[id] }

    /** Downloads `places.json` from next to the sync manifest (`data/places.json` in the repo). */
    suspend fun syncPublished() {
        val url = BuildConfig.MANIFEST_URL.toHttpUrl().resolve(FILE_NAME) ?: throw IOException("Invalid places URL")
        sync(url)
    }

    /**
     * Downloads `places.json`. A file that does not parse is rejected and the last good copy stays.
     * @throws IOException on network or HTTP errors.
     */
    suspend fun sync(url: HttpUrl) = withContext(Dispatchers.IO) {
        val text = httpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            response.body.string()
        }
        val saints = PlacesCodec.decode(text)
        writeMutex.withLock {
            val tmp = File(file.parentFile, "$FILE_NAME.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(file)) throw IOException("Could not replace $file")
            published.value = saints.associateBy { it.id }
        }
    }

    private fun loadStored(): Map<String, SaintPlaces> {
        if (file.exists()) {
            try {
                return PlacesCodec.decode(file.readText()).associateBy { it.id }
            } catch (e: Exception) {
                Log.w(TAG, "Stored places unreadable; using the bundled copy", e)
            }
        }
        return try {
            context.assets.open(FILE_NAME).bufferedReader().use { PlacesCodec.decode(it.readText()) }.associateBy { it.id }
        } catch (e: Exception) {
            Log.e(TAG, "Bundled places unreadable", e)
            emptyMap()
        }
    }

    companion object {
        const val FILE_NAME = "places.json"
        private const val TAG = "PlacesRepository"
    }
}
