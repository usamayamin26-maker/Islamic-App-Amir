package com.jhw.noorquran.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback

/**
 * Full-screen ads on a user action: interstitial, rewarded and full-screen native. Reached through
 * [AdsController]; see there for what each placement means.
 *
 * One interstitial path serves every placement — a tab, a button that opens a screen, back, a launch
 * button — and they differ only in their arguments: the `is_show_*` flag, which `counter_*` it draws
 * on (none for the launch buttons, which fire at most once a session), which unit, and how long the
 * user may wait behind the loading dialog.
 *
 * `onDone` always runs exactly once — immediately when the flag is off, the counter says no, the unit
 * is blank or the bootstrap is not ready, otherwise once the ad is dismissed, fails or times out — on
 * every path but an activity that is gone. While one ad is in flight further taps are ignored, so a
 * double tap cannot stack two.
 */
internal object FullScreenAds {

    private var interstitialInProgress = false
    private var rewardedInProgress = false

    /**
     * Longest wait behind the loading dialog for a rewarded ad, as for an interstitial. An ad that
     * arrives later goes to [FullScreenAdCache] and the next download shows it without a wait.
     */
    private const val REWARDED_TIMEOUT_MS = 10_000L

    /** Whether [interstitial] would put an ad on screen right now, without starting one. */
    fun willShowInterstitial(flag: String, unitKey: String?): Boolean {
        if (interstitialInProgress) return false
        if (!AdsBootstrap.mayRequestNow()) return false
        val config = RemoteConfigManager.current()
        return config.isOn(flag) && AdUnitIds.interstitial(config.unit(unitKey, config.appInterId)).isNotBlank()
    }

    fun interstitial(
        activity: Activity,
        flag: String,
        counter: String?,
        unitKey: String?,
        timeoutMs: Long?,
        onDone: () -> Unit,
    ) {
        if (interstitialInProgress) return
        // Not [AdsBootstrap.whenReady]: this runs on a tap the user is waiting behind, so a bootstrap
        // that has not finished means no ad rather than a wait. It also keeps the click counter from
        // being spent on a tap that could never have shown one.
        if (!AdsBootstrap.mayRequestNow(activity)) {
            onDone()
            return
        }

        val config = RemoteConfigManager.current()
        val adUnitId = AdUnitIds.interstitial(config.unit(unitKey, config.appInterId))
        if (!config.isOn(flag) || adUnitId.isBlank()) {
            onDone()
            return
        }
        if (counter != null && !InterstitialClickGates.shouldShow(config, counter)) {
            // No ad on this click - but if the next one shows an ad, load it now so it is ready.
            preloadIfNextShows(activity, config, counter, adUnitId)
            onDone()
            return
        }

        interstitialInProgress = true

        // Preloaded, or a late one kept from an earlier placement: show it now, no loading dialog.
        val cached = FullScreenAdCache.takeInterstitial(adUnitId)
        if (cached != null) {
            AdLogger.cacheHit(AdLogger.INTERSTITIAL, activity.javaClass.simpleName)
            InterstitialAdManager.show(activity, cached) {
                interstitialInProgress = false
                if (counter != null) preloadIfNextShows(activity, config, counter, adUnitId)
                if (!activity.isFinishing && !activity.isDestroyed) onDone()
            }
            return
        }

        val dialog = AdLoadingDialog.show(activity)
        // A dialog belongs to its activity's window: if the activity goes while the ad loads, the
        // dialog goes with it and the next tap is not blocked by a flag nobody clears.
        val whileAlive = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                interstitialInProgress = false
                dialog.dismissSafely()
            }
        }
        val lifecycle = (activity as? LifecycleOwner)?.lifecycle
        lifecycle?.addObserver(whileAlive)

        val finish: (Boolean) -> Unit = {
            interstitialInProgress = false
            lifecycle?.removeObserver(whileAlive)
            dialog.dismissSafely()
            if (counter != null) preloadIfNextShows(activity, config, counter, adUnitId)
            if (!activity.isFinishing && !activity.isDestroyed) onDone()
        }
        if (timeoutMs != null) {
            InterstitialAdManager.loadAndShow(activity, adUnitId, isEnabled = true, timeoutMs = timeoutMs, onComplete = finish)
        } else {
            InterstitialAdManager.loadAndShow(activity, adUnitId, isEnabled = true, onComplete = finish)
        }
    }

    /**
     * Loads the interstitial for [flag] / [unitKey] ahead of a placement that is about to show one
     * (e.g. the onboarding Get Started page), so the tap shows it at once. Nothing when the flag is
     * off, the unit is blank, the bootstrap is not ready, or one is already cached or loading.
     */
    fun preloadInterstitial(activity: Activity, flag: String, unitKey: String?) {
        if (!AdsBootstrap.mayRequestNow()) return
        val config = RemoteConfigManager.current()
        if (!config.isOn(flag)) return
        val unitId = AdUnitIds.interstitial(config.unit(unitKey, config.appInterId))
        FullScreenAdCache.preloadInterstitial(activity, unitId, activity.javaClass.simpleName)
    }

    /** Same for a rewarded ad (e.g. a valid link in the download box). */
    fun preloadRewarded(activity: Activity, flag: String, unitKey: String?) {
        if (!AdsBootstrap.mayRequestNow()) return
        val config = RemoteConfigManager.current()
        if (!config.isOn(flag)) return
        val unitId = AdUnitIds.rewarded(config.unit(unitKey, config.appRewardedId))
        FullScreenAdCache.preloadRewarded(activity, unitId, activity.javaClass.simpleName)
    }

    /**
     * The counter says the next click on this group shows an ad: load it now. Only then, so an ad is
     * never loaded for a click that will not show it - which is what would lower the show rate.
     */
    private fun preloadIfNextShows(activity: Activity, config: AdsConfig, counter: String, unitId: String) {
        if (!AdsBootstrap.mayRequestNow()) return
        if (!InterstitialClickGates.nextShows(config, counter)) return
        FullScreenAdCache.preloadInterstitial(activity, unitId, activity.javaClass.simpleName)
    }

    /**
     * Rewarded ad, then [onDone] — watched, skipped, failed, timed out or switched off, the action
     * continues. The user waits behind the loading dialog for at most [REWARDED_TIMEOUT_MS] from the
     * tap (bootstrap + load); an ad that arrives after that is dropped, never shown.
     * Battery Emoji port: when the rewarded ad fails to load, a rewarded interstitial
     * (`admob_app_rewarded_inter_id`) is tried in its place, within the same wait.
     */
    fun rewarded(activity: Activity, flag: String, unitKey: String?, onDone: () -> Unit) {
        if (rewardedInProgress) return
        val config = RemoteConfigManager.current()
        val unitId = AdUnitIds.rewarded(config.unit(unitKey, config.appRewardedId))
        if (!config.isOn(flag) || unitId.isBlank()) {
            onDone()
            return
        }
        val placement = activity.javaClass.simpleName
        rewardedInProgress = true

        // Preloaded (a valid link was typed) or a late one kept from the last download: no wait.
        val cached = if (AdsBootstrap.mayRequestNow()) FullScreenAdCache.takeRewarded(unitId) else null
        if (cached != null) {
            AdLogger.cacheHit(AdLogger.REWARDED, placement)
            FullScreenAdState.begin(activity)
            var done = false
            fun finishCached() {
                if (done) return
                done = true
                rewardedInProgress = false
                FullScreenAdState.end()
                if (!activity.isFinishing && !activity.isDestroyed) onDone()
            }
            cached.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() = AdLogger.shown(AdLogger.REWARDED, placement)
                override fun onAdImpression() = AdLogger.impression(AdLogger.REWARDED, placement)
                override fun onAdDismissedFullScreenContent() = finishCached()
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    AdLogger.showFailed(AdLogger.REWARDED, placement, error)
                    finishCached()
                }
            }
            cached.show(activity) { /* reward earned — the action itself is the reward */ }
            return
        }

        val dialog = AdLoadingDialog.show(activity)
        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false
        // Same as the interstitial: if the activity goes while the ad loads, the dialog goes with it
        // and the next tap is not blocked by a flag nobody clears.
        val whileAlive = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                finished = true
                rewardedInProgress = false
                mainHandler.removeCallbacksAndMessages(null)
                dialog.dismissSafely()
                FullScreenAdState.end()
            }
        }
        val lifecycle = (activity as? LifecycleOwner)?.lifecycle
        lifecycle?.addObserver(whileAlive)

        fun finish() {
            if (finished) return
            finished = true
            rewardedInProgress = false
            mainHandler.removeCallbacksAndMessages(null)
            lifecycle?.removeObserver(whileAlive)
            dialog.dismissSafely()
            FullScreenAdState.end()
            if (!activity.isFinishing && !activity.isDestroyed) onDone()
        }
        mainHandler.postDelayed({
            if (!finished) AdLogger.timeout(AdLogger.REWARDED, placement, REWARDED_TIMEOUT_MS)
            finish()
        }, REWARDED_TIMEOUT_MS)

        AdsBootstrap.whenReady(activity) { canRequestAds ->
            if (finished) return@whenReady
            if (!canRequestAds || activity.isFinishing) {
                finish()
                return@whenReady
            }
            FullScreenAdState.begin(activity)
            AdLogger.request(AdLogger.REWARDED, placement, unitId)
            RewardedAd.load(activity.applicationContext, unitId, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    // Timed out (or the activity went) while it loaded: the user has moved on, so keep
                    // it for the next download instead of wasting it.
                    if (finished || activity.isFinishing || activity.isDestroyed) {
                        AdLogger.skipped(AdLogger.REWARDED, placement, "arrived after the timeout or the activity went")
                        FullScreenAdCache.putRewarded(unitId, ad)
                        finish()
                        return
                    }
                    AdLogger.loaded(AdLogger.REWARDED, placement)
                    mainHandler.removeCallbacksAndMessages(null)
                    dialog.dismissSafely()
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() = AdLogger.shown(AdLogger.REWARDED, placement)
                        override fun onAdDismissedFullScreenContent() = finish()
                        override fun onAdFailedToShowFullScreenContent(error: AdError) {
                            AdLogger.showFailed(AdLogger.REWARDED, placement, error)
                            finish()
                        }
                    }
                    ad.show(activity) { /* reward earned — the action itself is the reward */ }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    if (finished) return
                    AdLogger.failed(AdLogger.REWARDED, placement, error)
                    val fallbackId = AdUnitIds.rewardedInterstitial(config.appRewardedInterId)
                    if (fallbackId.isBlank() || activity.isFinishing || activity.isDestroyed) {
                        finish()
                        return
                    }
                    AdLogger.request(AdLogger.REWARDED_INTER, placement, fallbackId)
                    RewardedInterstitialAd.load(
                        activity.applicationContext, fallbackId, AdRequest.Builder().build(),
                        object : RewardedInterstitialAdLoadCallback() {
                            override fun onAdLoaded(ad: RewardedInterstitialAd) {
                                if (finished || activity.isFinishing || activity.isDestroyed) {
                                    AdLogger.skipped(AdLogger.REWARDED_INTER, placement, "arrived after the timeout or the activity went")
                                    finish()
                                    return
                                }
                                AdLogger.loaded(AdLogger.REWARDED_INTER, placement)
                                mainHandler.removeCallbacksAndMessages(null)
                                dialog.dismissSafely()
                                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                                    override fun onAdShowedFullScreenContent() = AdLogger.shown(AdLogger.REWARDED_INTER, placement)
                                    override fun onAdDismissedFullScreenContent() = finish()
                                    override fun onAdFailedToShowFullScreenContent(error: AdError) {
                                        AdLogger.showFailed(AdLogger.REWARDED_INTER, placement, error)
                                        finish()
                                    }
                                }
                                ad.show(activity) { /* reward earned — the action itself is the reward */ }
                            }

                            override fun onAdFailedToLoad(error: LoadAdError) {
                                if (!finished) AdLogger.failed(AdLogger.REWARDED_INTER, placement, error)
                                finish()
                            }
                        },
                    )
                }
            })
        }
    }

    /** Full-screen native (no click counter), then [onDone] — closed, failed, off or not ready. */
    fun fullScreenNative(activity: Activity, flag: String, unitKey: String?, onDone: () -> Unit) {
        if (!RemoteConfigManager.current().isOn(flag) || !AdsBootstrap.mayRequestNow(activity)) {
            onDone()
            return
        }
        val config = RemoteConfigManager.current()
        FullScreenNativeAdLoader.loadAndShow(
            activity = activity,
            adUnitId = AdUnitIds.native(config.unit(unitKey, config.appNativeId)),
            isEnabled = true,
        ) {
            if (!activity.isFinishing && !activity.isDestroyed) onDone()
        }
    }
}
