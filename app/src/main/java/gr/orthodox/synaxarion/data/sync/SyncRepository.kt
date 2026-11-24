package gr.orthodox.synaxarion.data.sync

import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.model.SynaxarionBatch
import gr.orthodox.synaxarion.data.model.SynaxarionJsonFormat
import gr.orthodox.synaxarion.data.model.SyncManifest
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncOutcome {
    data object UpToDate : SyncOutcome
    data class Updated(val batchesApplied: Int, val inserted: Int, val updated: Int) : SyncOutcome
}

/**
 * Append-only sync: reads the remote manifest, downloads only batches newer than
 * `lastSyncedBatchVersion`, and merges each one in its own transaction. The stored
 * version advances after every batch, so an interrupted sync resumes where it stopped.
 */
@Singleton
class SyncRepository @Inject constructor(
    private val httpClient: OkHttpClient,
    private val dao: SynaxarionDao,
    private val settings: SettingsRepository,
) {
    /** @throws IOException on network or HTTP errors; parse errors surface as SerializationException. */
    suspend fun sync(manifestUrl: String): SyncOutcome {
        val baseUrl = manifestUrl.toHttpUrl()
        val manifest = SynaxarionJsonFormat.decodeFromString(SyncManifest.serializer(), fetch(baseUrl))
        val lastSynced = settings.currentSyncState().lastSyncedBatchVersion

        val pending = manifest.batches
            .filter { it.version in (lastSynced + 1)..manifest.latestBatch }
            .sortedBy { it.version }

        var inserted = 0
        var updated = 0
        for (ref in pending) {
            val batchUrl = baseUrl.resolve(ref.path) ?: throw IOException("Invalid batch path: ${ref.path}")
            val batch = SynaxarionJsonFormat.decodeFromString(SynaxarionBatch.serializer(), fetch(batchUrl))
            val result = dao.merge(batch.entries.map { it.toEntity() })
            inserted += result.inserted
            updated += result.updated
            settings.setLastSyncedBatchVersion(ref.version)
        }

        settings.setLastSyncEpochMillis(System.currentTimeMillis())
        return if (pending.isEmpty()) SyncOutcome.UpToDate else SyncOutcome.Updated(pending.size, inserted, updated)
    }

    private suspend fun fetch(url: HttpUrl): String = withContext(Dispatchers.IO) {
        httpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            response.body.string()
        }
    }
}
