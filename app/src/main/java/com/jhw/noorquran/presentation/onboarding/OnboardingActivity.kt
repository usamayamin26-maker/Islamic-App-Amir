package com.jhw.noorquran.presentation.onboarding

import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.viewpager2.widget.ViewPager2
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AnalyticsScreen
import com.jhw.noorquran.analytics.AppEvents
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.databinding.ActivityOnboardingBinding
import com.jhw.noorquran.presentation.adapters.OnboardingAdapter
import com.jhw.noorquran.presentation.adapters.OnboardingPage
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyNavigationBarBottomMargin
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.reportTap
import org.koin.android.ext.android.inject

/** Three pages, each under the sky of another prayer. */
class OnboardingActivity : BaseActivity<ActivityOnboardingBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityOnboardingBinding = ActivityOnboardingBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val sharedPref: SharedPref by inject()

    /** Each page is its own screen, as in the other JH apps: onboarding_1, onboarding_2, onboarding_3. */
    override val screenName: String get() = "${AnalyticsScreen.ONBOARDING.id}_${shownPage + 1}"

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
        next.applyNavigationBarBottomMargin()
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
        next.onClick(0, report = false) {
            val page = pages.currentItem
            it.reportTap(if (page == OnboardingPage.entries.lastIndex) "get_started" else "next")
            when {
                page == OnboardingPage.entries.lastIndex -> AdsController.launchInterstitial(
                    this@OnboardingActivity,
                    "is_show_admob_onboarding_get_started_inter",
                    unitKey = GET_STARTED_UNIT,
                ) { leave() }
                page == FULL_SCREEN_NATIVE_AFTER && !isNativeShown -> showFullScreenNative {
                    if (!isFinishing) pages.currentItem = page + 1
                }
                else -> pages.currentItem = page + 1
            }
        }
        // Back goes to the page before and does nothing on the first: it never closes the app.
        onBackPressedDispatcher.addCallback(this@OnboardingActivity) {
            if (pages.currentItem > 0) pages.currentItem -= 1
        }
    }

    /** Once, between page 2 and 3: Next shows it before the page turns, a swipe over page 3. */
    private fun showFullScreenNative(onDone: () -> Unit) {
        if (isNativeShown) return onDone()
        isNativeShown = true
        AdsController.fullScreenNative(
            this,
            "is_show_admob_onboarding_full_screen_native",
            unitKey = "admob_onboarding_full_screen_native_id",
            onDone = onDone,
        )
    }

    /** One top and one bottom slot, with keys and ad units of its own for each page. */
    private fun showSlots(position: Int) {
        val page = slotKey(position)
        val isCurrent = { shownPage == position }
        AdsController.slot(this, binding.adSlotTop, "${page}_top", units = page, isCurrent = isCurrent)
        AdsController.slot(this, binding.adSlotBottom, "${page}_bottom", units = page, isCurrent = isCurrent)
    }

    private fun showPage(position: Int) = with(binding) {
        val isSwipedToLast = shownPage == FULL_SCREEN_NATIVE_AFTER && position == FULL_SCREEN_NATIVE_AFTER + 1
        shownPage = position
        AppEvents.screen(screenName)
        if (isSwipedToLast) showFullScreenNative {}
        // Not on the last page: there Start does the same.
        val hasSkip = position != OnboardingPage.entries.lastIndex &&
            AdsController.config().int("is_show_onboarding_skip_btn", 1) == 1
        skip.visibility = if (hasSkip) View.VISIBLE else View.INVISIBLE
        showSlots(position)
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

    private fun slotKey(page: Int) = "${SCREEN_KEY}_${page + 1}"

    private fun leave() {
        if (isFinishing) return
        LaunchFlow.openNext(this, sharedPref, LaunchFlow.Step.ONBOARDING)
    }

    override fun onDestroy() {
        binding.pages.unregisterOnPageChangeCallback(onPage)
        AdsController.forgetSlots(*Array(OnboardingPage.entries.size, ::slotKey))
        super.onDestroy()
    }

    private companion object {
        const val SCREEN_KEY = "onboarding"
        const val FULL_SCREEN_NATIVE_AFTER = 1
        const val GET_STARTED_UNIT = "admob_onboarding_get_started_inter_id"
    }
}
