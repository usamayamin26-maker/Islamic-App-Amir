package com.jhw.noorquran.presentation.onboarding

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.viewpager2.widget.ViewPager2
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.databinding.ActivityOnboardingBinding
import com.jhw.noorquran.presentation.adapters.OnboardingAdapter
import com.jhw.noorquran.presentation.adapters.OnboardingPage
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.utils.applyNavigationBarBottomMargin
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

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
    private var isNativeShown = false

    override fun setupViews(): Unit = with(binding) {
        skip.applyStatusBarTopMargin()
        adSlotBottom.applyNavigationBarBottomPadding()
        next.applyNavigationBarBottomMargin()
        skip.visibleIf(AdsController.config().int("is_show_onboarding_skip_btn", 1) == 1)
        pages.adapter = OnboardingAdapter()
        // All three skies are ready before the first swipe.
        pages.offscreenPageLimit = OnboardingPage.entries.size - 1
        repeat(OnboardingPage.entries.size) { dots.addView(View(this@OnboardingActivity)) }
        showPage(0)
        pages.registerOnPageChangeCallback(onPage)
        skip.expandTouchTarget()
        skip.onClick {
            AdsController.launchInterstitial(
                this@OnboardingActivity,
                "is_show_admob_onboarding_skip_btn_inter",
                unitKey = GET_STARTED_UNIT,
            ) { leave() }
        }
        next.onClick(0) {
            if (pages.currentItem == OnboardingPage.entries.lastIndex) start() else pages.currentItem += 1
        }
        onBackPressedDispatcher.addCallback(this@OnboardingActivity) {
            if (pages.currentItem > 0) pages.currentItem -= 1 else moveTaskToBack(true)
        }
    }

    private fun showPage(position: Int) = with(binding) {
        // Page 2 to 3, once: the full-screen native, when the console has it on.
        if (shownPage == FULL_SCREEN_NATIVE_AFTER && position == FULL_SCREEN_NATIVE_AFTER + 1 && !isNativeShown) {
            isNativeShown = true
            AdsController.fullScreenNative(
                this@OnboardingActivity,
                "is_show_admob_onboarding_full_screen_native",
                unitKey = "admob_onboarding_full_screen_native_id",
            )
        }
        shownPage = position
        if (position == OnboardingPage.entries.lastIndex) {
            AdsController.preloadInterstitial(this@OnboardingActivity, GET_STARTED_FLAG, GET_STARTED_UNIT)
        }
        AdsController.slot(
            this@OnboardingActivity,
            adSlotBottom,
            "${slotKey(position)}_bottom",
            units = slotKey(position),
            isCurrent = { shownPage == position },
        )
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

    private fun slotKey(page: Int) = "onboarding_${page + 1}"

    private fun start() = AdsController.launchInterstitial(this, GET_STARTED_FLAG, unitKey = GET_STARTED_UNIT) { leave() }

    private fun leave() {
        if (isFinishing) return
        startActivity(Intent(this, SetupActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        binding.pages.unregisterOnPageChangeCallback(onPage)
        AdsController.forgetSlots(*Array(OnboardingPage.entries.size, ::slotKey))
        super.onDestroy()
    }

    private companion object {
        const val FULL_SCREEN_NATIVE_AFTER = 1
        const val GET_STARTED_FLAG = "is_show_admob_onboarding_get_started_inter"
        const val GET_STARTED_UNIT = "admob_onboarding_get_started_inter_id"
    }
}
