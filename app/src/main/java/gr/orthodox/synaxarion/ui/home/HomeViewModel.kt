package gr.orthodox.synaxarion.ui.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.calendar.Fasting
import gr.orthodox.synaxarion.calendar.FastingLevel
import gr.orthodox.synaxarion.calendar.LiturgicalSeason
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.data.remote.RemoteContentSource
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

/** State of the on-demand remote fetch for the selected day (debug builds with saint.gr). */
enum class RemoteStatus { IDLE, LOADING, FAILED, OTHER_YEAR }

data class HomeUiState(
    val date: LocalDate,
    val season: LiturgicalSeason,
    val fasting: FastingLevel,
    val entries: List<SynaxarionEntity>,
    val loading: Boolean,
    val remote: RemoteStatus = RemoteStatus.IDLE,
) {
    val isToday: Boolean get() = date == LocalDate.now()
    val canGoBack: Boolean get() = date.isAfter(OrthodoxCalendarCalculator.MIN_DATE)
    val canGoForward: Boolean get() = date.isBefore(OrthodoxCalendarCalculator.MAX_DATE)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: SynaxarionRepository,
    private val remoteContent: RemoteContentSource,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val selectedEpochDay = savedStateHandle.getStateFlow(KEY_DATE, LocalDate.now().toEpochDay())
    private val remoteStatus = MutableStateFlow(RemoteStatus.IDLE)
    private val retryRequests = MutableStateFlow(0)

    init {
        // Fetch the selected day on demand; a newer selection cancels the previous fetch.
        viewModelScope.launch {
            combine(selectedEpochDay, retryRequests) { epochDay, _ -> LocalDate.ofEpochDay(epochDay) }
                .collectLatest { date -> fetch(date) }
        }
    }

    val uiState: StateFlow<HomeUiState> = selectedEpochDay
        .flatMapLatest { epochDay ->
            val date = LocalDate.ofEpochDay(epochDay)
            combine(repository.observeDay(date), remoteStatus) { entries, remote ->
                HomeUiState(date, OrthodoxCalendarCalculator.season(date), Fasting.level(date), entries, loading = false, remote = remote)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LocalDate.now().let {
                HomeUiState(it, OrthodoxCalendarCalculator.season(it), Fasting.level(it), emptyList(), loading = true)
            },
        )

    fun selectDate(date: LocalDate) {
        val clamped = date.coerceIn(OrthodoxCalendarCalculator.MIN_DATE, OrthodoxCalendarCalculator.MAX_DATE)
        savedStateHandle[KEY_DATE] = clamped.toEpochDay()
    }

    fun previousDay() = selectDate(LocalDate.ofEpochDay(selectedEpochDay.value).minusDays(1))
    fun nextDay() = selectDate(LocalDate.ofEpochDay(selectedEpochDay.value).plusDays(1))
    fun today() = selectDate(LocalDate.now())

    fun retry() {
        retryRequests.value++
    }

    private suspend fun fetch(date: LocalDate) {
        remoteStatus.value = when {
            remoteContent.usesSampleData -> RemoteStatus.IDLE
            !remoteContent.covers(date) -> RemoteStatus.OTHER_YEAR
            else -> {
                remoteStatus.value = RemoteStatus.LOADING
                try {
                    remoteContent.ensureDay(date)
                    RemoteStatus.IDLE
                } catch (e: IOException) {
                    RemoteStatus.FAILED
                }
            }
        }
    }

    private companion object {
        const val KEY_DATE = "epochDay"
    }
}
