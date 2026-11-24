package gr.orthodox.synaxarion.ui.reader

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.SynaxarionRepository
import gr.orthodox.synaxarion.data.db.SynaxarionEntity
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
)

/** Whether the entry's full text is still being fetched from the remote source. */
enum class RemoteText { READY, LOADING, FAILED }

@HiltViewModel
class ReaderViewModel @Inject constructor(
    repository: SynaxarionRepository,
    private val remoteContent: RemoteContentSource,
    private val settings: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val entryId: String = checkNotNull(savedStateHandle[ReaderActivity.EXTRA_ENTRY_ID])

    private val textStatus = MutableStateFlow(RemoteText.LOADING)

    init {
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
        combine(repository.observeEntry(entryId), settings.settings, textStatus) { entry, prefs, text ->
            ReaderUiState(entry, prefs.readerFontScale, loading = false, text = text)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ReaderUiState(),
        )

    fun setFontScale(scale: Float) {
        viewModelScope.launch { settings.setReaderFontScale(scale.coerceIn(MIN_SCALE, MAX_SCALE)) }
    }

    companion object {
        const val MIN_SCALE = 0.8f
        const val MAX_SCALE = 1.8f
    }
}
