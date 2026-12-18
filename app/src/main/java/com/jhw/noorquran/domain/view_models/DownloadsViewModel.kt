package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.AudioDownload
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DownloadRow(val download: AudioDownload, val surah: Surah, val reciter: Reciter, val wait: Wait?) {
    /** Why one in the queue is not moving. */
    enum class Wait { TURN, WIFI, INTERNET }
}

data class DownloadsUiState(
    /** Null until Room has answered. */
    val rows: List<DownloadRow>? = null,
    val usedBytes: Long = 0,
    val isWifiOnly: Boolean = true,
)

class DownloadsViewModel(
    private val downloadRepository: AudioDownloadRepository,
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    sharedPref: SharedPref,
    online: Flow<Boolean>,
    unmetered: Flow<Boolean>,
) : ViewModel() {

    private val wifiOnly = MutableStateFlow(sharedPref.isWifiOnly)
    private val _state = MutableStateFlow(DownloadsUiState(isWifiOnly = wifiOnly.value))
    val state = _state.asStateFlow()

    /** ApiError codes. */
    private val _errors = MutableSharedFlow<String>()
    val errors = _errors.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(downloadRepository.observeDownloads(), online, unmetered, wifiOnly) { downloads, isOnline, isUnmetered, isWifiOnly ->
                val wait = when {
                    !isOnline -> DownloadRow.Wait.INTERNET
                    isWifiOnly && !isUnmetered -> DownloadRow.Wait.WIFI
                    else -> DownloadRow.Wait.TURN
                }
                // Both lists are in Room: without them nothing could have been downloaded.
                val surahs = quranRepository.getSurahs().data.orEmpty().associateBy { it.number }
                val reciters = audioRepository.getReciters().data.orEmpty().associateBy { it.id }
                DownloadsUiState(
                    rows = downloads.mapNotNull { one ->
                        DownloadRow(
                            download = one,
                            surah = surahs[one.surah] ?: return@mapNotNull null,
                            reciter = reciters[one.reciterId] ?: return@mapNotNull null,
                            wait = wait.takeIf { one.state == DownloadState.QUEUED },
                        )
                    }.sortedBy { !it.download.isActive },
                    usedBytes = downloads.sumOf { it.downloadedBytes },
                    isWifiOnly = isWifiOnly,
                )
            }.collect { newState -> _state.update { newState } }
        }
    }

    fun setWifiOnly(isWifiOnly: Boolean) {
        wifiOnly.value = isWifiOnly
        viewModelScope.launch { downloadRepository.setWifiOnly(isWifiOnly) }
    }

    fun tryAgain(download: AudioDownload) {
        viewModelScope.launch {
            downloadRepository.start(download.reciterId, download.surah, download.totalBytes).message?.let { _errors.emit(it) }
        }
    }

    fun remove(download: AudioDownload) {
        viewModelScope.launch { downloadRepository.remove(download.reciterId, download.surah) }
    }
}
