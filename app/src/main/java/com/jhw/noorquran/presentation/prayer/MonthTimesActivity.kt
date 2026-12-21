package com.jhw.noorquran.presentation.prayer

import android.view.LayoutInflater
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityMonthTimesBinding
import com.jhw.noorquran.databinding.ItemMonthDayBinding
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.view_models.MonthRow
import com.jhw.noorquran.domain.view_models.MonthTimesUiState
import com.jhw.noorquran.domain.view_models.MonthTimesViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.hijriMonth
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.presentation.components.prayerTime
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.shortTime
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.fitTogether
import com.jhw.noorquran.utils.formatDate
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.shareText
import com.jhw.noorquran.utils.visibleIf
import java.time.YearMonth
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** A whole month in one table. */
class MonthTimesActivity : BaseActivity<ActivityMonthTimesBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityMonthTimesBinding = ActivityMonthTimesBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: MonthTimesViewModel by viewModel()
    private val screenAds: ScreenAds by inject()
    private val adapter = MonthAdapter()

    /** Today is scrolled to once, not again after every return. */
    private var scrolledFor: YearMonth? = null

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.month_title, screenAds.back(this@MonthTimesActivity, AdPlace.MONTH_TIMES))
        adSlotBottom.applyNavigationBarBottomPadding()
        screenAds.slot(this@MonthTimesActivity, this@MonthTimesActivity, adSlotBottom, AdPlace.MONTH_TIMES)
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_share, R.string.action_share) { share() }
        previousMonth.onClick(0) { viewModel.onMonthChanged(-1) }
        nextMonth.onClick(0) { viewModel.onMonthChanged(1) }
        listOf(previousMonth, nextMonth).forEach { it.expandTouchTarget() }
        with(head) { listOf<TextView>(headDay, headFajr, headSunrise, headDhuhr, headAsr, headMaghrib, headIsha).fitTogether() }
        list.applyNavigationBarBottomPadding()
        list.itemAnimator = null
        list.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: MonthTimesUiState) = with(binding) {
        header.showTitle(formatDate(state.month.atDay(1), "MMMMy"))
        header.showSubtitle(state.place?.nameIn(appLocale.language).orEmpty())
        hijriMonths.text = hijriMonthsText(state.hijri)
        val rows = state.rows
        header.headerIconSecond.visibleIf(rows != null)
        table.visibleIf(rows != null)
        val hasPlace = state.place != null
        loading.root.showSpinner(rows == null && state.error == null && hasPlace)
        when {
            !hasPlace -> with(this.state) {
                root.visibleIf(true)
                stateIcon.setImageResource(R.drawable.ic_pin)
                stateTitle.setText(R.string.home_needs_city)
                stateMessage.setText(R.string.setup_intro)
                stateButton.setText(R.string.home_choose_city)
                stateButton.onClick {
                    Screens.open(this@MonthTimesActivity, Screens.city(this@MonthTimesActivity))
                    finish()
                }
            }
            state.error != null -> this.state.showError(state.error, R.string.offline_prayer_message, viewModel::load)
            else -> this.state.root.gone()
        }
        if (rows == null) return
        adapter.items = rows
        if (scrolledFor != state.month) {
            scrolledFor = state.month
            val today = rows.indexOfFirst { it.isToday }
            // Three days of the past stay in sight.
            (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset((today - 3).coerceAtLeast(0), 0)
        }
    }

    /** "Jumada al-Akhirah - Rajab 1448" */
    private fun hijriMonthsText(hijri: Pair<HijriDate, HijriDate>): String {
        val (first, last) = hijri
        fun text(date: HijriDate) = getString(R.string.weekday_date, hijriMonth(date.month), formatNumber(date.year))
        return when {
            first.month == last.month -> text(last)
            first.year == last.year -> getString(R.string.from_to, hijriMonth(first.month), text(last))
            else -> getString(R.string.from_to, text(first), text(last))
        }
    }

    /** One line for each day: it stays readable in every messenger. */
    private fun share() {
        val state = viewModel.state.value
        val rows = state.rows ?: return
        val title = getString(
            R.string.month_share_title, state.place?.nameIn(appLocale.language).orEmpty(), formatDate(state.month.atDay(1), "MMMMy"),
        )
        val lines = rows.map { row ->
            val times = Prayer.entries.map { getString(R.string.weekday_date, getString(it.label), prayerTime(row.times, it)) }.toMutableList()
            times.add(1, getString(R.string.weekday_date, getString(R.string.prayer_sunrise), shortTime(row.times.sunrise, true)))
            "${formatDate(row.date, "EEEdMMM")}: ${times.joinToString(", ")}"
        }
        shareText((listOf(title, "") + lines).joinToString("\n"), getString(R.string.action_share))
    }

    private class MonthAdapter : RowAdapter<MonthRow, ItemMonthDayBinding>(ItemMonthDayBinding::inflate) {
        override fun ItemMonthDayBinding.bind(item: MonthRow, index: Int) {
            val context = root.context
            val isLast = index == itemCount - 1
            root.setBackgroundResource(
                when {
                    item.isToday -> if (isLast) R.drawable.shape_row_bottom_today else R.drawable.shape_row_middle_today
                    else -> if (isLast) R.drawable.shape_row_bottom_fill else R.drawable.shape_row_middle_fill
                }
            )
            cellDay.text = context.getString(
                R.string.weekday_date, context.formatNumber(item.date.dayOfMonth), context.formatDate(item.date, "EEE"),
            )
            cellHijri.text = context.formatNumber(item.hijri.day)
            cellFajr.text = context.prayerTime(item.times, Prayer.FAJR)
            cellSunrise.text = context.shortTime(item.times.sunrise, isLoaded = true)
            cellDhuhr.text = context.prayerTime(item.times, Prayer.DHUHR)
            cellAsr.text = context.prayerTime(item.times, Prayer.ASR)
            cellMaghrib.text = context.prayerTime(item.times, Prayer.MAGHRIB)
            cellIsha.text = context.prayerTime(item.times, Prayer.ISHA)
        }
    }
}
