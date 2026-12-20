package gr.orthodox.synaxarion.data.places

import kotlinx.coroutines.flow.Flow

/**
 * Local edits not yet in the published `places.json` (decision 43). Release builds bind an
 * empty source; debug builds bind the editor's draft store.
 */
interface PlacesDrafts {
    /** Drafted saints by id; they replace the published record of the same id. */
    val drafts: Flow<Map<String, SaintPlaces>>
}
