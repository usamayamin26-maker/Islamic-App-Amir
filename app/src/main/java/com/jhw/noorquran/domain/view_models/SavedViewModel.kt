package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SavedUiState(
    /** Null until Room has answered. */
    val all: List<Bookmark>? = null,
    /** Null: everything. */
    val filter: BookmarkType? = null,
    /** By number, for a saved ayah's surah in the app's language. */
    val surahs: Map<Int, Surah> = emptyMap(),
) {
    val shown: List<Bookmark> get() = all.orEmpty().filter { filter == null || it.type == filter }
    fun count(type: BookmarkType?): Int = all.orEmpty().count { type == null || it.type == type }
}

/** Everything saved anywhere, newest first. It is the same Room table as the Quran tab's Saved: both change at once. */
class SavedViewModel(
    private val bookmarkRepository: BookmarkRepository,
    private val quranRepository: QuranRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SavedUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            bookmarkRepository.observeBookmarks().collect { rows -> _state.update { it.copy(all = rows) } }
        }
        viewModelScope.launch {
            val surahs = quranRepository.getSurahs().data.orEmpty().associateBy { it.number }
            _state.update { it.copy(surahs = surahs) }
        }
    }

    fun show(filter: BookmarkType?) = _state.update { it.copy(filter = filter) }

    fun remove(bookmark: Bookmark) {
        viewModelScope.launch { bookmarkRepository.delete(bookmark.type, bookmark.refId) }
    }

    fun undo(bookmark: Bookmark) {
        viewModelScope.launch { bookmarkRepository.restore(bookmark) }
    }
}
