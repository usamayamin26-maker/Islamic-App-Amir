package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.repository.CityRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaceUiState(
    val place: Place? = null,
    val isFinding: Boolean = false,
    /** Null until the list has been read. */
    val cities: List<City>? = null,
)

sealed interface PlaceUiEvent {
    data object Saved : PlaceUiEvent

    /** [code]: PlaceError or ApiError. */
    data class Failed(val code: String) : PlaceUiEvent
}

/** GPS or a city of the list: for the first run's set-up and for the city screen. */
class PlaceViewModel(
    private val placeRepository: PlaceRepository,
    private val cityRepository: CityRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlaceUiState(place = placeRepository.getPlace()))
    val state: StateFlow<PlaceUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PlaceUiEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<PlaceUiEvent> = _events.asSharedFlow()

    private var searchJob: Job? = null

    /** After the city screen has been open on top of the set-up. */
    fun reload() = _state.update { it.copy(place = placeRepository.getPlace()) }

    fun search(query: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val cities = cityRepository.getCities(query).data.orEmpty()
            _state.update { it.copy(cities = cities) }
        }
    }

    /** The permission is the screen's business; this starts once it is granted. */
    fun useLocation() {
        if (_state.value.isFinding) return
        _state.update { it.copy(isFinding = true) }
        viewModelScope.launch {
            val answer = placeRepository.findPlace()
            val place = answer.data
            place?.let(placeRepository::savePlace)
            _state.update { it.copy(isFinding = false, place = place ?: it.place) }
            _events.emit(if (place != null) PlaceUiEvent.Saved else PlaceUiEvent.Failed(answer.message ?: ApiError.UNKNOWN))
        }
    }

    fun pick(city: City) {
        placeRepository.saveCity(city)
        _state.update { it.copy(place = placeRepository.getPlace()) }
        _events.tryEmit(PlaceUiEvent.Saved)
    }
}
