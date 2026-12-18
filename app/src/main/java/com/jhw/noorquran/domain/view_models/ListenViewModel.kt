package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.AudioDownload
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.SearchText
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ListenUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val reciter: Reciter? = null,
    /** The 114 surahs, or the ones that fit what is typed. */
    val surahs: List<Surah> = emptyList(),
    /** Of this reciter, by surah. */
    val downloads: Map<Int, AudioDownload> = emptyMap(),
    /** The surah whose size is being asked for. */
    val asking: Int? = null,
)

sealed interface ListenEvent {
    /** The size is known: download it? */
    data class AskDownload(val surah: Surah, val reciter: Reciter, val size: Long, val waitsForWifi: Boolean) : ListenEvent
    data class Failed(val error: String) : ListenEvent
}

class ListenViewModel(
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val downloadRepository: AudioDownloadRepository,
    private val player: AudioPlayer,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    unmetered: Flow<Boolean>,
) : ViewModel() {

    private val _state = MutableStateFlow(ListenUiState())
    val state = _state.asStateFlow()
    private val _events = MutableSharedFlow<ListenEvent>()
    val events = _events.asSharedFlow()

    private var all: List<Surah> = emptyList()
    private var downloads: List<AudioDownload> = emptyList()
    private var query = ""
    private var isUnmetered = false
    private var loadJob: Job? = null
    private var sizeJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            downloadRepository.observeDownloads().collect {
                downloads = it
                showDownloads()
            }
        }
        viewModelScope.launch { online.collect { isOnline -> if (isOnline && _state.value.error != null) load() } }
        viewModelScope.launch { unmetered.collect { isUnmetered = it } }
    }

    /** Also on every return: the reciter is chosen on another screen. */
    fun refresh() {
        if (_state.value.reciter?.id != sharedPref.reciterId) load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = it.surahs.isEmpty(), error = null) }
            val surahs = quranRepository.getSurahs()
            val reciters = audioRepository.getReciters()
            all = surahs.data.orEmpty()
            val error = surahs.message ?: reciters.message
            _state.update {
                it.copy(
                    isLoading = false,
                    error = error,
                    surahs = if (error == null) SearchText.filterSurahs(all, query) else emptyList(),
                    reciter = reciters.data?.run { find { one -> one.id == sharedPref.reciterId } ?: firstOrNull() },
                )
            }
            showDownloads()
        }
    }

    private fun showDownloads() = _state.update { state ->
        state.copy(downloads = downloads.filter { it.reciterId == state.reciter?.id }.associateBy { it.surah })
    }

    fun filter(text: String) {
        query = text
        if (_state.value.error == null) _state.update { it.copy(surahs = SearchText.filterSurahs(all, text)) }
    }

    /** The surah that is in the player is paused or goes on, any other begins. */
    fun onSurahClicked(surah: Surah) {
        val reciter = _state.value.reciter ?: return
        val track = player.state.value.track
        val isCurrent = track != null && track.isWholeSurah && track.surah == surah.number && track.reciterId == reciter.id
        if (isCurrent) player.toggle() else player.playSurah(reciter.id, surah.number)
    }

    /** First the size, then the question. */
    fun onDownloadClicked(surah: Surah) {
        val reciter = _state.value.reciter ?: return
        sizeJob?.cancel()
        sizeJob = viewModelScope.launch {
            _state.update { it.copy(asking = surah.number) }
            try {
                val size = downloadRepository.getSize(reciter.id, surah.number)
                val bytes = size.data
                _events.emit(
                    if (bytes == null) ListenEvent.Failed(size.message ?: ApiError.UNKNOWN) else {
                        ListenEvent.AskDownload(surah, reciter, bytes, sharedPref.isWifiOnly && !isUnmetered)
                    }
                )
            } finally {
                _state.update { if (it.asking == surah.number) it.copy(asking = null) else it }
            }
        }
    }

    fun download(wish: ListenEvent.AskDownload) {
        viewModelScope.launch {
            downloadRepository.start(wish.reciter.id, wish.surah.number, wish.size).message
                ?.let { _events.emit(ListenEvent.Failed(it)) }
        }
    }

    fun cancelDownload(download: AudioDownload) {
        viewModelScope.launch { downloadRepository.remove(download.reciterId, download.surah) }
    }
}
