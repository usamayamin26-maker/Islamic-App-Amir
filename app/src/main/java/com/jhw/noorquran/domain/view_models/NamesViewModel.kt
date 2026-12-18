package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.NamesRepository
import com.jhw.noorquran.utils.SearchText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NamesUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val names: List<NameOfAllah> = emptyList(),
    val query: String = "",
    val shown: List<NameOfAllah> = emptyList(),
    val savedNumbers: Set<Int> = emptySet(),
)

/** The 99 names: one call, then Room. The grid and the pages to swipe share this. */
class NamesViewModel(
    private val namesRepository: NamesRepository,
    private val bookmarkRepository: BookmarkRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(NamesUiState())
    val state = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            bookmarkRepository.observeBookmarks(BookmarkType.NAME)
                .map { rows -> rows.mapNotNull { it.refId.toIntOrNull() }.toSet() }
                .collect { numbers -> _state.update { it.copy(savedNumbers = numbers) } }
        }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val answer = namesRepository.getNames()
            val names = answer.data.orEmpty()
            _state.update { it.copy(isLoading = false, error = answer.message, names = names, shown = filter(names, it.query)) }
        }
    }

    fun search(text: String) {
        val query = text.trim()
        _state.update { it.copy(query = query, shown = filter(it.names, query)) }
    }

    fun toggleSaved(name: NameOfAllah) {
        viewModelScope.launch { bookmarkRepository.toggle(name.toBookmark()) }
    }

    companion object {
        /** By number, the Latin letters, the meaning, or the Arabic with or without its vowel marks. */
        fun filter(names: List<NameOfAllah>, query: String): List<NameOfAllah> =
            SearchText.filter(names, query, number = { it.number }) { listOf(it.transliteration, it.english, it.meaning, it.arabic) }

        fun NameOfAllah.toBookmark() = Bookmark(
            BookmarkType.NAME, number.toString(), transliteration, arabic, english, System.currentTimeMillis(),
        )
    }
}
