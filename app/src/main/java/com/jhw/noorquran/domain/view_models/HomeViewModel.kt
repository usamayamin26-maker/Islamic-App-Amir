package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.AyahDetail
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.entities.PrayerTimes
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.CalendarRepository
import com.jhw.noorquran.domain.repository.DailyContentRepository
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.HomeMoment
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where the reading stopped. */
data class ContinueReading(val surah: Surah, val ayah: Int)

/** The three cards of one day. [translation] is the ayah's, in the person's own choice of translation. */
data class DailyTexts(
    val ayah: AyahDetail?,
    val translation: String?,
    val translationLanguage: String,
    val dua: Dua?,
    val hadith: Hadith?,
)

data class HomeUiState(
    val place: Place? = null,
    val moment: HomeMoment? = null,
    val hijri: HijriDate? = null,
    val desi: DesiDate? = null,
    /** Today's times, null while there are none. */
    val times: PrayerTimes? = null,
    /** An ApiError code, when some of yesterday's, today's and tomorrow's times could not be loaded. */
    val timesError: String? = null,
    val continueReading: ContinueReading? = null,
    val goal: DailyGoal? = null,
    val daily: DailyTexts? = null,
    val dailyError: String? = null,
    val isAyahSaved: Boolean = false,
    val isOnline: Boolean = true,
    /** Everything Room has is in the state: Home is drawn only now, so nothing jumps into place. */
    val isReady: Boolean = false,
)

/**
 * Home shows what is in Room at once and asks the network for what is missing behind it. [refresh] runs
 * on every return to the screen, [onTimePassed] when the moment shown is over.
 */
class HomeViewModel(
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val calendarRepository: CalendarRepository,
    private val quranRepository: QuranRepository,
    private val goalRepository: GoalRepository,
    private val dailyContentRepository: DailyContentRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val date = MutableStateFlow<LocalDate?>(null)
    private var query: PrayerQuery? = null
    private var days: List<PrayerDay> = emptyList()
    private var timesJob: Job? = null
    private var dailyJob: Job? = null

    /** The first answers that [HomeUiState.isReady] waits for. */
    private val waitingFor = mutableSetOf(Part.TIMES, Part.DAILY, Part.READING, Part.GOAL)

    init {
        observeReading()
        observeGoal()
        observeSaved()
        observeNetwork()
    }

    fun refresh() {
        val place = placeRepository.getPlace()
        val newQuery = placeRepository.getPrayerQuery()
        if (newQuery != query) {
            query = newQuery
            days = emptyList()
            _state.update { it.copy(timesError = null) }
        }
        _state.update { it.copy(place = place) }
        showMoment()
        loadTimes()
        loadDaily()
    }

    /** A prayer has begun, the date has changed, or the sun has moved on. */
    fun onTimePassed() {
        val before = _state.value.moment?.date
        showMoment()
        if (_state.value.moment?.date != before) {
            loadTimes()
            loadDaily()
        }
    }

    fun onSaveAyahClicked() {
        val daily = _state.value.daily ?: return
        val ayah = daily.ayah ?: return
        viewModelScope.launch {
            bookmarkRepository.toggle(
                Bookmark(
                    type = BookmarkType.AYAH,
                    refId = ayah.verse.verseKey,
                    title = ayah.surah.nameEnglish,
                    arabic = ayah.verse.arabic,
                    text = daily.translation.orEmpty(),
                    savedAt = clock.millis(),
                )
            )
        }
    }

    val ayahReciterId: Int get() = sharedPref.ayahReciterId

    fun now(): Instant = clock.instant()

    private fun zone(): ZoneId = _state.value.place?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()

    private fun showMoment() {
        val moment = HomeMoment.at(clock.instant(), zone(), days) { date ->
            date in HijriDates.ramadanOn(date, sharedPref.hijriAdjustment)
        }
        _state.update { state ->
            state.copy(
                moment = moment,
                hijri = calendarRepository.getHijri(moment.date, sharedPref.hijriAdjustment),
                desi = calendarRepository.getDesi(moment.date),
                times = days.find { it.date == moment.date.toString() }?.times,
            )
        }
        date.value = moment.date
    }

    private fun loadTimes() {
        timesJob?.cancel()
        val query = query ?: return settled(Part.TIMES)
        val today = _state.value.moment?.date ?: return
        if (days.covers(today)) return settled(Part.TIMES)
        timesJob = viewModelScope.launch {
            // Yesterday's Isha lasts until today's Fajr. On the first of a month it may be out of reach.
            var answer = prayerRepository.getDays(query, today.minusDays(1), 3)
            if (answer.data == null) answer = prayerRepository.getDays(query, today, 2)
            val loaded = answer.data
            loaded?.let { days = it.days }
            // Also when only tomorrow is missing: after Isha there is then nothing to count down to.
            val error = if (loaded == null) answer.message ?: ApiError.UNKNOWN else loaded.error
            _state.update { it.copy(timesError = error) }
            showMoment()
            settled(Part.TIMES)
            // Near a month's end this also brings the next month, before it is needed without internet.
            if (loaded != null) prayerRepository.getDays(query, today, DAYS_AHEAD)
        }
    }

    /** All three at once: one change of the screen, not three. */
    private fun loadDaily() {
        dailyJob?.cancel()
        val day = _state.value.moment?.date ?: return
        dailyJob = viewModelScope.launch {
            val translation = QuranTranslation.entries.find { it.key == sharedPref.translation }
                ?: QuranTranslation.SAHIH_INTERNATIONAL
            val ayah = async { dailyContentRepository.getAyah(day, translation) }
            val dua = async { dailyContentRepository.getDua(day) }
            val hadith = async { dailyContentRepository.getHadith(day) }
            val answers = listOf(ayah.await(), dua.await(), hadith.await())
            val daily = DailyTexts(
                ayah = ayah.await().data,
                translation = ayah.await().data?.verse?.translations?.get(translation.key),
                translationLanguage = translation.languageTag,
                dua = dua.await().data,
                hadith = hadith.await().data,
            ).takeIf { answers.any { it.data != null } }
            _state.update {
                it.copy(
                    daily = daily ?: it.daily,
                    dailyError = if (daily == null && it.daily == null) answers.first().message ?: ApiError.UNKNOWN else null,
                )
            }
            settled(Part.DAILY)
        }
    }

    private fun observeReading() = viewModelScope.launch {
        quranRepository.observeLastRead().collect { last ->
            val surah = last?.let { read -> quranRepository.getSurahs().data?.find { it.number == read.surah } }
            _state.update { it.copy(continueReading = surah?.let { found -> ContinueReading(found, last.ayah) }) }
            settled(Part.READING)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeGoal() = viewModelScope.launch {
        date.filterNotNull().flatMapLatest(goalRepository::observeGoal).collect { goal ->
            _state.update { it.copy(goal = goal) }
            settled(Part.GOAL)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeSaved() = viewModelScope.launch {
        _state.map { it.daily?.ayah?.verse?.verseKey }.filterNotNull().distinctUntilChanged()
            .flatMapLatest { bookmarkRepository.observeIsSaved(BookmarkType.AYAH, it) }
            .collect { saved -> _state.update { it.copy(isAyahSaved = saved) } }
    }

    /** Back online: what could not be loaded is asked for again. */
    private fun observeNetwork() = viewModelScope.launch {
        online.collect { isOnline ->
            val cameBack = isOnline && !_state.value.isOnline
            _state.update { it.copy(isOnline = isOnline) }
            if (cameBack) refresh()
        }
    }

    private fun settled(part: Part) {
        if (waitingFor.remove(part) && waitingFor.isEmpty()) _state.update { it.copy(isReady = true) }
    }

    private fun List<PrayerDay>.covers(today: LocalDate): Boolean {
        val dates = map { it.date }
        return listOf(today.minusDays(1), today, today.plusDays(1)).all { it.toString() in dates }
    }

    private enum class Part { TIMES, DAILY, READING, GOAL }

    private companion object {
        const val DAYS_AHEAD = 14
    }
}
