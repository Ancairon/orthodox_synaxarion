package gr.orthodox.synaxarion.data

import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.db.SynaxarionDao
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.data.db.rule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    private val dao: SynaxarionDao,
) {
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
     * Release 1.0.0 seeded sample saints before it read saint.gr; they would otherwise sit among
     * its saints. Kept for installs updating from 1.0.0; to be dropped in a later release (decision 83).
     */
    suspend fun removeOldSamples() {
        dao.deleteSampleEntries()
    }

    private fun List<SynaxarionEntity>.filterOccurringOn(date: LocalDate) =
        filter { entry -> entry.rule()?.let { OrthodoxCalendarCalculator.occursOn(it, date) } == true }
}
