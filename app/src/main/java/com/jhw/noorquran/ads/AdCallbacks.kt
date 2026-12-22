package com.jhw.noorquran.ads

import android.os.Handler
import android.os.Looper
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback

private val mainHandler = Handler(Looper.getMainLooper())

/** The Next-Gen SDK calls back on its own threads; the ads package and its caches live on the main one. */
internal fun onMain(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) block() else mainHandler.post(block)
}

/** A load callback whose [onLoaded] and [onFailed] always run on the main thread. */
internal abstract class MainLoadCallback<T : Any> : AdLoadCallback<T> {
    final override fun onAdLoaded(ad: T) = onMain { onLoaded(ad) }
    final override fun onAdFailedToLoad(adError: LoadAdError) = onMain { onFailed(adError) }

    abstract fun onLoaded(ad: T)
    abstract fun onFailed(error: LoadAdError)
}

/** The events of every full-screen format, always on the main thread. */
internal abstract class FullScreenEvents :
    InterstitialAdEventCallback, AppOpenAdEventCallback, RewardedAdEventCallback, RewardedInterstitialAdEventCallback {

    final override fun onAdShowedFullScreenContent() = onMain { onShown() }
    final override fun onAdDismissedFullScreenContent() = onMain { onDismissed() }
    final override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
        onMain { onShowFailed(fullScreenContentError) }
    final override fun onAdImpression() = onMain { onImpression() }
    final override fun onAdClicked() = onMain { onClicked() }

    open fun onShown() = Unit
    open fun onDismissed() = Unit
    open fun onShowFailed(error: FullScreenContentError) = Unit
    open fun onImpression() = Unit
    open fun onClicked() = Unit
}
