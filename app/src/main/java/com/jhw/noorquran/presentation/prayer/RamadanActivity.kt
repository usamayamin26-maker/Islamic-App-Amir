package com.jhw.noorquran.presentation.prayer

import android.view.LayoutInflater
import androidx.core.view.WindowCompat
import androidx.core.widget.ImageViewCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityRamadanBinding
import com.jhw.noorquran.databinding.ItemFastBinding
import com.jhw.noorquran.domain.view_models.FastRow
import com.jhw.noorquran.domain.view_models.RamadanUiState
import com.jhw.noorquran.domain.view_models.RamadanViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.SkyScrim
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.shortTime
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.fitTogether
import com.jhw.noorquran.utils.formatDate
import com.jhw.noorquran.utils.formatDays
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.sitCloseUnder
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The days until the first fast, and every fast with the end of suhoor and iftar. */
class RamadanActivity : BaseActivity<ActivityRamadanBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityRamadanBinding = ActivityRamadanBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val viewModel: RamadanViewModel by viewModel()

    override fun setupViews(): Unit = with(binding) {
        sky.keepClearOf(hero)
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_ramadan, ::finish)
        header.headerTitle.setTextColor(getColor(R.color.on_brand))
        ImageViewCompat.setImageTintList(header.backButton.root, getColorStateList(R.color.on_brand))
        SkyScrim(statusScrim, scroll, { hero.bottom }) { isDark ->
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = isDark
        }
        scroll.applyNavigationBarBottomPadding()
        with(head) { listOf(headFast, headDate, headSuhoor, headIftar).fitTogether() }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    override fun onStart() {
        super.onStart()
        viewModel.refresh()
    }

    private fun show(state: RamadanUiState) = with(binding) {
        header.showTitle(getString(R.string.ramadan_title, formatNumber(state.period.hijriYear)))
        val daysUntil = state.daysUntil
        if (daysUntil != null) {
            bigLine.text = formatDays(daysUntil)
            smallLine.setText(R.string.ramadan_until)
        } else {
            val today = state.rows.find { it.isToday }
            bigLine.text = getString(R.string.ramadan_day, formatNumber(state.period.dayOf(state.today)))
            smallLine.text = getString(
                R.string.ramadan_today,
                shortTime(today?.times?.fajr, today?.times != null),
                shortTime(today?.times?.maghrib, today?.times != null),
            )
        }
        smallLine.sitCloseUnder(bigLine)
        showNotice(state)
        state.rows.forEachIndexed { index, row ->
            val item = if (index < fasts.childCount) ItemFastBinding.bind(fasts.getChildAt(index)) else {
                ItemFastBinding.inflate(layoutInflater, fasts, true)
            }
            item.show(row, isLast = index == state.rows.lastIndex)
        }
        // A year with 29 days after one with 30.
        if (fasts.childCount > state.rows.size) fasts.removeViews(state.rows.size, fasts.childCount - state.rows.size)
    }

    private fun ItemFastBinding.show(row: FastRow, isLast: Boolean) {
        root.setBackgroundResource(
            when {
                row.isToday -> if (isLast) R.drawable.shape_row_bottom_today else R.drawable.shape_row_middle_today
                else -> if (isLast) R.drawable.shape_row_bottom_fill else R.drawable.shape_row_middle_fill
            }
        )
        cellFast.text = formatNumber(row.day)
        cellDate.text = formatDate(row.date, "EEEdMMM")
        cellSuhoor.text = shortTime(row.times?.fajr, row.times != null)
        cellIftar.text = shortTime(row.times?.maghrib, row.times != null)
    }

    private fun showNotice(state: RamadanUiState) = with(binding.notice) {
        root.visibleIf(!state.hasPlace || state.error != null)
        if (!state.hasPlace) {
            noticeIcon.setImageResource(R.drawable.ic_pin)
            noticeTitle.setText(R.string.home_needs_city)
            noticeHint.setText(R.string.home_choose_city)
            root.onClick { Screens.open(this@RamadanActivity, Screens.city(this@RamadanActivity)) }
        } else if (state.error != null) {
            noticeIcon.setImageResource(R.drawable.ic_wifi)
            noticeTitle.text = if (state.loadedDays > 0) {
                getString(R.string.ramadan_partial, formatNumber(state.loadedDays), formatNumber(state.rows.size))
            } else {
                getString(if (state.error == ApiError.NO_INTERNET) R.string.home_times_offline else R.string.home_times_failed)
            }
            noticeHint.setText(R.string.action_try_again)
            root.onClick { viewModel.load() }
        }
    }
}
