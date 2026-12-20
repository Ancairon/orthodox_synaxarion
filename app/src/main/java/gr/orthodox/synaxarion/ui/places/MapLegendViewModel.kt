package gr.orthodox.synaxarion.ui.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.prefs.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One remembered legend setting shared by every map (decision 52). */
@HiltViewModel
class MapLegendViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {

    val visible: StateFlow<Boolean> = settings.settings
        .map { it.mapLegendVisible }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun toggle() {
        val next = !visible.value
        viewModelScope.launch { settings.setMapLegendVisible(next) }
    }
}
