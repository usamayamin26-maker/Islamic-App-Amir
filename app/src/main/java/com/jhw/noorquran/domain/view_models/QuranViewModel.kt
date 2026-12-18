package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.JuzMap
import com.jhw.noorquran.utils.SearchText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuranSegment { SURAH, JUZ, SAVED }

data class JuzRow(val juz: Int, val surah: Surah, val ayah: Int, val ayahs: Int)

data class QuranUiState(
    val segment: QuranSegment = QuranSegment.SURAH,
    val isLoading: Boolean = true,
    val error: String? = null,
    /** The 114 surahs, or the ones that fit what is typed. */
    val surahs: List<Surah> = emptyList(),
    val juzs: List<JuzRow> = emptyList(),
    /** Null until Room has answered. */
    val saved: List<Bookmark>? = null,
    /** By number, for the saved ayahs' names in the app's language. */
    val names: Map<Int, Surah> = emptyMap(),
)

class QuranViewModel(
    private val quranRepository: QuranRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val online: Flow<Boolean>,
) : ViewModel() {

    private val _state = MutableStateFlow(QuranUiState())
    val state = _state.asStateFlow()

    private var all: List<Surah> = emptyList()
    private var query = ""
    private var loadJob: Job? = null

    init {
        load()
        observeSaved()
        viewModelScope.launch { online.collect { isOnline -> if (isOnline && _state.value.error != null) load() } }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val answer = quranRepository.getSurahs()
            all = answer.data.orEmpty()
            _state.update {
                it.copy(
                    isLoading = false,
                    error = answer.message,
                    surahs = SearchText.filterSurahs(all, query),
                    juzs = if (all.isEmpty()) emptyList() else (1..JuzMap.COUNT).map(::juzRow),
                    names = all.associateBy { surah -> surah.number },
                )
            }
        }
    }

    private fun juzRow(juz: Int): JuzRow {
        val parts = JuzMap.parts(juz, all)
        return JuzRow(
            juz = juz,
            surah = all.first { it.number == parts.first().surah },
            ayah = parts.first().fromAyah,
            ayahs = parts.sumOf { it.toAyah - it.fromAyah + 1 },
        )
    }

    fun select(segment: QuranSegment) = _state.update { it.copy(segment = segment) }

    fun filter(text: String) {
        query = text
        _state.update { it.copy(surahs = SearchText.filterSurahs(all, text)) }
    }

    private fun observeSaved() = viewModelScope.launch {
        bookmarkRepository.observeBookmarks(BookmarkType.AYAH).collect { saved -> _state.update { it.copy(saved = saved) } }
    }
}
