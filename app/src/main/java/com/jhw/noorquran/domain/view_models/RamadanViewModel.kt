package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.entities.PrayerTimes
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.RamadanPeriod
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [times] is null when that day could not be loaded. */
data class FastRow(val day: Int, val date: LocalDate, val times: PrayerTimes?, val isToday: Boolean)

data class RamadanUiState(
    val hasPlace: Boolean,
    val period: RamadanPeriod,
    val today: LocalDate,
    /** Always all 29 or 30 days; their dates need no internet. */
    val rows: List<FastRow>,
    val isLoading: Boolean = false,
    /** An ApiError code: some or all times are missing. */
    val error: String? = null,
) {
    /** 1 on the day before the first fast; null once Ramadan has begun. */
    val daysUntil: Int? get() = (1 - period.dayOf(today)).takeIf { it > 0 }
    val loadedDays: Int get() = rows.count { it.times != null }
}

class RamadanViewModel(
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(dates())
    val state: StateFlow<RamadanUiState> = _state.asStateFlow()
    private var shown: Pair<RamadanPeriod, PrayerQuery?>? = null
    private var job: Job? = null

    init {
        viewModelScope.launch { online.collect { if (it && _state.value.error != null) load() } }
    }

    /** On every return: the Hijri adjustment, the city or the day may be another one. */
    fun refresh() {
        val new = dates()
        val key = new.period to placeRepository.getPrayerQuery()
        if (key == shown && new.today == _state.value.today && _state.value.error == null) return
        shown = key
        _state.value = new
        load()
    }

    fun load() {
        job?.cancel()
        val query = placeRepository.getPrayerQuery() ?: return
        _state.update { it.copy(isLoading = true, error = null) }
        job = viewModelScope.launch {
            val answer = prayerRepository.getRamadan(query, _state.value.period.hijriYear, sharedPref.hijriAdjustment)
            val loaded = answer.data
            val times = loaded?.days.orEmpty().associate { it.date to it.times }
            _state.update { state ->
                state.copy(
                    isLoading = false,
                    error = if (loaded == null) answer.message ?: ApiError.UNKNOWN else loaded.error,
                    rows = state.rows.map { it.copy(times = times[it.date.toString()]) },
                )
            }
        }
    }

    private fun dates(): RamadanUiState {
        val place = placeRepository.getPlace()
        val today = LocalDate.now(clock.withZone(place?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()))
        val period = HijriDates.ramadanOn(today, sharedPref.hijriAdjustment)
        return RamadanUiState(
            hasPlace = place != null,
            period = period,
            today = today,
            rows = (1..period.length).map { day ->
                val date = period.start.plusDays(day - 1L)
                FastRow(day, date, null, date == today)
            },
        )
    }
}
