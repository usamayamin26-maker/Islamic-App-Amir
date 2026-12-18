package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.HadithRepository
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HadithDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val hadith: Hadith? = null,
    /** Its place in the collection, from 0; null until known. Previous and next need it. */
    val position: Int? = null,
    val total: Int = 0,
    val isSaved: Boolean = false,
    /** Previous or next is on its way. */
    val isMoving: Boolean = false,
) {
    val hasPrevious: Boolean get() = position != null && position > 0
    val hasNext: Boolean get() = position != null && position < total - 1
}

/** One hadith, and the ones before and after it in its collection. */
@OptIn(ExperimentalCoroutinesApi::class)
class HadithDetailViewModel(
    private val savedState: SavedStateHandle,
    private val hadithRepository: HadithRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val sharedPref: SharedPref,
) : ViewModel() {

    private val collection: String = savedState[KEY_COLLECTION] ?: ""

    /** Kept up to date: after the process was killed it opens on the one read last. */
    private var number: String
        get() = savedState[KEY_NUMBER] ?: ""
        set(value) = savedState.set(KEY_NUMBER, value)

    private val _state = MutableStateFlow(HadithDetailUiState())
    val state = _state.asStateFlow()

    /** An ApiError code when previous or next could not be loaded. */
    private val _failures = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val failures = _failures.asSharedFlow()

    private var moveJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            _state.map { it.hadith?.id }.distinctUntilChanged().filterNotNull()
                .flatMapLatest { id -> bookmarkRepository.observeIsSaved(BookmarkType.HADITH, id) }
                .collect { saved -> _state.update { it.copy(isSaved = saved) } }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val total = hadithRepository.getCollections().data?.find { it.key == collection }?.total ?: 0
            val answer = hadithRepository.getHadith(collection, number)
            _state.update { it.copy(isLoading = false, error = answer.message, hadith = answer.data, total = total) }
            if (answer.data != null) findPlace()
        }
    }

    /** From a page in Room at once; otherwise a few pages are asked for, and previous and next wait. */
    private suspend fun findPlace() {
        val position = hadithRepository.locate(collection, number).data ?: return
        _state.update { it.copy(position = position) }
        remember(position)
    }

    fun previous() = move(-1)

    fun next() = move(1)

    private fun move(step: Int) {
        val position = _state.value.position ?: return
        if (moveJob?.isActive == true) return
        moveJob = viewModelScope.launch {
            _state.update { it.copy(isMoving = true) }
            val answer = hadithRepository.getAt(collection, position + step)
            val hadith = answer.data
            if (hadith == null) {
                _state.update { it.copy(isMoving = false) }
                _failures.tryEmit(answer.message ?: ApiError.UNKNOWN)
                return@launch
            }
            number = hadith.number
            _state.update { it.copy(isMoving = false, hadith = hadith, position = position + step) }
            remember(position + step)
        }
    }

    private fun remember(position: Int) {
        sharedPref.hadithPlaces = sharedPref.hadithPlaces + (collection to position)
    }

    fun toggleSaved() {
        val hadith = _state.value.hadith ?: return
        viewModelScope.launch { bookmarkRepository.toggle(hadith.toBookmark()) }
    }

    companion object {
        const val KEY_COLLECTION = "collection"
        const val KEY_NUMBER = "number"

        fun Hadith.toBookmark() = Bookmark(
            BookmarkType.HADITH, id, collectionName, arabic, english, System.currentTimeMillis(),
        )
    }
}
