package com.jhw.noorquran.presentation.calendar

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityCalendarBinding
import com.jhw.noorquran.databinding.ItemCalendarDayBinding
import com.jhw.noorquran.databinding.ItemEventBinding
import com.jhw.noorquran.domain.view_models.CalendarUiState
import com.jhw.noorquran.domain.view_models.CalendarViewModel
import com.jhw.noorquran.domain.view_models.DayDates
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.desiText
import com.jhw.noorquran.presentation.components.hijriMonth
import com.jhw.noorquran.presentation.components.hijriText
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.presentation.components.signedNumber
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.firstDayOfWeek
import com.jhw.noorquran.utils.formatDate
import com.jhw.noorquran.utils.formatDays
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** A Hijri month with the Gregorian days, the year's events, and a converter. */
class CalendarActivity : BaseActivity<ActivityCalendarBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCalendarBinding = ActivityCalendarBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: CalendarViewModel by viewModel()
    private val screenAds: ScreenAds by inject()
    private var weekStart = DayOfWeek.MONDAY
    private val cells = mutableListOf<ItemCalendarDayBinding>()

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_calendar, screenAds.back(this@CalendarActivity, AdPlace.CALENDAR))
        screenAds.slots(this@CalendarActivity, this@CalendarActivity, AdPlace.CALENDAR, adSlotTop, adSlotMid, adSlotBottom)
        header.headerAction.setText(R.string.prayer_today)
        header.headerAction.onClick(button = "today") { viewModel.onTodayClicked() }
        scroll.applyNavigationBarBottomPadding()
        addGrid()
        previousMonth.onClick(0) { viewModel.onMonthChanged(-1) }
        nextMonth.onClick(0) { viewModel.onMonthChanged(1) }
        adjustLess.onClick(0) { viewModel.onAdjusted(-1) }
        adjustMore.onClick(0) { viewModel.onAdjusted(1) }
        listOf(previousMonth, nextMonth, adjustLess, adjustMore).forEach { it.expandTouchTarget() }
        converterKind.setUp(R.string.calendar_gregorian, R.string.calendar_hijri) { viewModel.onConverterSwitched(it == 1) }
        listOf(pickerDay, pickerMonth, pickerYear).forEach { picker ->
            picker.setOnValueChangedListener { _, _, _ ->
                viewModel.onConverterChanged(pickerYear.value, pickerMonth.value, pickerDay.value)
            }
        }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    viewModel.refresh()
                    delay(1_000)
                }
            }
        }
    }

    /** Six weeks of seven days, filled again for each month. */
    private fun addGrid() = with(binding) {
        weekStart = firstDayOfWeek()
        val anyMonday = LocalDate.of(2024, 1, 1)
        repeat(DAYS) { index ->
            val day = TextView(ContextThemeWrapper(root.context, R.style.Text_Noor_Cell_Head), null, 0, R.style.Text_Noor_Cell_Head)
            day.text = weekdayLetter(anyMonday.plusDays(weekStart.ordinal + index.toLong()))
            weekdays.addView(day, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        repeat(WEEKS) {
            val week = LinearLayout(root.context)
            weeks.addView(week)
            repeat(DAYS) { cells += ItemCalendarDayBinding.inflate(layoutInflater, week, true) }
        }
    }

    /** "T". Android has only Latin letters for Urdu: there it is the short name, "جمعرات". */
    private fun weekdayLetter(day: LocalDate): String {
        val letter = formatDate(day, "EEEEE")
        val name = formatDate(day, "EEE")
        val isForeign = letter.first() in 'A'..'Z' && Character.UnicodeScript.of(name.first().code) != Character.UnicodeScript.LATIN
        return if (isForeign) name else letter
    }

    // ---- state ----

    private fun show(state: CalendarUiState): Unit = with(binding) {
        header.showTitle(getString(R.string.weekday_date, hijriMonth(state.hijriMonth), formatNumber(state.hijriYear)))
        header.showSubtitle(getString(R.string.tool_calendar))
        monthSpan.text = gregorianMonths(state.days.first().date, state.days.last().date)
        header.headerAction.visibleIf(!state.isThisMonth)
        previousMonth.showEnabled(state.hasPrevious)
        nextMonth.showEnabled(state.hasNext)
        showGrid(state)
        showDay(state.selected)
        adjustment.text = signedNumber(state.adjustment)
        adjustLess.showEnabled(state.adjustment > HijriDates.ADJUSTMENTS.first)
        adjustMore.showEnabled(state.adjustment < HijriDates.ADJUSTMENTS.last)
        showEvents(state)
        showConverter(state)
    }

    private fun ImageView.showEnabled(isOn: Boolean) {
        isEnabled = isOn
        alpha = if (isOn) 1f else DISABLED_ALPHA
    }

    /** "December 2026 - January 2027": a Hijri month nearly always lies in two. */
    private fun gregorianMonths(first: LocalDate, last: LocalDate): String {
        val end = formatDate(last, "MMMMy")
        return when {
            first.month == last.month -> end
            first.year == last.year -> getString(R.string.from_to, formatDate(first, "LLLL"), end)
            else -> getString(R.string.from_to, formatDate(first, "MMMMy"), end)
        }
    }

    private fun showGrid(state: CalendarUiState) {
        val blanks = HijriDates.daysBefore(state.days.first().date.dayOfWeek, weekStart)
        cells.forEachIndexed { index, cell -> cell.show(state.days.getOrNull(index - blanks), state) }
        val weeksNeeded = (blanks + state.days.size + DAYS - 1) / DAYS
        repeat(WEEKS) { binding.weeks.getChildAt(it).visibleIf(it < weeksNeeded) }
    }

    private fun ItemCalendarDayBinding.show(day: DayDates?, state: CalendarUiState) {
        root.visibility = if (day == null) View.INVISIBLE else View.VISIBLE
        if (day == null) return
        val isToday = day.date == state.today
        val isSelected = day.date == state.selected.date
        dayHijri.text = formatNumber(day.hijri.day)
        dayGregorian.text = formatNumber(day.date.dayOfMonth)
        root.setBackgroundResource(
            when {
                isToday -> R.drawable.shape_day_today
                day.event != null -> R.drawable.shape_day_event
                else -> R.drawable.shape_day
            }
        )
        root.foreground = if (isSelected) ContextCompat.getDrawable(root.context, R.drawable.shape_day_selected) else null
        root.isSelected = isSelected
        val (first, second) = when {
            isToday -> R.color.on_brand to R.color.on_brand_caption
            day.event != null -> R.color.on_accent_soft to R.color.on_accent_soft
            else -> R.color.text_primary to R.color.text_secondary
        }
        dayHijri.setTextColor(getColor(first))
        dayGregorian.setTextColor(getColor(second))
        root.contentDescription = listOfNotNull(
            hijriText(day.hijri),
            formatDate(day.date, "EEEEdMMMMy"),
            getString(R.string.prayer_today).takeIf { isToday },
            day.event?.let { getString(it.label) },
        ).joinToString(", ")
        root.onClick(0, button = "day_item") { viewModel.onDaySelected(day.date) }
    }

    private fun showDay(day: DayDates) = with(binding) {
        dayHijri.text = hijriText(day.hijri)
        dayGregorian.text = formatDate(day.date, "EEEEdMMMMy")
        dayDesi.text = desiText(day.desi)
        dayEvent.visibleIf(day.event != null)
        day.event?.let { dayEvent.setText(it.label) }
    }

    private fun showEvents(state: CalendarUiState) = with(binding) {
        eventsTitle.text = getString(R.string.calendar_events, formatNumber(state.hijriYear))
        state.events.forEachIndexed { index, event ->
            val row = if (index < events.childCount) ItemEventBinding.bind(events.getChildAt(index)) else {
                ItemEventBinding.inflate(layoutInflater, events, true)
            }
            row.eventName.setText(event.event.label)
            row.eventDates.text = getString(
                R.string.details_two,
                getString(R.string.weekday_date, formatNumber(event.hijriDay), hijriMonth(event.hijriMonth)),
                formatDate(event.date, "EEEdMMMy"),
            )
            val isPast = event.daysLeft < 0
            row.eventLeft.visibleIf(!isPast)
            row.eventLeft.text = if (event.daysLeft == 0) getString(R.string.prayer_today) else formatDays(event.daysLeft.coerceAtLeast(0))
            row.eventName.setTextColor(getColor(if (isPast) R.color.text_secondary else R.color.text_primary))
            row.root.showAsCardRow(index, state.events.size)
            row.root.onClick(button = "event_item") {
                viewModel.onDateOpened(event.date)
                scroll.smoothScrollTo(0, 0)
            }
        }
    }

    // ---- converter ----

    private fun showConverter(state: CalendarUiState) = with(binding) {
        converterKind.selected = if (state.isConverterHijri) 1 else 0
        val day = state.converted
        if (state.isConverterHijri) {
            pickerDay.set(1..day.hijri.monthLength, day.hijri.day)
            pickerMonth.set(1..12, day.hijri.month) { hijriMonth(it) }
            pickerYear.set(CalendarViewModel.HIJRI_YEARS, day.hijri.year)
            convertedFirst.text = formatDate(day.date, "EEEEdMMMMy")
        } else {
            pickerDay.set(1..day.date.lengthOfMonth(), day.date.dayOfMonth)
            pickerMonth.set(1..12, day.date.monthValue) { formatDate(YearMonth.of(2024, it).atDay(1), "LLLL") }
            pickerYear.set(CalendarViewModel.GREGORIAN_YEARS, day.date.year)
            convertedFirst.text = getString(R.string.weekday_comma, formatDate(day.date, "EEEE"), hijriText(day.hijri))
        }
        convertedSecond.text = desiText(day.desi)
    }

    /** The labels are only made again when there are others: a wheel stops turning at a change. */
    private fun NumberPicker.set(range: IntRange, selected: Int, label: (Int) -> String = { formatNumber(it) }) {
        val key = range to label(range.first)
        if (tag != key) {
            tag = key
            displayedValues = null
            minValue = range.first
            maxValue = range.last
            displayedValues = range.map(label).toTypedArray()
            wrapSelectorWheel = range.last - range.first < WRAPS_UNTIL
        }
        if (value != selected) value = selected
    }

    private companion object {
        const val DAYS = 7
        const val WEEKS = 6
        const val DISABLED_ALPHA = 0.3f
        const val WRAPS_UNTIL = 31
    }
}
