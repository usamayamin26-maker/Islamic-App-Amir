package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.HomeMoment
import com.jhw.noorquran.utils.QiblaMath
import com.jhw.noorquran.utils.RamadanPeriod
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PrayerUiState(
    val place: Place? = null,
    /** Today in the place's own time zone. */
    val today: LocalDate? = null,
    /** The day shown. */
    val date: LocalDate? = null,
    val hijri: HijriDate? = null,
    /** The shown day's times, null while there are none. */
    val day: PrayerDay? = null,
    /** An ApiError code: the shown day could not be loaded. */
    val error: String? = null,
    /** Today's sky and current prayer. */
    val moment: HomeMoment? = null,
    val alertsOn: Set<Prayer> = emptySet(),
    val method: String = "",
    val madhab: String = "",
    val qibla: Double? = null,
    val ramadan: RamadanPeriod? = null,
    /** A GPS place, and the phone is in another time zone now. */
    val hasMoved: Boolean = false,
    /** The last day on the phone, when fewer than three are left and there is no internet. */
    val savedUntil: LocalDate? = null,
) {
    val isToday: Boolean get() = date != null && date == today
}

/** [refresh] runs on every return to the screen, [onTimePassed] when the moment shown is over. */
class PrayerViewModel(
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(PrayerUiState())
    val state: StateFlow<PrayerUiState> = _state.asStateFlow()

    private var query: PrayerQuery? = null
    private var isOnline = true

    /** Every day loaded so far for [query], by date. */
    private val days = mutableMapOf<String, PrayerDay>()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            online.collect { isOnlineNow ->
                val cameBack = isOnlineNow && !isOnline
                isOnline = isOnlineNow
                if (cameBack) refresh() else showSavedUntil()
            }
        }
    }

    fun now(): Instant = clock.instant()

    fun refresh() {
        val newQuery = placeRepository.getPrayerQuery()
        if (newQuery != query) {
            query = newQuery
            days.clear()
        }
        val place = placeRepository.getPlace()
        _state.update {
            it.copy(
                place = place,
                error = null,
                alertsOn = Prayer.entries.filter(sharedPref::isAlertOn).toSet(),
                method = sharedPref.prayerMethod,
                madhab = sharedPref.asrMadhab,
                qibla = place?.let { found -> QiblaMath.bearing(found.latitude, found.longitude) },
                hasMoved = placeRepository.hasPhoneMoved(),
            )
        }
        onTimePassed()
        load()
    }

    /** A prayer has begun or the date has changed. Whoever was looking at today goes on to the new today. */
    fun onTimePassed() {
        val zone = _state.value.place?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()
        val moment = HomeMoment.at(clock.instant(), zone, days.values.sortedBy { it.date })
        val isNewDay = _state.value.today != null && _state.value.today != moment.date
        _state.update {
            it.copy(
                moment = moment,
                today = moment.date,
                date = if (it.date == null || it.isToday) moment.date else it.date,
                ramadan = HijriDates.ramadanOn(moment.date, sharedPref.hijriAdjustment),
            )
        }
        showDay()
        if (isNewDay) load()
    }

    fun onDayChanged(by: Long) = show(_state.value.date?.plusDays(by))

    fun onTodayClicked() = show(_state.value.today)

    fun onAlertChanged(prayer: Prayer, isOn: Boolean) {
        sharedPref.setAlertOn(prayer, isOn)
        AppAnalytics.prayerAlertsChanged(isOn)
        _state.update { it.copy(alertsOn = Prayer.entries.filter(sharedPref::isAlertOn).toSet()) }
    }

    private fun show(date: LocalDate?) {
        if (date == null || date == _state.value.date) return
        _state.update { it.copy(date = date, error = null) }
        showDay()
        load()
    }

    private fun showDay() = _state.update {
        val date = it.date ?: return@update it
        it.copy(day = days[date.toString()], hijri = HijriDates.of(date, sharedPref.hijriAdjustment))
    }

    /** The shown day and those around today, each with its whole month. */
    private fun load() {
        job?.cancel()
        val query = query ?: return
        val today = _state.value.today ?: return
        val date = _state.value.date ?: return
        job = viewModelScope.launch {
            // The shown day first; then what "now" and "next" need at a month's end.
            val months = listOf(date, today, today.plusDays(1), today.minusDays(1)).map(YearMonth::from).distinct()
            months.forEach { month ->
                if (days.containsKey(month.atDay(1).toString())) return@forEach
                val answer = prayerRepository.getMonth(query, month)
                answer.data?.forEach { days[it.date] = it }
                if (month == YearMonth.from(date) && answer.data == null) {
                    _state.update { it.copy(error = answer.message ?: ApiError.UNKNOWN) }
                }
                onTimePassed()
            }
            showSavedUntil()
        }
    }

    private suspend fun showSavedUntil() {
        val query = query ?: return
        val today = _state.value.today ?: return
        val saved = if (isOnline) ENOUGH_DAYS else prayerRepository.getSavedDays(query, today, ENOUGH_DAYS).size
        _state.update { it.copy(savedUntil = if (saved in 1 until ENOUGH_DAYS) today.plusDays(saved - 1L) else null) }
    }

    private companion object {
        const val ENOUGH_DAYS = 3
    }
}
