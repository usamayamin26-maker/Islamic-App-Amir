package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.domain.repository.DuaRepository
import com.jhw.noorquran.utils.SearchText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DuasUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val topics: List<DuaCategory> = emptyList(),
    val query: String = "",
    /** Null while nothing is searched: the topics are shown. */
    val results: List<Dua>? = null,
)

/** The 27 topics, and a search through all 127 duas on the phone. */
class DuasViewModel(private val duaRepository: DuaRepository) : ViewModel() {

    private val _state = MutableStateFlow(DuasUiState())
    val state = _state.asStateFlow()

    private var all: List<Dua> = emptyList()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val topics = duaRepository.getCategories()
            all = duaRepository.getAllDuas().data.orEmpty()
            _state.update { it.copy(isLoading = false, error = topics.message, topics = topics.data.orEmpty()) }
            search(_state.value.query)
        }
    }

    fun search(text: String) {
        val query = text.trim()
        val results = if (query.isEmpty()) null else filter(all, query)
        _state.update { it.copy(query = query, results = results) }
    }

    companion object {
        /** Title, meaning, the Latin letters and the Arabic, this one also without its vowel marks. */
        fun filter(duas: List<Dua>, query: String): List<Dua> = SearchText.filter(duas, query) {
            listOf(it.title, it.translation, it.transliteration, it.arabic)
        }
    }
}
