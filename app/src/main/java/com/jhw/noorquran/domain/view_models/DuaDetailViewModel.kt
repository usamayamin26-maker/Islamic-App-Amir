package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.DuaRepository
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DuaDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /** The duas of its topic, swiped through, from wherever it was opened. */
    val duas: List<Dua> = emptyList(),
    val index: Int = 0,
    /** How often each dua has been said while this screen is open, by its id. */
    val counts: Map<Int, Int> = emptyMap(),
    val savedIds: Set<Int> = emptySet(),
) {
    val dua: Dua? get() = duas.getOrNull(index)
}

/** One dua, with the others of its topic beside it. */
class DuaDetailViewModel(
    private val savedState: SavedStateHandle,
    private val duaRepository: DuaRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val sharedPref: SharedPref,
) : ViewModel() {

    /** The dua on screen: the one opened, then each one swiped to, so it opens there again after process death. */
    private val duaId: Int get() = savedState[KEY_SHOWN] ?: savedState[KEY_DUA] ?: 0

    private val _state = MutableStateFlow(DuaDetailUiState())
    val state = _state.asStateFlow()

    val arabicSize: Int get() = sharedPref.arabicFontSize
    val isVibrating: Boolean get() = sharedPref.isTasbeehVibrating

    init {
        load()
        viewModelScope.launch {
            bookmarkRepository.observeBookmarks(BookmarkType.DUA)
                .map { rows -> rows.mapNotNull { it.refId.toIntOrNull() }.toSet() }
                .collect { ids -> _state.update { it.copy(savedIds = ids) } }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val dua = duaRepository.getDua(duaId)
            val found = dua.data
            val duas = if (found == null) emptyList() else {
                duaRepository.getDuas(found.category).data ?: listOf(found)
            }
            _state.update {
                it.copy(
                    isLoading = false,
                    error = dua.message,
                    duas = duas,
                    index = duas.indexOfFirst { item -> item.id == duaId }.coerceAtLeast(0),
                )
            }
        }
    }

    fun onPageSelected(index: Int) {
        _state.update { it.copy(index = index) }
        _state.value.duas.getOrNull(index)?.let { savedState[KEY_SHOWN] = it.id }
    }

    /** One more time said; at the number the dua asks for it starts again. */
    fun count(dua: Dua): Int {
        val next = (_state.value.counts[dua.id] ?: 0) % dua.repeat + 1
        _state.update { it.copy(counts = it.counts + (dua.id to next)) }
        return next
    }

    fun resetCount(dua: Dua) = _state.update { it.copy(counts = it.counts - dua.id) }

    fun toggleSaved(dua: Dua) {
        viewModelScope.launch { bookmarkRepository.toggle(dua.toBookmark()) }
    }

    companion object {
        const val KEY_DUA = "dua"
        private const val KEY_SHOWN = "shown"

        fun Dua.toBookmark() = Bookmark(BookmarkType.DUA, id.toString(), title, arabic, translation, System.currentTimeMillis())
    }
}
