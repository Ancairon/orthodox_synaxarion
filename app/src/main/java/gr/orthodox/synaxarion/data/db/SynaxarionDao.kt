package gr.orthodox.synaxarion.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Rows that may occur on a date: fixed rows for that month/day (plus Feb 29 rows on Feb 28),
 * the movable rows for that Pascha offset, and every rule-based row (Sunday windows,
 * transfers). OrthodoxCalendarCalculator makes the final decision; rule-based rows are few.
 */
private const val CANDIDATES_SQL = """
    SELECT * FROM synaxaria
    WHERE (month = :month AND day = :day)
       OR (month = 2 AND day = 29 AND :month = 2 AND :day = 28)
       OR paschaOffset = :paschaOffset
       OR sundayWithinDays IS NOT NULL
       OR beforePaschaMoveTo IS NOT NULL
    ORDER BY rank, title
"""

data class EntryKey(val rowId: Long, val revision: Int)

/** Counts of what a merge changed. */
data class MergeResult(val inserted: Int, val updated: Int)

@Dao
interface SynaxarionDao {

    @Query(CANDIDATES_SQL)
    fun observeCandidates(month: Int, day: Int, paschaOffset: Int): Flow<List<SynaxarionEntity>>

    @Query(CANDIDATES_SQL)
    suspend fun getCandidates(month: Int, day: Int, paschaOffset: Int): List<SynaxarionEntity>

    @Query("SELECT * FROM synaxaria WHERE entryId = :entryId")
    suspend fun getByEntryId(entryId: String): SynaxarionEntity?

    @Query("SELECT * FROM synaxaria WHERE entryId = :entryId")
    fun observeByEntryId(entryId: String): Flow<SynaxarionEntity?>

    @Query(
        """
        SELECT synaxaria.* FROM synaxaria
        JOIN synaxaria_fts ON synaxaria.rowId = synaxaria_fts.rowid
        WHERE synaxaria_fts MATCH :ftsQuery
        ORDER BY synaxaria.rank, synaxaria.title
        LIMIT :limit
        """,
    )
    suspend fun search(ftsQuery: String, limit: Int = 100): List<SynaxarionEntity>

    @Query("SELECT DISTINCT iconUrl FROM synaxaria WHERE iconUrl IS NOT NULL")
    suspend fun iconUrls(): List<String>

    /** Removes sample entries an older release seeded; saint.gr entries keep their prefix (decision 79). */
    @Query("DELETE FROM synaxaria WHERE entryId NOT LIKE 'saintgr-%'")
    suspend fun deleteSampleEntries(): Int

    @Query("SELECT COUNT(*) FROM synaxaria")
    fun observeCount(): Flow<Int>

    @Query("SELECT rowId, revision FROM synaxaria WHERE entryId = :entryId")
    suspend fun keyOf(entryId: String): EntryKey?

    /** Append: an existing entryId is left untouched and -1 is returned. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: SynaxarionEntity): Long

    @Update
    suspend fun update(entity: SynaxarionEntity)

    /**
     * Append-only merge: new entries are inserted; an existing entry is replaced only by a
     * higher revision. Nothing is ever deleted. Runs as one transaction per call.
     */
    @Transaction
    suspend fun merge(entities: List<SynaxarionEntity>): MergeResult {
        var inserted = 0
        var updated = 0
        for (entity in entities) {
            if (insertIgnore(entity) != -1L) {
                inserted++
                continue
            }
            val existing = keyOf(entity.entryId) ?: continue
            if (entity.revision > existing.revision) {
                update(entity.copy(rowId = existing.rowId))
                updated++
            }
        }
        return MergeResult(inserted, updated)
    }
}
