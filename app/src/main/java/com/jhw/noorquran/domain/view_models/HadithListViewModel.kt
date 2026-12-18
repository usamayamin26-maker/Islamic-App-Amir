package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.repository.HadithRepository
import com.jhw.noorquran.utils.HadithPaging
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loading, or failed with an ApiError code, at one end of the list. */
data class PageEdge(val isLoading: Boolean = false, val error: String? = null)

data class HadithListUiState(
    val collection: HadithCollection? = null,
    /** Pages [firstPage] up to [lastPage] in a row; the list starts at the place read last. */
    val hadiths: List<Hadith> = emptyList(),
    val firstPage: Int = 0,
    val lastPage: Int = 0,
    val top: PageEdge = PageEdge(),
    val bottom: PageEdge = PageEdge(),
    /** The whole screen's state, while no hadith is there. */
    val isLoading: Boolean = true,
    val error: String? = null,
) {
    val totalPages: Int get() = collection?.let { HadithPaging.pages(it.total) } ?: 0
    val hasMoreAbove: Boolean get() = firstPage > 1
    val hasMoreBelow: Boolean get() = lastPage < totalPages
    val firstPosition: Int get() = HadithPaging.firstPosition(firstPage)
}

sealed interface HadithListEvent {
    /** Scroll so the hadith at this place (from 0) is at the top. */
    data class ScrollTo(val position: Int) : HadithListEvent

    /** The number typed is a gap in this collection. */
    data class Missing(val number: String) : HadithListEvent
    data class Failed(val error: String) : HadithListEvent
}

/**
 * One collection, 25 at a time in both directions from where it opens. A jump starts the list again around its
 * hadith. What was loaded is in Room, so it is there offline and after the process was killed.
 */
class HadithListViewModel(
    savedState: SavedStateHandle,
    private val hadithRepository: HadithRepository,
    private val sharedPref: SharedPref,
) : ViewModel() {

    val key: String = savedState[KEY_COLLECTION] ?: ""

    private val _state = MutableStateFlow(HadithListUiState())
    val state = _state.asStateFlow()

    private val _events = MutableSharedFlow<HadithListEvent>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events = _events.asSharedFlow()

    private var edgeJob: Job? = null
    private var startJob: Job? = null

    init {
        start(sharedPref.hadithPlaces[key] ?: 0)
    }

    /** The first load, or a try again of it. */
    fun retry() = start(place)

    private val place: Int get() = sharedPref.hadithPlaces[key] ?: 0

    private fun start(position: Int) {
        edgeJob?.cancel()
        startJob?.cancel()
        startJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = it.hadiths.isEmpty(), error = null) }
            val collections = hadithRepository.getCollections()
            val collection = collections.data?.find { it.key == key }
            if (collection == null) {
                _state.update { it.copy(isLoading = false, error = collections.message ?: ApiError.NOT_FOUND) }
                return@launch
            }
            val last = HadithPaging.pages(collection.total).coerceAtLeast(1)
            val page = HadithPaging.pageOf(position).coerceIn(1, last)
            val answer = hadithRepository.getPage(key, page)
            val rows = answer.data?.hadiths
            if (rows == null) {
                _state.update { it.copy(collection = collection, isLoading = false, error = answer.message) }
                return@launch
            }
            _state.update {
                HadithListUiState(collection = collection, hadiths = rows, firstPage = page, lastPage = page, isLoading = false)
            }
            _events.tryEmit(HadithListEvent.ScrollTo(position.coerceIn(HadithPaging.firstPosition(page), HadithPaging.firstPosition(page) + rows.size - 1)))
        }
    }

    /** The places of the first and last rows on screen: near an end, the next page comes. */
    fun onScrolled(firstVisible: Int, lastVisible: Int) {
        val state = _state.value
        if (state.hadiths.isEmpty() || edgeJob?.isActive == true || startJob?.isActive == true) return
        val lastLoaded = state.firstPosition + state.hadiths.size - 1
        when {
            state.hasMoreBelow && state.bottom.error == null && lastVisible >= lastLoaded - AHEAD -> loadBelow()
            state.hasMoreAbove && state.top.error == null && firstVisible <= state.firstPosition + AHEAD -> loadAbove()
        }
    }

    fun loadBelow() {
        val state = _state.value
        if (!state.hasMoreBelow) return
        edgeJob?.cancel()
        edgeJob = viewModelScope.launch {
            _state.update { it.copy(bottom = PageEdge(isLoading = true)) }
            val answer = hadithRepository.getPage(key, state.lastPage + 1)
            val rows = answer.data?.hadiths
            _state.update {
                if (rows == null) it.copy(bottom = PageEdge(error = answer.message ?: ApiError.UNKNOWN))
                else it.copy(hadiths = it.hadiths + rows, lastPage = state.lastPage + 1, bottom = PageEdge())
            }
        }
    }

    fun loadAbove() {
        val state = _state.value
        if (!state.hasMoreAbove) return
        edgeJob?.cancel()
        edgeJob = viewModelScope.launch {
            _state.update { it.copy(top = PageEdge(isLoading = true)) }
            val answer = hadithRepository.getPage(key, state.firstPage - 1)
            val rows = answer.data?.hadiths
            _state.update {
                if (rows == null) it.copy(top = PageEdge(error = answer.message ?: ApiError.UNKNOWN))
                else it.copy(hadiths = rows + it.hadiths, firstPage = state.firstPage - 1, top = PageEdge())
            }
        }
    }

    /** The place at the top of the screen: the list opens there next time, also after the process was killed. */
    fun rememberPlace(position: Int) {
        if (position < 0 || sharedPref.hadithPlaces[key] == position) return
        sharedPref.hadithPlaces = sharedPref.hadithPlaces + (key to position)
    }

    /** What the person typed: a number of this collection, which may have gaps. */
    fun jumpTo(typed: String) {
        val number = HadithPaging.numberOf(typed) ?: return
        viewModelScope.launch {
            val answer = hadithRepository.locate(key, number)
            val position = answer.data
            when {
                position != null -> goTo(position)
                answer.message == ApiError.NOT_FOUND -> _events.tryEmit(HadithListEvent.Missing(number))
                else -> _events.tryEmit(HadithListEvent.Failed(answer.message ?: ApiError.UNKNOWN))
            }
        }
    }

    private fun goTo(position: Int) {
        rememberPlace(position)
        val state = _state.value
        val isLoaded = position >= state.firstPosition && position < state.firstPosition + state.hadiths.size
        if (isLoaded) _events.tryEmit(HadithListEvent.ScrollTo(position)) else start(position)
    }

    companion object {
        const val KEY_COLLECTION = "collection"

        /** How many rows before an end the next page is asked for. */
        private const val AHEAD = 8
    }
}
