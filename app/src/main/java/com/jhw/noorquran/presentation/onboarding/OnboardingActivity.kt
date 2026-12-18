package com.jhw.noorquran.presentation.onboarding

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.viewpager2.widget.ViewPager2
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityOnboardingBinding
import com.jhw.noorquran.presentation.adapters.OnboardingAdapter
import com.jhw.noorquran.presentation.adapters.OnboardingPage
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.utils.applyNavigationBarBottomMargin
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.intuit.sdp.R as SdpR

/** Three pages, each under the sky of another prayer. */
class OnboardingActivity : BaseActivity<ActivityOnboardingBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityOnboardingBinding = ActivityOnboardingBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val onPage = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            if (position != shownPage) showPage(position)
        }
    }

    /** The pager reports its first page during layout, when no size can be changed any more. */
    private var shownPage = 0

    override fun setupViews(): Unit = with(binding) {
        skip.applyStatusBarTopMargin()
        next.applyNavigationBarBottomMargin()
        pages.adapter = OnboardingAdapter()
        // All three skies are ready before the first swipe.
        pages.offscreenPageLimit = OnboardingPage.entries.size - 1
        repeat(OnboardingPage.entries.size) { dots.addView(View(this@OnboardingActivity)) }
        showPage(0)
        pages.registerOnPageChangeCallback(onPage)
        skip.expandTouchTarget()
        skip.onClick { leave() }
        next.onClick(0) {
            if (pages.currentItem == OnboardingPage.entries.lastIndex) leave() else pages.currentItem += 1
        }
        onBackPressedDispatcher.addCallback(this@OnboardingActivity) {
            if (pages.currentItem > 0) pages.currentItem -= 1 else moveTaskToBack(true)
        }
    }

    private fun showPage(position: Int) = with(binding) {
        shownPage = position
        next.setText(if (position == OnboardingPage.entries.lastIndex) R.string.action_start else R.string.action_next)
        val size = resources.getDimensionPixelSize(SdpR.dimen._7sdp)
        val wide = resources.getDimensionPixelSize(SdpR.dimen._21sdp)
        for (index in 0 until dots.childCount) {
            val isOn = index == position
            with(dots.getChildAt(index)) {
                setBackgroundResource(if (isOn) R.drawable.shape_dot_on else R.drawable.shape_dot)
                layoutParams = LinearLayout.LayoutParams(if (isOn) wide else size, size).apply {
                    marginEnd = resources.getDimensionPixelSize(SdpR.dimen._6sdp)
                }
            }
        }
    }

    private fun leave() {
        startActivity(Intent(this, SetupActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        binding.pages.unregisterOnPageChangeCallback(onPage)
        super.onDestroy()
    }
}
