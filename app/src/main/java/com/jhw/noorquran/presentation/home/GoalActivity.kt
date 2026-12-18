package com.jhw.noorquran.presentation.home

import android.view.LayoutInflater
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.slider.Slider
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityGoalBinding
import com.jhw.noorquran.databinding.ViewGoalNumberBinding
import com.jhw.noorquran.domain.entities.GoalStats
import com.jhw.noorquran.domain.view_models.GoalViewModel
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.GoalMath
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Today's ayahs against a target, and the days before. */
class GoalActivity : BaseActivity<ActivityGoalBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityGoalBinding = ActivityGoalBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: GoalViewModel by viewModel()
    private var isSliding = false

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_goal, ::finish)
        scroll.applyNavigationBarBottomPadding()
        streak.numberLabel.setText(R.string.goal_streak)
        best.numberLabel.setText(R.string.goal_best)
        month.numberLabel.setText(R.string.goal_month)
        target.addOnChangeListener { _, value, isByHand ->
            showTarget(value.toInt())
            // A key or TalkBack changes it without a touch.
            if (isByHand && !isSliding) viewModel.onTargetChanged(value.toInt())
        }
        target.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                isSliding = true
            }

            override fun onStopTrackingTouch(slider: Slider) {
                isSliding = false
                viewModel.onTargetChanged(slider.value.toInt())
            }
        })
    }

    override fun observeState() {
        viewModel.state.collectState { it?.let(::show) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    viewModel.refresh()
                    delay(1_000)
                }
            }
        }
    }

    private fun showTarget(value: Int) {
        binding.targetTitle.text = getString(R.string.goal_each_day, formatNumber(value))
    }

    private fun show(stats: GoalStats) = with(binding) {
        val today = stats.today
        ring.max = today.target
        ring.setProgressCompat(today.read.coerceAtMost(today.target), false)
        ringText.text = getString(R.string.goal_ring, formatNumber(today.read), formatNumber(today.target))
        progressLine.text = getString(R.string.goal_progress, formatNumber(today.read), formatNumber(today.target))
        leftLine.text = if (today.isReached) getString(R.string.goal_reached) else {
            getString(R.string.goal_left, formatNumber(today.target - today.read))
        }
        if (!isSliding) {
            // A slider refuses a value between its steps.
            val step = GoalMath.TARGET_STEP
            target.value = (today.target / step * step).coerceIn(GoalMath.TARGETS).toFloat()
            showTarget(today.target)
        }
        week.show(stats.week.map { it.read }, today.date, stats.week.map { it.target })
        streak.show(stats.streak)
        best.show(stats.bestStreak)
        month.show(stats.monthTotal)
    }

    private fun ViewGoalNumberBinding.show(value: Int) {
        numberValue.text = formatNumber(value)
    }
}
