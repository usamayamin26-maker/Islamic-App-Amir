package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.TafsirEdition
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.domain.repository.TafsirRepository
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.TafsirText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TafsirUiState(
    val ayah: Int,
    val editions: List<TafsirEdition>,
    val edition: TafsirEdition,
    val surah: Surah? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val arabic: String? = null,
    val paragraphs: List<String> = emptyList(),
)

class TafsirViewModel(
    savedState: SavedStateHandle,
    private val quranRepository: QuranRepository,
    private val tafsirRepository: TafsirRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
) : ViewModel() {

    private val surah: Int = savedState[ReaderViewModel.KEY_SURAH] ?: 1
    private val ayah: Int = savedState[ReaderViewModel.KEY_AYAH] ?: 1
    private val editions = tafsirRepository.getEditions()

    private val _state = MutableStateFlow(
        TafsirUiState(ayah, editions, editions.find { it.key == sharedPref.tafsirKey } ?: editions.first())
    )
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        load()
        viewModelScope.launch { online.collect { isOnline -> if (isOnline && _state.value.error != null) load() } }
    }

    fun select(edition: TafsirEdition) {
        if (edition == _state.value.edition) return
        sharedPref.tafsirKey = edition.key
        _state.update { it.copy(edition = edition) }
        load()
    }

    fun load() {
        job?.cancel()
        val edition = _state.value.edition
        _state.update { it.copy(isLoading = true, error = null, paragraphs = emptyList()) }
        job = viewModelScope.launch {
            val info = quranRepository.getSurahs().data?.find { it.number == surah }
            val arabic = quranRepository.getSavedAyahs(surah, QuranScript.UTHMANI, emptyList()).find { it.ayah == ayah }
            val answer = tafsirRepository.getTafsir(edition.key, surah, ayah)
            _state.update {
                it.copy(
                    surah = info ?: it.surah,
                    arabic = arabic?.arabic,
                    isLoading = false,
                    error = answer.message,
                    paragraphs = answer.data?.text?.takeIf { text -> text.isNotBlank() }
                        ?.let { text -> TafsirText.paragraphs(TafsirText.readable(text)).map(String::trim) }.orEmpty(),
                )
            }
        }
    }
}
