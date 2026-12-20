package gr.orthodox.synaxarion.ui.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import gr.orthodox.synaxarion.data.places.PlacesRepository
import gr.orthodox.synaxarion.data.places.SharedPlace
import gr.orthodox.synaxarion.data.places.sharedPlaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Shared places counted over every saint, for every map (decision 71). */
@HiltViewModel
class SharedPlacesViewModel @Inject constructor(places: PlacesRepository) : ViewModel() {
    val shared: StateFlow<List<SharedPlace>> = places.places
        .map { it.values.sharedPlaces() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
