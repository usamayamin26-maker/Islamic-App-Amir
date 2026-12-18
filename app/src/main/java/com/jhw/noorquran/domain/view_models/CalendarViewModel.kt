package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.IslamicDay
import com.jhw.noorquran.domain.repository.CalendarRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.today
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One day in all three calendars. */
data class DayDates(val date: LocalDate, val hijri: HijriDate, val desi: DesiDate, val event: IslamicDay?)

data class EventRow(val event: IslamicDay, val date: LocalDate, val hijriDay: Int, val hijriMonth: Int, val daysLeft: Int)

data class CalendarUiState(
    val today: LocalDate,
    /** The month that is shown, day by day. */
    val days: List<DayDates>,
    val selected: DayDates,
    /** Those of the year that is shown, in their order. */
    val events: List<EventRow>,
    val adjustment: Int,
    val isConverterHijri: Boolean,
    /** The converter's date. */
    val converted: DayDates,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
) {
    val hijriYear: Int get() = days.first().hijri.year
    val hijriMonth: Int get() = days.first().hijri.month
    val isThisMonth: Boolean get() = today in days.first().date..days.last().date
}

/** Everything is worked out on the phone (HijriDates, DesiCalendar): the screen never needs the internet. */
class CalendarViewModel(
    private val calendarRepository: CalendarRepository,
    private val placeRepository: PlaceRepository,
    private val sharedPref: SharedPref,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private var today = placeRepository.today(clock)

    /** Months since 1 Muharram of year 0. Null: the month of today, also when that changes. */
    private var month: Int? = null
    private var selected: LocalDate? = null
    private var converted: LocalDate = today
    private var isConverterHijri = false

    private val _state = MutableStateFlow(read())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    /** On every return and at midnight. */
    fun refresh() {
        val now = placeRepository.today(clock)
        if (now == today && sharedPref.hijriAdjustment == _state.value.adjustment) return
        today = now
        show()
    }

    fun onMonthChanged(by: Int) {
        month = (shownMonth() + by).coerceIn(MONTHS)
        selected = null
        show()
    }

    fun onTodayClicked() {
        month = null
        selected = null
        show()
    }

    /** An event of the list: its month, with its day selected. */
    fun onDateOpened(date: LocalDate) {
        month = monthOf(hijri(date))
        selected = date
        show()
    }

    fun onDaySelected(date: LocalDate) {
        selected = date
        show()
    }

    /** The same setting as in Prayer settings. The same Hijri month stays in view. */
    fun onAdjusted(by: Int) {
        val shown = month ?: shownMonth().takeUnless { _state.value.isThisMonth }
        sharedPref.hijriAdjustment += by
        month = shown
        selected = null
        show()
    }

    fun onConverterSwitched(isHijri: Boolean) {
        isConverterHijri = isHijri
        show()
    }

    /** A day that the month does not have becomes its last one. */
    fun onConverterChanged(year: Int, month: Int, day: Int) {
        converted = if (isConverterHijri) {
            calendarRepository.getGregorian(year, month, day.coerceAtMost(HijriDates.monthLength(year, month)), adjustment())
        } else {
            YearMonth.of(year, month).let { it.atDay(day.coerceAtMost(it.lengthOfMonth())) }
        }
        show()
    }

    private fun show() {
        _state.value = read()
    }

    private fun adjustment() = sharedPref.hijriAdjustment
    private fun hijri(date: LocalDate) = calendarRepository.getHijri(date, adjustment())
    private fun monthOf(date: HijriDate) = date.year * 12 + date.month - 1
    private fun shownMonth() = month ?: monthOf(hijri(today))

    private fun read(): CalendarUiState {
        val shown = shownMonth()
        val year = shown / 12
        val first = calendarRepository.getGregorian(year, shown % 12 + 1, 1, adjustment())
        val events = calendarRepository.getEvents(year, adjustment()).sortedBy { it.date }
        val eventOn = events.associate { it.date to it.event }
        val days = (0L until HijriDates.monthLength(year, shown % 12 + 1)).map { dates(first.plusDays(it), eventOn) }
        return CalendarUiState(
            today = today,
            days = days,
            selected = days.find { it.date == (selected ?: today) } ?: days.first(),
            events = events.map {
                EventRow(it.event, it.date, it.event.day, it.event.month, ChronoUnit.DAYS.between(today, it.date).toInt())
            },
            adjustment = adjustment(),
            isConverterHijri = isConverterHijri,
            converted = dates(converted, emptyMap()),
            hasPrevious = shown > MONTHS.first,
            hasNext = shown < MONTHS.last,
        )
    }

    private fun dates(date: LocalDate, eventOn: Map<LocalDate, IslamicDay>) =
        DayDates(date, hijri(date), calendarRepository.getDesi(date), eventOn[date])

    companion object {
        /** The years java.time's Umm al-Qura table and people alive today have in common. */
        val HIJRI_YEARS = 1343..1500
        val GREGORIAN_YEARS = 1925..2076
        private val MONTHS = HIJRI_YEARS.first * 12..HIJRI_YEARS.last * 12 + 11
    }
}
