package com.jhw.noorquran.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAd
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdOptions
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPosition
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPresentationScope
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdRequest

/**
 * Google's picture-in-picture ad (beta): a small card the SDK floats in a corner, which the user can drag and close.
 * A card of our own over the content is against the AdMob policies, so nothing here draws one.
 *
 * One ad for the whole app: a screen shows it while it is in front and hides it when it leaves; the next one goes on
 * with the same ad. Closed by the user, no card comes on any screen for [QUIET_AFTER_CLOSE_MS].
 */
object PipAds {

    /** AdMob asks for 5 seconds; a card that was closed on purpose stays away longer. */
    private const val QUIET_AFTER_CLOSE_MS = 60_000L

    private const val HIDE_TIMEOUT_MS = 1_000L

    private class Target(val activity: Activity, val screenKey: String, val corner: Int)

    private var ad: PictureInPictureAd? = null
    private var loadedAt = 0L

    /** Where [ad] was first shown. The SDK keeps an ad where it was, so another corner needs another ad. */
    private var adCorner = OFF
    private var isLoading = false

    /** The screen that wants the card now; null when none does. */
    private var target: Target? = null
    private var isUp = false

    /** Our own hide is not finished: the SDK reports it later, and until then it must not pass for the user's close. */
    private var isHiding = false
    private val handler = Handler(Looper.getMainLooper())
    private val onHideDone = Runnable {
        isHiding = false
        present()
    }

    private var closedAt = 0L

    /** `<screen>_pip`: 0 off, else the corner. Google lets an app choose only the corner. */
    const val OFF = 0
    const val TOP_RIGHT = 1
    const val TOP_LEFT = 2
    const val BOTTOM_RIGHT = 3
    const val BOTTOM_LEFT = 4

    fun isTop(corner: Int) = corner == TOP_RIGHT || corner == TOP_LEFT

    fun show(activity: Activity, screenKey: String, corner: Int) {
        if (corner == OFF) return AdLogger.disabled(AdLogger.PIP, screenKey)
        val unitId = AdUnitIds.pip(RemoteConfigManager.current().appPipId)
        val mine = Target(activity, screenKey, corner)
        target = mine
        AdsBootstrap.whenReady(activity) { canRequestAds ->
            if (!canRequestAds || target !== mine) return@whenReady
            if (closedAt > 0 && AdClock.now() - closedAt < QUIET_AFTER_CLOSE_MS) {
                return@whenReady AdLogger.skipped(AdLogger.PIP, screenKey, "closed by the user a moment ago")
            }
            if (ad != null && AdClock.now() - loadedAt >= MAX_CACHED_AD_AGE_MS) drop()
            if (ad != null && adCorner != OFF && adCorner != corner) drop()
            if (ad != null) present() else load(unitId, screenKey)
        }
    }

    /** The screen is no longer in front, or something is over it. The ad is kept for the next screen. */
    fun hide(screenKey: String) {
        if (target?.screenKey != screenKey) return
        target = null
        if (!isUp) return
        isUp = false
        isHiding = true
        // In case the SDK never reports it.
        handler.postDelayed(onHideDone, HIDE_TIMEOUT_MS)
        ad?.hide()
    }

    private fun load(unitId: String, screenKey: String) {
        if (isLoading) return
        isLoading = true
        AdLogger.request(AdLogger.PIP, screenKey, unitId)
        PictureInPictureAd.load(
            PictureInPictureAdRequest.Builder(unitId).build(),
            object : MainLoadCallback<PictureInPictureAd>() {
                override fun onLoaded(ad: PictureInPictureAd) {
                    isLoading = false
                    AdLogger.loaded(AdLogger.PIP, screenKey)
                    ad.adEventCallback = events(ad)
                    this@PipAds.ad = ad
                    loadedAt = AdClock.now()
                    present()
                }

                override fun onFailed(error: LoadAdError) {
                    isLoading = false
                    AdLogger.failed(AdLogger.PIP, screenKey, error)
                }
            },
        )
    }

    private fun present() {
        val screen = target ?: return
        val ready = ad ?: return
        if (isUp || isHiding || FullScreenAdState.isShowing) return
        if (screen.activity.isFinishing || screen.activity.isDestroyed) return
        isUp = true
        adCorner = screen.corner
        ready.show(
            screen.activity,
            PictureInPictureAdOptions.Builder()
                .setPresentationScope(PictureInPictureAdPresentationScope.SCREEN)
                .setPosition(position(screen.corner))
                .build(),
        )
    }

    // Physical corners: the same in Urdu and Arabic.
    private fun position(corner: Int) = when (corner) {
        TOP_RIGHT -> PictureInPictureAdPosition.TOP_RIGHT
        TOP_LEFT -> PictureInPictureAdPosition.TOP_LEFT
        BOTTOM_LEFT -> PictureInPictureAdPosition.BOTTOM_LEFT
        else -> PictureInPictureAdPosition.BOTTOM_RIGHT
    }

    private fun drop() {
        isUp = false
        adCorner = OFF
        // A destroyed ad reports no hide.
        handler.removeCallbacks(onHideDone)
        isHiding = false
        ad?.destroy()
        ad = null
    }

    private fun events(owner: PictureInPictureAd) = object : PictureInPictureAdEventCallback {
        private val placement get() = target?.screenKey ?: "-"

        override fun onAdShown() = onMain { AdLogger.shown(AdLogger.PIP, placement) }

        override fun onAdImpression() = onMain { AdLogger.impression(AdLogger.PIP, placement) }

        override fun onAdClicked() = onMain {
            AdLogger.clicked(AdLogger.PIP, placement)
            ResumeAppOpenManager.skipNextResume()
        }

        override fun onAdHidden() = onMain {
            if (ad !== owner) return@onMain
            if (isHiding) {
                handler.removeCallbacks(onHideDone)
                onHideDone.run()
                return@onMain
            }
            if (!isUp) return@onMain
            AdLogger.dismissed(AdLogger.PIP, placement)
            closedAt = AdClock.now()
            drop()
        }
    }
}
