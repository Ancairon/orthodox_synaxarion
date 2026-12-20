package gr.orthodox.synaxarion.ui.places

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.data.places.inRange
import gr.orthodox.synaxarion.data.places.onDate
import gr.orthodox.synaxarion.data.places.withPoints
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** Which saints the full-screen map shows (decision 40). */
sealed interface MapFilter {
    data class Day(val date: LocalDate) : MapFilter
    data class Range(val start: LocalDate, val end: LocalDate) : MapFilter
    data object All : MapFilter
}

data class MapUiState(
    val filter: MapFilter,
    val saints: List<SaintPlaces>,
    /** Set when the map shows one saint only (opened from the reader). */
    val singleSaint: Boolean,
    val loading: Boolean = false,
)

@HiltViewModel
class MapViewModel @Inject constructor(
    places: PlacesRepository,
    private val synaxarion: SynaxarionRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val saintId: String? = savedStateHandle[MapActivity.EXTRA_SAINT_ID]
    private val initialDay: Long = savedStateHandle[MapActivity.EXTRA_EPOCH_DAY] ?: LocalDate.now().toEpochDay()

    // The filter is saved as three numbers so it survives process death.
    private val mode = savedStateHandle.getStateFlow(KEY_MODE, MODE_DAY)
    private val start = savedStateHandle.getStateFlow(KEY_START, initialDay)
    private val end = savedStateHandle.getStateFlow(KEY_END, initialDay)

    val uiState: StateFlow<MapUiState> =
        combine(places.places, mode, start, end) { all, mode, start, end ->
            val filter = when (mode) {
                MODE_RANGE -> MapFilter.Range(LocalDate.ofEpochDay(start), LocalDate.ofEpochDay(end))
                MODE_ALL -> MapFilter.All
                else -> MapFilter.Day(LocalDate.ofEpochDay(start))
            }
            val saints = if (saintId != null) {
                listOfNotNull(all[saintId]).withPoints()
            } else {
                when (filter) {
                    is MapFilter.Day -> orderedForDay(all.values.onDate(filter.date), filter.date)
                    is MapFilter.Range -> byCalendarOrder(all.values.inRange(filter.start, filter.end), filter.start.year)
                    MapFilter.All -> byCalendarOrder(all.values.withPoints(), LocalDate.now().year)
                }
            }
            MapUiState(filter, saints, singleSaint = saintId != null)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            MapUiState(MapFilter.Day(LocalDate.ofEpochDay(initialDay)), emptyList(), saintId != null, loading = true),
        )

    fun showDay(date: LocalDate) {
        val day = date.coerceIn(OrthodoxCalendarCalculator.MIN_DATE, OrthodoxCalendarCalculator.MAX_DATE).toEpochDay()
        savedStateHandle[KEY_START] = day
        savedStateHandle[KEY_END] = day
        savedStateHandle[KEY_MODE] = MODE_DAY
    }

    fun showRange(from: LocalDate, to: LocalDate) {
        savedStateHandle[KEY_START] = minOf(from, to).toEpochDay()
        savedStateHandle[KEY_END] = maxOf(from, to).toEpochDay()
        savedStateHandle[KEY_MODE] = MODE_RANGE
    }

    fun showAll() {
        savedStateHandle[KEY_MODE] = MODE_ALL
    }

    /** Whether the reader can open this saint (decision 44). */
    suspend fun existsLocally(id: String): Boolean = synaxarion.observeEntry(id).first() != null

    /** Same order as the day's list on Σήμερα, so colours match the inline card. */
    private suspend fun orderedForDay(saints: List<SaintPlaces>, date: LocalDate): List<SaintPlaces> =
        orderLikeDay(saints, synaxarion.getDay(date).map { it.entryId })

    private fun byCalendarOrder(saints: List<SaintPlaces>, year: Int): List<SaintPlaces> =
        saints.sortedWith(
            compareBy(
                { saint -> saint.rule()?.let { OrthodoxCalendarCalculator.dateInYear(it, year) } ?: LocalDate.MAX },
                { it.title },
            ),
        )

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_START = "start"
        const val KEY_END = "end"
        const val MODE_DAY = 0
        const val MODE_RANGE = 1
        const val MODE_ALL = 2
    }
}

/** Shared with Σήμερα: the day's entries order first, then the rest by title. */
fun orderLikeDay(saints: List<SaintPlaces>, dayEntryIds: List<String>): List<SaintPlaces> {
    val order = dayEntryIds.withIndex().associate { (index, id) -> id to index }
    return saints.sortedWith(compareBy({ order[it.id] ?: Int.MAX_VALUE }, { it.title }))
}
