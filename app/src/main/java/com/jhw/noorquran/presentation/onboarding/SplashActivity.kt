package com.jhw.noorquran.presentation.onboarding

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.animation.DecelerateInterpolator
import androidx.activity.addCallback
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.ads.SplashAds
import com.jhw.noorquran.ads.SplashSession
import com.jhw.noorquran.databinding.ActivitySplashBinding
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.utils.RateUs
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visible
import com.jhw.noorquran.utils.visibleIf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * The brand, and behind it the start of the ads (consent, SDK, Remote Config, then the splash's own ad:
 * `splash_ad_preference`), with the times of the other JH apps. Then the first run or Home, or first a Start
 * button (`is_show_splash_continue_btn`). With `all_ads_on` = 0 or no internet it goes on by itself.
 */
@SuppressLint("CustomSplashScreen")
class SplashActivity : BaseActivity<ActivitySplashBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySplashBinding = ActivitySplashBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val sharedPref: SharedPref by inject()
    private val rateUs: RateUs by inject()

    private var progress: ObjectAnimator? = null
    private var isConsentSettled = false
    private var isAdPhaseDone = false
    private var isMinTimeOver = false
    private var isReady = false
    private var isLeaving = false
    private var mayGoOnAlone = true
    private var loadedAd: SplashAds.Loaded? = null
    private var cancelLoad: (() -> Unit)? = null

    override fun setupViews() = with(binding) {
        sky.keepClearOf(splashBrand)
        splashBrand.applyStatusBarTopMargin()
        splashBottom.applyNavigationBarBottomPadding()
        splashStart.onClick { proceed() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened again over a running app, as Play Store's "Open" does: the screen below stays.
        if (!isTaskRoot) {
            finish()
            return
        }
        if (savedInstanceState == null) {
            SplashSession.start(this)
            rateUs.prompt.startSession()
        }
        onBackPressedDispatcher.addCallback(this) { }
        progress = ObjectAnimator.ofInt(binding.splashProgress, "progress", 0, PROGRESS_WHILE_LOADING).apply {
            duration = MAX_AD_WAIT_MS
            interpolator = DecelerateInterpolator()
            start()
        }
        // The consent form needs this activity: it does not finish before the answer.
        AdsController.start(this) { onConsentSettled() }
        lifecycleScope.launch {
            delay(MIN_SPLASH_MS)
            isMinTimeOver = true
            showReady()
        }
        // If the ads never answer: the button, never on by itself (a consent form could still be up).
        lifecycleScope.launch {
            delay(SAFETY_TIMEOUT_MS)
            if (!isAdPhaseDone) {
                isConsentSettled = true
                mayGoOnAlone = false
                endAdPhase(null)
            }
        }
    }

    private fun onConsentSettled() {
        if (isConsentSettled) return
        isConsentSettled = true
        lifecycleScope.launch {
            delay(MAX_AD_WAIT_MS)
            if (!isAdPhaseDone) {
                cancelLoad?.invoke()
                endAdPhase(null)
            }
        }
        // A process that outlived the last session already has its ads running: only the config is fetched again.
        if (AdsController.isReady) AdsController.refreshConfig { startAdPhase() } else startAdPhase()
    }

    private fun startAdPhase() {
        if (isFinishing || isDestroyed) return
        AdsController.slot(this, binding.adSlotTop, "${SCREEN_KEY}_top", units = SCREEN_KEY)
        AdsController.slot(this, binding.adSlotBottom, "${SCREEN_KEY}_bottom", units = SCREEN_KEY)
        AdsController.whenReady(this) { canRequestAds ->
            if (isFinishing || isAdPhaseDone) return@whenReady
            if (canRequestAds && SplashAds.isWorthWaitingFor()) {
                cancelLoad = SplashAds.load(this) { endAdPhase(it) }
            } else {
                endAdPhase(null)
            }
        }
    }

    private fun endAdPhase(loaded: SplashAds.Loaded?) {
        if (isAdPhaseDone) return
        isAdPhaseDone = true
        cancelLoad = null
        loadedAd = loaded
        showReady()
    }

    private fun showReady() {
        if (!isAdPhaseDone || !isMinTimeOver || isReady || isFinishing) return
        isReady = true
        progress?.cancel()
        binding.splashProgress.progress = binding.splashProgress.max
        // Gone to another app meanwhile: it goes on once the person is back.
        lifecycleScope.launch {
            withStarted {
                if (mayGoOnAlone && !AdsController.config().isOn("is_show_splash_continue_btn")) proceed() else showButton()
            }
        }
    }

    private fun showButton() = with(binding) {
        splashProgress.gone()
        splashStart.visible()
        splashAdsNotice.visibleIf(!AdsController.adsDisabled && SplashAds.isWorthWaitingFor())
    }

    private fun proceed() {
        if (isLeaving || isFinishing) return
        isLeaving = true
        val ad = loadedAd
        loadedAd = null
        if (ad != null) SplashAds.show(this, ad) { openNext() } else openNext()
    }

    private fun openNext() {
        if (isFinishing) return
        LaunchFlow.openNext(this, sharedPref, LaunchFlow.Step.SPLASH)
    }

    override fun onDestroy() {
        progress?.cancel()
        cancelLoad?.invoke()
        // Loaded but never shown: kept for the next place.
        SplashAds.keepUnused(loadedAd)
        loadedAd = null
        AdsController.forgetSlots(SCREEN_KEY)
        super.onDestroy()
    }

    private companion object {
        const val SCREEN_KEY = "splash"
        const val PROGRESS_WHILE_LOADING = 900

        /** Never shorter than this, also with every ad off. */
        const val MIN_SPLASH_MS = 1_800L

        /** The longest wait for the splash's ad once consent is settled. */
        const val MAX_AD_WAIT_MS = 14_000L
        const val SAFETY_TIMEOUT_MS = 30_000L
    }
}
