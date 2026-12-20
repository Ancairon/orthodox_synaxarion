package gr.orthodox.synaxarion.ui.places.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.places.PlacePoint
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.data.places.editor.NominatimClient
import gr.orthodox.synaxarion.data.places.editor.PlaceSearchResult
import gr.orthodox.synaxarion.data.places.editor.PlacesDraftStore
import gr.orthodox.synaxarion.data.places.editor.PlacesPublisher
import gr.orthodox.synaxarion.data.places.editor.PublishResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class EditorStatus { SAVED, SENT, NO_TOKEN, FAILED, NOTHING }

sealed interface SearchState {
    data object Idle : SearchState
    data object Searching : SearchState
    data object Failed : SearchState
    data class Results(val places: List<PlaceSearchResult>) : SearchState
}

data class EditorUiState(
    /** Null until loaded, and when the saint is in neither the places data nor the database. */
    val saint: SaintPlaces? = null,
    val loading: Boolean = true,
    val dirty: Boolean = false,
    val busy: Boolean = false,
    val unsent: Int = 0,
    val pullRequestUrl: String? = null,
    val status: EditorStatus? = null,
    val failure: String? = null,
    val search: SearchState = SearchState.Idle,
    /** The saint's text for reading while editing (decision 53); null when the device has none. */
    val text: String? = null,
)

data class StatusOutcome(val status: EditorStatus, val failure: String?)

@HiltViewModel
class PlacesEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val synaxarion: SynaxarionRepository,
    private val places: PlacesRepository,
    private val drafts: PlacesDraftStore,
    private val publisher: PlacesPublisher,
    private val nominatim: NominatimClient,
) : ViewModel() {

    private val entryId: String = checkNotNull(savedStateHandle[PlacesEditorActivity.EXTRA_ENTRY_ID])

    private val working = MutableStateFlow<SaintPlaces?>(null)
    private val saved = MutableStateFlow<SaintPlaces?>(null)
    private val local = MutableStateFlow(LocalState())

    /** Each save or send outcome once, for the snackbar (decision 54). */
    private val outcomes = Channel<StatusOutcome>(Channel.BUFFERED)
    val statusOutcomes: Flow<StatusOutcome> = outcomes.receiveAsFlow()

    private data class LocalState(
        val loading: Boolean = true,
        val busy: Boolean = false,
        val status: EditorStatus? = null,
        val failure: String? = null,
        val search: SearchState = SearchState.Idle,
        val text: String? = null,
    )

    val uiState: StateFlow<EditorUiState> =
        combine(working, saved, local, drafts.current) { saint, original, l, draftState ->
            EditorUiState(
                saint = saint,
                loading = l.loading,
                dirty = saint != null && saint != original,
                busy = l.busy,
                unsent = draftState.unpushed.size,
                pullRequestUrl = draftState.pullRequest?.url,
                status = l.status,
                failure = l.failure,
                search = l.search,
                text = l.text,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditorUiState())

    init {
        viewModelScope.launch {
            val existing = places.observe(entryId).first()
            val entry = synaxarion.observeEntry(entryId).first()
            // Title and date come from the database when it has the saint, so they stay current.
            val start = when {
                entry != null -> (existing ?: SaintPlaces(id = entryId, title = entry.title)).copy(
                    title = entry.title,
                    month = entry.month,
                    day = entry.day,
                    paschaOffset = entry.paschaOffset,
                    sundayWithinDays = entry.sundayWithinDays,
                    beforePaschaMoveTo = entry.beforePaschaMoveTo,
                )
                else -> existing
            }
            working.value = start
            saved.value = start
            val text = entry?.let { e -> e.body.ifBlank { e.summary } }
                ?.split(Regex("\\n\\s*\\n"))
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.joinToString("\n\n")
                ?.ifEmpty { null }
            local.update { it.copy(loading = false, text = text) }
            // Picks up a merged or closed pull request, and sends drafts saved while offline.
            if (drafts.current.value.pullRequest != null || drafts.current.value.unpushed.isNotEmpty()) send(quiet = true)
        }
    }

    fun addPoint(point: PlacePoint) = edit { it.copy(points = it.points + point) }

    fun updatePoint(index: Int, point: PlacePoint) = edit { saint ->
        saint.copy(points = saint.points.toMutableList().also { it[index] = point })
    }

    fun removePoint(index: Int) = edit { saint -> saint.copy(points = saint.points.toMutableList().also { it.removeAt(index) }) }

    fun movePoint(index: Int, delta: Int) = edit { saint ->
        val target = index + delta
        if (target !in saint.points.indices) return@edit saint
        saint.copy(points = saint.points.toMutableList().also { it.add(target, it.removeAt(index)) })
    }

    /** Keeps the edit on the device, then tries to send it (decision 43). */
    fun save() {
        val saint = working.value ?: return
        viewModelScope.launch {
            drafts.save(saint)
            saved.value = saint
            local.update { it.copy(status = EditorStatus.SAVED, failure = null) }
            send(quiet = false)
        }
    }

    fun send() {
        viewModelScope.launch { send(quiet = false) }
    }

    fun search(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            local.update { it.copy(search = SearchState.Searching) }
            val result = try {
                SearchState.Results(nominatim.search(query.trim()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Failed
            }
            local.update { it.copy(search = result) }
        }
    }

    fun clearSearch() = local.update { it.copy(search = SearchState.Idle) }

    private suspend fun send(quiet: Boolean) {
        local.update { it.copy(busy = true) }
        val result = publisher.publish()
        local.update { state ->
            val status = when (result) {
                PublishResult.NoToken -> EditorStatus.NO_TOKEN
                PublishResult.NothingToSend -> EditorStatus.NOTHING
                is PublishResult.Sent -> EditorStatus.SENT
                is PublishResult.Failed -> EditorStatus.FAILED
            }
            // A background refresh on open only reports failures worth acting on.
            val show = !quiet || status == EditorStatus.FAILED
            if (show) outcomes.trySend(StatusOutcome(status, (result as? PublishResult.Failed)?.message))
            state.copy(
                busy = false,
                status = if (show) status else state.status,
                failure = (result as? PublishResult.Failed)?.message.takeIf { show } ?: state.failure,
            )
        }
    }

    private fun edit(change: (SaintPlaces) -> SaintPlaces) {
        working.update { current -> current?.let(change) }
        local.update { it.copy(status = null, failure = null) }
    }
}
