package gr.orthodox.synaxarion.data.remote

import java.time.LocalDate

/**
 * Optional on-demand content source. Release builds bind a no-op implementation; debug builds
 * bind a saint.gr implementation (docs/DESIGN.md, decisions 24–28).
 */
interface RemoteContentSource {

    /** True when the bundled sample seed and the sample data batches should be used. */
    val usesSampleData: Boolean

    /** Whether [date] can be fetched from the remote source. */
    fun covers(date: LocalDate): Boolean

    /** Fetches and caches the entries of [date] unless already cached. @throws java.io.IOException */
    suspend fun ensureDay(date: LocalDate)

    /** Fetches and caches the full text of an entry unless already cached. @throws java.io.IOException */
    suspend fun ensureEntryText(entryId: String)
}
