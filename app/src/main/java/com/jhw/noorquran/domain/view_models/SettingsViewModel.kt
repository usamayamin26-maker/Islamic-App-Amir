package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.ReaderPage
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.StorageUse
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.StorageRepository
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val languageTag: String = "en",
    val translations: List<QuranTranslation> = emptyList(),
    val reciter: Reciter? = null,
    val prayerMethod: String = "",
    val asrMadhab: String = "",
    val isPageView: Boolean = false,
    val page: ReaderPage = ReaderPage.LIGHT,
    val arabicSize: Int = 0,
    val downloadCount: Int = 0,
    val downloadBytes: Long = 0,
    /** Null while it is being counted. */
    val storage: StorageUse? = null,
    val isClearing: Boolean = false,
)

sealed interface SettingsUiEvent {
    data object TextsCleared : SettingsUiEvent
}

/** What each choice is set to now, read again on every return: the choices are made on their own screens. */
class SettingsViewModel(
    private val sharedPref: SharedPref,
    private val audioRepository: AudioRepository,
    private val downloadRepository: AudioDownloadRepository,
    private val storageRepository: StorageRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    private val _events = MutableSharedFlow<SettingsUiEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    private var storageJob: Job? = null

    init {
        viewModelScope.launch {
            downloadRepository.observeDownloads().collect { downloads ->
                val complete = downloads.filter { it.state == DownloadState.COMPLETE }
                _state.update { it.copy(downloadCount = complete.size, downloadBytes = complete.sumOf { d -> d.totalBytes }) }
            }
        }
    }

    fun refresh() {
        _state.update {
            it.copy(
                languageTag = sharedPref.languageTag,
                translations = listOfNotNull(sharedPref.translation, sharedPref.secondTranslation).distinct()
                    .mapNotNull { key -> QuranTranslation.entries.find { t -> t.key == key } },
                prayerMethod = sharedPref.prayerMethod,
                asrMadhab = sharedPref.asrMadhab,
                isPageView = sharedPref.isPageView,
                page = sharedPref.readerPage,
                arabicSize = sharedPref.arabicFontSize.coerceIn(ReaderViewModel.ARABIC_SIZES),
            )
        }
        viewModelScope.launch {
            // Saved reciters answer without the internet; without them the row shows no name.
            val reciter = audioRepository.getReciters().data?.find { it.id == sharedPref.reciterId }
            _state.update { it.copy(reciter = reciter) }
        }
        countStorage()
    }

    fun setPageView(isPageView: Boolean) {
        sharedPref.isPageView = isPageView
        _state.update { it.copy(isPageView = isPageView) }
    }

    fun setPage(page: ReaderPage) {
        sharedPref.readerPage = page
        _state.update { it.copy(page = page) }
    }

    fun setArabicSize(size: Int) {
        sharedPref.arabicFontSize = size
        _state.update { it.copy(arabicSize = size) }
    }

    fun clearTexts() {
        if (_state.value.isClearing) return
        _state.update { it.copy(isClearing = true) }
        viewModelScope.launch {
            storageRepository.clearTexts()
            _state.update { it.copy(isClearing = false) }
            _events.emit(SettingsUiEvent.TextsCleared)
            countStorage()
        }
    }

    private fun countStorage() {
        storageJob?.cancel()
        storageJob = viewModelScope.launch {
            val use = storageRepository.getUse()
            _state.update { it.copy(storage = use) }
        }
    }
}
