package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranWord
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.QuranRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WordByWordUiState(
    val ayah: Int,
    val surah: Surah? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val arabic: String = "",
    val words: List<QuranWord> = emptyList(),
) {
    val hasPrevious: Boolean get() = ayah > 1
    val hasNext: Boolean get() = surah != null && ayah < surah.versesCount
}

class WordByWordViewModel(
    private val savedState: SavedStateHandle,
    private val quranRepository: QuranRepository,
    private val online: Flow<Boolean>,
) : ViewModel() {

    private val surah: Int = savedState[ReaderViewModel.KEY_SURAH] ?: 1
    private val _state = MutableStateFlow(WordByWordUiState(ayah = savedState[ReaderViewModel.KEY_AYAH] ?: 1))
    val state = _state.asStateFlow()

    private var job: Job? = null
    private var surahJob: Job? = null

    init {
        load()
        viewModelScope.launch { online.collect { isOnline -> if (isOnline && _state.value.error != null) load() } }
    }

    fun next() = show(_state.value.ayah + 1, _state.value.hasNext)
    fun previous() = show(_state.value.ayah - 1, _state.value.hasPrevious)

    private fun show(ayah: Int, isThere: Boolean) {
        if (!isThere) return
        savedState[ReaderViewModel.KEY_AYAH] = ayah
        _state.update { it.copy(ayah = ayah) }
        load()
    }

    fun load() {
        job?.cancel()
        val ayah = _state.value.ayah
        _state.update { it.copy(isLoading = true, error = null) }
        job = viewModelScope.launch {
            val info = quranRepository.getSurahs().data?.find { it.number == surah }
            // This ayah alone comes fast; the whole surah (Al-Baqarah: 0.9 MB) follows behind it.
            val words = quranRepository.getWords(surah, ayah)
            val arabic = quranRepository.getSavedAyahs(surah, QuranScript.UTHMANI, emptyList())
                .ifEmpty { quranRepository.getAyahs(surah, QuranScript.UTHMANI, emptyList()).data.orEmpty() }
                .find { it.ayah == ayah }?.arabic
            _state.update {
                it.copy(
                    surah = info ?: it.surah,
                    isLoading = false,
                    error = if (words.data == null || arabic == null) words.message ?: ApiError.UNKNOWN else null,
                    arabic = arabic.orEmpty(),
                    words = words.data?.words.orEmpty(),
                )
            }
            if (words.data != null) saveSurah()
        }
    }

    /** From then on every ayah of the surah is here, also without internet. */
    private fun saveSurah() {
        if (surahJob?.isActive == true) return
        surahJob = viewModelScope.launch { quranRepository.getWords(surah) }
    }
}
