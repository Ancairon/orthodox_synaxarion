package gr.orthodox.synaxarion.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import gr.orthodox.synaxarion.calendar.FeastRule

/**
 * One synaxarion entry. `entryId` is the stable id from the data files; `rowId` is an
 * explicit integer key because the FTS table references rows by rowid, and an implicit
 * rowid could be renumbered by VACUUM.
 */
@Entity(
    tableName = "synaxaria",
    indices = [
        Index(value = ["entryId"], unique = true),
        Index(value = ["month", "day"]),
        Index(value = ["paschaOffset"]),
    ],
)
data class SynaxarionEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val entryId: String,
    val revision: Int,
    val month: Int?,
    val day: Int?,
    val paschaOffset: Int?,
    val sundayWithinDays: Int?,
    val beforePaschaMoveTo: Int?,
    val title: String,
    val summary: String,
    val body: String,
    val rank: Int,
    val source: String?,
    /** Normalized copies used only by the FTS index (see GreekNormalizer). */
    val searchTitle: String,
    val searchText: String,
    /** Remote icon URL (schema v2); the stored copy is resolved by IconStore. */
    val iconUrl: String? = null,
)

/** Kept outside the entity so Room does not treat it as a column. */
fun SynaxarionEntity.rule(): FeastRule? =
    FeastRule.from(month, day, paschaOffset, sundayWithinDays, beforePaschaMoveTo)

/** External-content FTS4 index over the normalized columns; Room keeps it in sync with triggers. */
@Fts4(contentEntity = SynaxarionEntity::class)
@Entity(tableName = "synaxaria_fts")
data class SynaxarionFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val searchTitle: String,
    val searchText: String,
)
