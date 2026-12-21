package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.JuzPart
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.ReaderPage
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.QuranDownloadRepository
import com.jhw.noorquran.domain.repository.QuranDownloadStatus
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.JuzMap
import com.jhw.noorquran.utils.SharedPref
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is open: a juz, or a surah when [juz] is null. */
data class ReaderTarget(val surah: Int, val juz: Int? = null)

/** The ayahs of one surah. [bismillah] is null where none stands above them. */
data class ReaderSection(val surah: Surah, val bismillah: String?, val ayahs: List<Ayah>)

data class ReaderSettings(
    val isPageView: Boolean,
    val page: ReaderPage,
    val arabicSize: Int,
    val translations: List<QuranTranslation>,
)

/** One loaded surah or juz. A new one is a new object, which is how the screen knows to start over. */
class ReaderContent(
    val target: ReaderTarget,
    val sections: List<ReaderSection>,
    val translations: List<QuranTranslation>,
    val previous: Surah?, // only for a surah; a juz has its own numbers
    val next: Surah?,
)

data class ReaderUiState(
    val target: ReaderTarget,
    val settings: ReaderSettings,
    val isLoading: Boolean = true,
    val content: ReaderContent? = null,
    /** The surah that was asked for, known from the list before (or without) its ayahs. Null in a juz. */
    val surah: Surah? = null,
    /** An ApiError code: nothing of this surah can be shown. */
    val error: String? = null,
    /** The text is here, a chosen translation is not. */
    val isTranslationMissing: Boolean = false,
    val savedKeys: Set<String> = emptySet(),
)

data class QuranDownloadUiState(
    val saved: Int = 0,
    val status: QuranDownloadStatus = QuranDownloadStatus.IDLE,
    val total: Int = QURAN_SURAHS,
) {
    val isDone: Boolean get() = saved >= total
    val isActive: Boolean get() = !isDone && (status == QuranDownloadStatus.RUNNING || status == QuranDownloadStatus.WAITING)
}

private const val QURAN_SURAHS = 114

/**
 * The place (surah, ayah) lives in the [SavedStateHandle], whose first values are the intent's extras: a
 * reader that the system killed comes back to the same ayah.
 */
class ReaderViewModel(
    private val savedState: SavedStateHandle,
    private val quranRepository: QuranRepository,
    private val goalRepository: GoalRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val downloadRepository: QuranDownloadRepository,
    private val placeRepository: PlaceRepository,
    private val audioRepository: AudioRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    private val today: (ZoneId) -> LocalDate = { LocalDate.now(it) },
    private val onGoalReached: () -> Unit = {},
) : ViewModel() {

    private val script = QuranScript.UTHMANI // IndoPak: docs/release-checklist.md 4

    private val _state = MutableStateFlow(ReaderUiState(target = savedTarget(), settings = readSettings()))
    val state = _state.asStateFlow()

    /** Where the reading is. The screen reads it when it has to put itself there. */
    var place: AyahId? = savedPlace()
        private set

    private val placeToSave = MutableStateFlow<AyahId?>(null)
    private var loadJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val download: StateFlow<QuranDownloadUiState> = combine(
        _state.map { it.settings.translations }.distinctUntilChanged()
            .flatMapLatest { quranRepository.observeSavedSurahs(script, it) },
        downloadRepository.observeStatus(),
    ) { saved, status -> QuranDownloadUiState(saved.size, status) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuranDownloadUiState())

    init {
        reportOpened()
        load()
        savePlaces()
        observeSaved()
        observeNetwork()
    }

    fun load() {
        loadJob?.cancel()
        val target = _state.value.target
        val translations = _state.value.settings.translations
        // What is on screen stays there while another translation comes.
        val isNew = _state.value.content?.target != target
        _state.update { it.copy(isLoading = isNew, content = if (isNew) null else it.content, error = null) }
        loadJob = viewModelScope.launch {
            val surahs = quranRepository.getSurahs()
            val all = surahs.data ?: return@launch fail(surahs.message)
            _state.update { it.copy(surah = all.find { one -> one.number == target.surah }.takeIf { target.juz == null }) }
            val parts = if (target.juz != null) JuzMap.parts(target.juz, all) else {
                listOf(JuzPart(target.surah, 1, all.first { it.number == target.surah }.versesCount))
            }
            val loaded = loadSections(target, parts, all, translations)
            if (loaded.sections.isEmpty()) return@launch fail(loaded.error)
            val content = ReaderContent(
                target = target,
                sections = loaded.sections,
                translations = translations,
                previous = all.find { it.number == target.surah - 1 }.takeIf { target.juz == null },
                next = all.find { it.number == target.surah + 1 }.takeIf { target.juz == null },
            )
            if (place == null) place = loaded.sections.first().ayahs.first().id
            placeToSave.value = place
            _state.update { it.copy(isLoading = false, content = content, isTranslationMissing = loaded.error != null) }
        }
    }

    private class Loaded(val sections: List<ReaderSection>, val error: String?)

    private suspend fun loadSections(
        target: ReaderTarget,
        parts: List<JuzPart>,
        all: List<Surah>,
        translations: List<QuranTranslation>,
    ): Loaded = coroutineScope {
        val bismillah = async { quranRepository.getBismillah(script).data }
        val answer = if (target.juz != null) quranRepository.getJuz(target.juz, script, translations) else {
            quranRepository.getAyahs(target.surah, script, translations)
        }
        // Without internet the Arabic is still worth showing, with the translations that are here.
        val ayahs = answer.data ?: parts.flatMap { part ->
            quranRepository.getSavedAyahs(part.surah, script, translations)
                .ifEmpty { return@coroutineScope Loaded(emptyList(), answer.message) }
                .filter { it.ayah in part.fromAyah..part.toAyah }
        }
        val above = bismillah.await()
        val bySurah = ayahs.groupBy { it.surah }
        Loaded(
            sections = parts.map { part ->
                ReaderSection(
                    surah = all.first { it.number == part.surah },
                    bismillah = above.takeIf { part.fromAyah == 1 && part.surah !in NO_BISMILLAH_ABOVE },
                    ayahs = bySurah.getValue(part.surah),
                )
            },
            error = if (answer.data == null) answer.message ?: ApiError.UNKNOWN else null,
        )
    }

    private fun fail(message: String?) =
        _state.update { it.copy(isLoading = false, content = null, error = message ?: ApiError.UNKNOWN) }

    /** The next or previous surah or juz, from its beginning. */
    fun open(target: ReaderTarget) {
        savedState[KEY_JUZ] = target.juz ?: 0
        savedState[KEY_SURAH] = target.surah
        savedState[KEY_AYAH] = if (target.juz == null) 1 else 0
        place = savedPlace()
        _state.update { it.copy(target = target, surah = null) }
        reportOpened()
        load()
    }

    private fun reportOpened() = _state.value.target.takeIf { it.juz == null }?.let { AppAnalytics.surahOpened(it.surah) }

    fun onPlaceChanged(id: AyahId) {
        if (id == place) return
        place = id
        savedState[KEY_SURAH] = id.surah
        savedState[KEY_AYAH] = id.ayah
        placeToSave.value = id
    }

    fun onAyahsRead(ids: List<AyahId>) {
        if (ids.isEmpty()) return
        val zone = placeRepository.getPlace()?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()
        viewModelScope.launch { if (goalRepository.addRead(today(zone), ids)) onGoalReached() }
    }

    fun onSaveClicked(ayah: Ayah, surah: Surah) {
        val translation = _state.value.content?.translations?.firstOrNull()
        viewModelScope.launch {
            bookmarkRepository.toggle(
                Bookmark(
                    type = BookmarkType.AYAH,
                    refId = ayah.verseKey,
                    title = surah.nameEnglish,
                    arabic = ayah.arabic,
                    text = translation?.let { ayah.translations[it.key] }.orEmpty(),
                    savedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    // ---- settings ----

    fun setPageView(isPageView: Boolean) {
        sharedPref.isPageView = isPageView
        refreshSettings()
    }

    fun setPage(page: ReaderPage) {
        sharedPref.readerPage = page
        refreshSettings()
    }

    fun setArabicSize(size: Int) {
        sharedPref.arabicFontSize = size
        refreshSettings()
    }

    /** Also on every return: the translations are chosen on their own screen. */
    fun refreshSettings() {
        val settings = readSettings()
        val isOtherTranslation = settings.translations != _state.value.settings.translations
        _state.update { it.copy(settings = settings) }
        if (isOtherTranslation) load()
        if (_reciter.value != null) loadReciter()
    }

    private fun readSettings() = ReaderSettings(
        isPageView = sharedPref.isPageView,
        page = sharedPref.readerPage,
        arabicSize = sharedPref.arabicFontSize.coerceIn(ARABIC_SIZES),
        translations = listOfNotNull(sharedPref.translation, sharedPref.secondTranslation).distinct()
            .mapNotNull { key -> QuranTranslation.entries.find { it.key == key } },
    )

    val ayahReciterId: Int get() = sharedPref.ayahReciterId

    private val _reciter = MutableStateFlow<Reciter?>(null)

    /** The reader's reciter, for the settings. Known after [loadReciter]. */
    val reciter = _reciter.asStateFlow()

    fun loadReciter() {
        viewModelScope.launch {
            _reciter.value = audioRepository.getAyahReciters().data?.find { it.id == sharedPref.ayahReciterId }
        }
    }

    fun startDownload() = downloadRepository.start(script, _state.value.settings.translations)

    fun cancelDownload() = downloadRepository.cancel()

    // ---- observers ----

    /** The newest place, at most twice a second however fast the list runs. */
    private fun savePlaces() = viewModelScope.launch {
        placeToSave.filterNotNull().collect {
            quranRepository.saveLastRead(it.surah, it.ayah)
            delay(500)
        }
    }

    private fun observeSaved() = viewModelScope.launch {
        bookmarkRepository.observeBookmarks(BookmarkType.AYAH).collect { saved ->
            _state.update { state -> state.copy(savedKeys = saved.map { it.refId }.toSet()) }
        }
    }

    /** Back online: what is missing is asked for again. */
    private fun observeNetwork() = viewModelScope.launch {
        online.collect { isOnline ->
            val isMissing = _state.value.run { error != null || isTranslationMissing }
            if (isOnline && isMissing) load()
        }
    }

    private fun savedTarget() = ReaderTarget(
        surah = savedState.get<Int>(KEY_SURAH)?.takeIf { it > 0 } ?: 1,
        juz = savedState.get<Int>(KEY_JUZ)?.takeIf { it > 0 },
    )

    /** Null for a juz that is opened at its beginning, wherever that is. */
    private fun savedPlace(): AyahId? {
        val ayah = savedState.get<Int>(KEY_AYAH)?.takeIf { it > 0 } ?: return null
        return AyahId(savedState.get<Int>(KEY_SURAH) ?: return null, ayah)
    }

    companion object {
        const val KEY_SURAH = "surah"
        const val KEY_AYAH = "ayah"
        const val KEY_JUZ = "juz"
        val ARABIC_SIZES = 22..44

        /** Al-Fatihah has it as its first ayah, At-Tawbah begins without it. */
        private val NO_BISMILLAH_ABOVE = setOf(1, 9)
    }
}
