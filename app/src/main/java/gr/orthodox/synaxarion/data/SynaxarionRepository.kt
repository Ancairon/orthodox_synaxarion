package gr.orthodox.synaxarion.data

import android.content.Context
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.data.db.rule
import gr.orthodox.synaxarion.data.model.SynaxarionBatch
import gr.orthodox.synaxarion.data.model.SynaxarionJsonFormat
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.remote.RemoteContentSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class SearchResult(
    val entry: SynaxarionEntity,
    /** When the entry is commemorated in the reference year (for the date badge). */
    val date: LocalDate?,
)

@Singleton
class SynaxarionRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: SynaxarionDao,
    private val settings: SettingsRepository,
    private val remoteContent: RemoteContentSource,
) {
    private val seedMutex = Mutex()

    fun observeDay(date: LocalDate): Flow<List<SynaxarionEntity>> {
        val offset = OrthodoxCalendarCalculator.paschaOffset(date)
        return dao.observeCandidates(date.monthValue, date.dayOfMonth, offset)
            .map { rows -> rows.filterOccurringOn(date) }
    }

    suspend fun getDay(date: LocalDate): List<SynaxarionEntity> {
        val offset = OrthodoxCalendarCalculator.paschaOffset(date)
        return dao.getCandidates(date.monthValue, date.dayOfMonth, offset).filterOccurringOn(date)
    }

    fun observeEntry(entryId: String): Flow<SynaxarionEntity?> = dao.observeByEntryId(entryId)

    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun search(query: String, referenceYear: Int): List<SearchResult> {
        val ftsQuery = GreekNormalizer.toFtsQuery(query) ?: return emptyList()
        return dao.search(ftsQuery).map { entry ->
            SearchResult(entry, entry.rule()?.let { OrthodoxCalendarCalculator.dateInYear(it, referenceYear) })
        }
    }

    /**
     * Loads the bundled seed file once per SEED_VERSION. Uses the same append-only merge
     * as remote sync, so a newer seed never overwrites newer synced revisions.
     */
    suspend fun ensureSeeded() = seedMutex.withLock {
        // Builds with a remote content source show only that content (decision 25). Release 1.0.0
        // seeded samples before it read saint.gr; they would otherwise sit among its saints (decision 79).
        if (!remoteContent.usesSampleData) {
            dao.deleteSampleEntries()
            return@withLock
        }
        if (settings.currentSyncState().seedVersion >= SEED_VERSION) return@withLock
        val batch = withContext(Dispatchers.IO) {
            context.assets.open(SEED_ASSET).bufferedReader().use { it.readText() }
        }.let { SynaxarionJsonFormat.decodeFromString(SynaxarionBatch.serializer(), it) }
        dao.merge(batch.entries.map { it.toEntity() })
        settings.setSeedVersion(SEED_VERSION)
    }

    private fun List<SynaxarionEntity>.filterOccurringOn(date: LocalDate) =
        filter { entry -> entry.rule()?.let { OrthodoxCalendarCalculator.occursOn(it, date) } == true }

    companion object {
        const val SEED_ASSET = "seed_synaxaria.json"

        /** Bump when assets/seed_synaxaria.json changes so existing installs merge it again. */
        const val SEED_VERSION = 1
    }
}
