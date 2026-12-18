package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.QuranSearchResult
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.domain.repository.SearchRepository
import com.jhw.noorquran.utils.SearchText
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val isHadith: Boolean = false,
    /** Opened from a collection: only its hadith are searched, and the Quran is not offered. */
    val collection: String? = null,
    /** What the results below belong to; blank: the recent searches are shown. */
    val query: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val quran: List<QuranSearchResult> = emptyList(),
    val hadiths: List<Hadith> = emptyList(),
    val recents: List<String> = emptyList(),
    val translation: QuranTranslation = QuranTranslation.SAHIH_INTERNATIONAL,
    val names: Map<Int, Surah> = emptyMap(),
) {
    val count: Int get() = if (isHadith) hadiths.size else quran.size
    val isArabicQuery: Boolean get() = !isHadith && SearchText.isArabic(query)
}

/** One search at a time: typing on, or the other tab, cancels the one that is running. */
class SearchViewModel(
    savedState: SavedStateHandle,
    private val searchRepository: SearchRepository,
    private val quranRepository: QuranRepository,
    sharedPref: SharedPref,
) : ViewModel() {

    private val chosen = listOfNotNull(sharedPref.translation, sharedPref.secondTranslation).distinct()
        .mapNotNull { key -> QuranTranslation.entries.find { it.key == key } }
    private val _state = MutableStateFlow(
        SearchUiState(
            isHadith = savedState.get<Boolean>(KEY_HADITH) == true,
            collection = savedState.get<String>(KEY_COLLECTION),
            translation = translationFor(""),
        )
    )
    val state = _state.asStateFlow()

    private var typed = ""
    private var job: Job? = null

    init {
        viewModelScope.launch {
            searchRepository.observeRecent().collect { recents -> _state.update { it.copy(recents = recents) } }
        }
        viewModelScope.launch {
            val surahs = quranRepository.getSurahs().data.orEmpty()
            _state.update { it.copy(names = surahs.associateBy { surah -> surah.number }) }
        }
    }

    fun onTyped(text: String) {
        val query = text.trim()
        if (query == typed) return
        typed = query
        run(PAUSE_MS)
    }

    fun showHadith(isHadith: Boolean) {
        if (isHadith == _state.value.isHadith) return
        _state.update { it.copy(isHadith = isHadith) }
        run(0)
    }

    /** "Search" on the keyboard: no pause, and worth remembering. */
    fun onSubmitted() {
        remember()
        run(0)
    }

    fun tryAgain() = run(0)

    /** A search counts as made once it was sent by hand or led somewhere. */
    fun remember() {
        val query = typed
        if (query.length >= MIN_LENGTH) viewModelScope.launch { searchRepository.addRecent(query) }
    }

    fun deleteRecent(query: String) {
        viewModelScope.launch { searchRepository.deleteRecent(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { searchRepository.clearRecent() }
    }

    /** The first chosen translation that can contain what was typed: an English word is never in the Urdu one. */
    private fun translationFor(query: String): QuranTranslation {
        val script = query.firstOrNull { it.isLetter() }?.let { Character.UnicodeScript.of(it.code) }
        return chosen.firstOrNull { script == null || it.script == script }
            ?: chosen.firstOrNull()?.takeIf { script != Character.UnicodeScript.LATIN }
            ?: QuranTranslation.SAHIH_INTERNATIONAL
    }

    private val QuranTranslation.script: Character.UnicodeScript
        get() = when (this) {
            QuranTranslation.URDU -> Character.UnicodeScript.ARABIC
            QuranTranslation.BENGALI -> Character.UnicodeScript.BENGALI
            else -> Character.UnicodeScript.LATIN
        }

    private fun run(pauseMs: Long) {
        job?.cancel()
        val query = typed
        if (query.length < MIN_LENGTH) {
            _state.update { it.copy(query = "", isLoading = false, error = null, quran = emptyList(), hadiths = emptyList()) }
            return
        }
        job = viewModelScope.launch {
            delay(pauseMs)
            val isHadith = _state.value.isHadith
            _state.update {
                it.copy(
                    query = query, isLoading = true, error = null, quran = emptyList(), hadiths = emptyList(),
                    translation = translationFor(query),
                )
            }
            if (isHadith) {
                val answer = searchRepository.searchHadith(query, _state.value.collection)
                _state.update { it.copy(isLoading = false, hadiths = answer.data.orEmpty(), error = answer.message) }
            } else {
                val answer = searchRepository.searchQuran(query, _state.value.translation)
                _state.update { it.copy(isLoading = false, quran = answer.data.orEmpty(), error = answer.message) }
            }
        }
    }

    companion object {
        const val KEY_HADITH = "hadith"
        const val KEY_COLLECTION = "collection"
        const val PAUSE_MS = 400L
        const val MIN_LENGTH = 2
        const val MOST_RESULTS = 50
    }
}
