package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReciterUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val reciters: List<Reciter> = emptyList(),
    val selected: Int = 0,
)

/** For whole surahs all 13; for the reader only those with ayah audio. Two choices, kept apart. */
class ReciterViewModel(
    savedState: SavedStateHandle,
    private val audioRepository: AudioRepository,
    private val player: AudioPlayer,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
) : ViewModel() {

    val isForAyahs: Boolean = savedState[KEY_AYAHS] ?: false

    private val _state = MutableStateFlow(
        ReciterUiState(selected = if (isForAyahs) sharedPref.ayahReciterId else sharedPref.reciterId)
    )
    val state = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch { online.collect { isOnline -> if (isOnline && _state.value.error != null) load() } }
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val answer = if (isForAyahs) audioRepository.getAyahReciters() else audioRepository.getReciters()
            _state.update { it.copy(isLoading = false, error = answer.message, reciters = answer.data.orEmpty()) }
        }
    }

    /** What is in the player changes its voice at once, if it is of this kind. */
    fun choose(reciter: Reciter) {
        if (isForAyahs) sharedPref.ayahReciterId = reciter.id else sharedPref.reciterId = reciter.id
        _state.update { it.copy(selected = reciter.id) }
        val track = player.state.value.track ?: return
        if (track.isWholeSurah != isForAyahs) player.changeReciter(reciter.id)
    }

    companion object {
        const val KEY_AYAHS = "ayahs"
    }
}
