package com.jhw.noorquran.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.common.AdActivity

/**
 * App open ad shown when the app comes back from background, gated by
 * `is_show_admob_resume_app_open`.
 *
 * **Loaded on return, not preloaded.** A preloaded ad was only shown if the user left and came back
 * before it expired, so most of them were matched and never shown - the resume unit's show rate was
 * the lowest in the app. Now the request goes out the moment the user returns, behind the "Ad
 * Loading.." dialog, and the ad shows as soon as it arrives - or the dialog goes after
 * [LOAD_TIMEOUT_MS]. An ad that arrives after that is kept in [FullScreenAdCache] and shown,
 * without any wait, on the next return. A late splash app open ad is used the same way.
 *
 * Driven by the application class's activity callbacks. Skipped on cold start, over the screens in
 * `noResumeAdOver` or AdMob's own activity, while another full-screen ad is up ([FullScreenAdState]),
 * and once after [skipNextResume] (ad click, share, rate, external link).
 */
object ResumeAppOpenManager {

    /** How long the user waits behind the loading dialog on return. */
    private const val LOAD_TIMEOUT_MS = 5_000L

    private val mainHandler = Handler(Looper.getMainLooper())

    private var isShowing = false
    private var skipNext = false
    private var firstForegroundSeen = false

    /** The next return from background shows no ad — call right before leaving the app on purpose. */
    fun skipNextResume() {
        skipNext = true
    }

    /** Battery Emoji port: whether [skipNextResume] is still pending (the next return shows no ad). */
    val isSkipNextPending: Boolean get() = skipNext

    fun onAppForeground(activity: Activity) {
        val placement = AdLogger.RESUME_APP_OPEN_PLACEMENT
        if (!firstForegroundSeen) {
            firstForegroundSeen = true
            return
        }
        if (isSkipped(activity)) return
        // The app's own veto (AdsSetup.allowResumeAd), e.g. a return from a permission screen.
        if (!AdsController.setup.allowResumeAd()) return
        if (FullScreenAdState.isShowing || isShowing) {
            AdLogger.skipped(AdLogger.APP_OPEN, placement, "full-screen ad showing")
            return
        }
        if (skipNext) {
            skipNext = false
            AdLogger.skipped(AdLogger.APP_OPEN, placement, "returned from ad click / external app")
            return
        }
        if (!isEnabled()) return

        isShowing = true
        // Called from onActivityStarted, before the SDK's own callbacks see the app as foreground —
        // showing right here fails with APP_NOT_FOREGROUND, so wait until start/resume finished.
        mainHandler.post {
            if (activity.isFinishing || activity.isDestroyed) {
                isShowing = false
                return@post
            }
            val cached = FullScreenAdCache.takeAppOpen()
            if (cached != null) {
                AdLogger.cacheHit(AdLogger.APP_OPEN, placement)
                show(activity, cached)
            } else {
                loadAndShow(activity)
            }
        }
    }

    private fun loadAndShow(activity: Activity) {
        val placement = AdLogger.RESUME_APP_OPEN_PLACEMENT
        val dialog = AdLoadingDialog.show(activity)
        // "A full-screen ad is up" while it loads too, so nothing else stacks on the dialog.
        FullScreenAdState.begin(activity)
        AppOpenAdManager.load(
            activity = activity,
            adUnitId = AdUnitIds.appOpen(RemoteConfigManager.current().resumeAppOpenId),
            isEnabled = true,
            timeoutMs = LOAD_TIMEOUT_MS,
            placement = placement
        ) { loaded ->
            FullScreenAdState.end()
            if (loaded == null) {
                dialog.dismissSafely()
                isShowing = false
                return@load
            }
            if (activity.isFinishing || activity.isDestroyed) {
                dialog.dismissSafely()
                isShowing = false
                FullScreenAdCache.putAppOpen(loaded)
                return@load
            }
            // The dialog stays up until the ad is actually on screen (or failed to show): dismissed
            // before show(), the screen sat bare - or black, under the backdrop - until AdActivity came.
            show(activity, loaded, onShown = { dialog.dismissSafely() }, onFailed = { dialog.dismissSafely() })
        }
    }

    private fun show(
        activity: Activity,
        ad: AppOpenAd,
        onShown: () -> Unit = {},
        onFailed: () -> Unit = {}
    ) {
        AppOpenAdManager.show(
            activity,
            ad,
            onComplete = { shown ->
                if (!shown) onFailed()
                isShowing = false
            },
            placement = AdLogger.RESUME_APP_OPEN_PLACEMENT,
            onShown = onShown
        )
    }

    fun onActivityResumed(activity: Activity) {
        // A real return runs onAppForeground (onStart) first and consumes the skip there. A resume
        // without going to background means the user never left (e.g. share chooser cancelled).
        // AdActivity is skipped: the SDK opens it as a trampoline on every ad click, before the browser.
        if (isSkipped(activity)) return
        skipNext = false
    }

    private fun isSkipped(activity: Activity): Boolean =
        activity is AdActivity || activity.javaClass.simpleName in AdsController.setup.noResumeAdOver

    private fun isEnabled(): Boolean {
        val config = RemoteConfigManager.current()
        return AdsBootstrap.isReady && AdsBootstrap.canRequestAds &&
            config.isShowResumeAppOpen == 1 &&
            AdUnitIds.appOpen(config.resumeAppOpenId).isNotBlank() &&
            AdsInitializer.isInitialized
    }
}
