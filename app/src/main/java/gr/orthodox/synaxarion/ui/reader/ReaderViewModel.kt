package gr.orthodox.synaxarion.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.places.SaintPlaces
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import gr.orthodox.synaxarion.data.remote.RemoteContentSource
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderUiState(
    val entry: SynaxarionEntity? = null,
    val fontScale: Float = 1f,
    val loading: Boolean = true,
    val text: RemoteText = RemoteText.READY,
    /** Null or without points: the reader shows no map (decision 40). */
    val places: SaintPlaces? = null,
    val mapVisible: Boolean = false,
) {
    val hasPlaces: Boolean get() = places?.points?.isNotEmpty() == true

    /** Estimated reading time (decision 63); null while the full text is missing. */
    val readMinutes: Int? get() = entry?.body?.takeIf { it.isNotBlank() }?.let(::readingMinutes)
}

private const val WORDS_PER_MINUTE = 200

/** Words ÷ 200, rounded up, at least one minute. */
fun readingMinutes(text: String): Int {
    val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
    return maxOf(1, (words + WORDS_PER_MINUTE - 1) / WORDS_PER_MINUTE)
}

/** Whether the entry's full text is still being fetched from the remote source. */
enum class RemoteText { READY, LOADING, FAILED }

@HiltViewModel
class ReaderViewModel @Inject constructor(
    repository: SynaxarionRepository,
    private val remoteContent: RemoteContentSource,
    private val settings: SettingsRepository,
    places: PlacesRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val entryId: String = checkNotNull(savedStateHandle[ReaderActivity.EXTRA_ENTRY_ID])

    private val textStatus = MutableStateFlow(RemoteText.LOADING)

    init {
        // Opening a saint marks it read for this year (decision 62).
        viewModelScope.launch { settings.markRead(entryId) }
        viewModelScope.launch {
            textStatus.value = try {
                remoteContent.ensureEntryText(entryId)
                RemoteText.READY
            } catch (e: IOException) {
                RemoteText.FAILED
            }
        }
    }

    val uiState: StateFlow<ReaderUiState> =
        combine(repository.observeEntry(entryId), settings.settings, textStatus, places.observe(entryId)) { entry, prefs, text, saint ->
            ReaderUiState(entry, prefs.readerFontScale, loading = false, text = text, places = saint, mapVisible = prefs.readerMapVisible)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ReaderUiState(),
        )

    fun setFontScale(scale: Float) {
        viewModelScope.launch { settings.setReaderFontScale(scale.coerceIn(MIN_SCALE, MAX_SCALE)) }
    }

    fun toggleMap() {
        viewModelScope.launch { settings.setReaderMapVisible(!uiState.value.mapVisible) }
    }

    companion object {
        const val MIN_SCALE = 0.8f
        const val MAX_SCALE = 1.8f
    }
}
