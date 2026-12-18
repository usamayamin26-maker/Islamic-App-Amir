package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.PrayerTimes
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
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

data class MonthRow(val date: LocalDate, val hijri: HijriDate, val times: PrayerTimes, val isToday: Boolean)

data class MonthTimesUiState(
    val place: Place? = null,
    val month: YearMonth,
    /** The Hijri dates of the month's first and last day. */
    val hijri: Pair<HijriDate, HijriDate>,
    /** Null while loading, and with an [error]. */
    val rows: List<MonthRow>? = null,
    val error: String? = null,
)

class MonthTimesViewModel(
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val sharedPref: SharedPref,
    private val online: Flow<Boolean>,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val place = placeRepository.getPlace()
    private val today: LocalDate =
        LocalDate.now(clock.withZone(place?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()))
    private val _state = MutableStateFlow(empty(YearMonth.from(today)))
    val state: StateFlow<MonthTimesUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        load()
        viewModelScope.launch { online.collect { if (it && _state.value.error != null) load() } }
    }

    fun onMonthChanged(by: Long) {
        _state.value = empty(_state.value.month.plusMonths(by))
        load()
    }

    fun load() {
        val query = placeRepository.getPrayerQuery() ?: return
        val month = _state.value.month
        job?.cancel()
        _state.update { it.copy(error = null) }
        job = viewModelScope.launch {
            val answer = prayerRepository.getMonth(query, month)
            val rows = answer.data?.map { day ->
                val date = LocalDate.parse(day.date)
                MonthRow(date, HijriDates.of(date, sharedPref.hijriAdjustment), day.times, date == today)
            }
            _state.update { it.copy(rows = rows, error = if (rows == null) answer.message ?: ApiError.UNKNOWN else null) }
        }
    }

    private fun empty(month: YearMonth) = MonthTimesUiState(
        place = place,
        month = month,
        hijri = HijriDates.of(month.atDay(1), sharedPref.hijriAdjustment) to
            HijriDates.of(month.atEndOfMonth(), sharedPref.hijriAdjustment),
    )
}
