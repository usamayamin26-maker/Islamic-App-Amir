package com.jhw.noorquran.ads

import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Full-screen ads that were loaded but not shown yet, so they are shown later instead of wasted.
 * This is what keeps the show rate (impressions / matched requests) up: a matched ad that is thrown
 * away counts against it.
 *
 * An ad lands here in two ways:
 *  - **Late**: it arrived after its placement stopped waiting (the timeout), or after the screen
 *    that asked for it went. Before this cache it was dropped.
 *  - **Preloaded**: loaded just before a placement that is about to show one — the onboarding
 *    Get Started page, the click the counter will show an ad on, a valid link in the download box.
 *
 * At most one ad per unit id. Interstitials and rewarded ads are kept for [MAX_CACHED_AD_AGE_MS]
 * (one hour, Google's figure); app open ads for four hours, as Google states for that format.
 * Process-wide memory only: nothing survives the process.
 */
internal object FullScreenAdCache {

    private const val APP_OPEN_MAX_AGE_MS = 4 * 3600_000L

    private class Entry<T>(val ad: T, val loadedAt: Long = AdClock.now())

    private val interstitials = LinkedHashMap<String, Entry<InterstitialAd>>()
    private val rewardeds = LinkedHashMap<String, Entry<RewardedAd>>()
    private var appOpen: Entry<AppOpenAd>? = null

    private val loadingInterstitials = mutableSetOf<String>()
    private val loadingRewardeds = mutableSetOf<String>()

    // ------------------------------------------------------------------ interstitial

    fun putInterstitial(unitId: String, ad: InterstitialAd) {
        interstitials[unitId] = Entry(ad)
        AdLogger.skipped(AdLogger.INTERSTITIAL, "Cache", "kept for the next placement ($unitId)")
    }

    /**
     * The ad cached for [unitId], else any fresh cached interstitial (a late splash ad is still a good
     * ad for the next placement - it stays credited to its own unit). Removed from the cache.
     */
    fun takeInterstitial(unitId: String): InterstitialAd? {
        dropExpired(interstitials, MAX_CACHED_AD_AGE_MS)
        val key = if (interstitials.containsKey(unitId)) unitId else interstitials.keys.firstOrNull()
        return key?.let { interstitials.remove(it)?.ad }
    }

    fun hasInterstitial(unitId: String): Boolean {
        dropExpired(interstitials, MAX_CACHED_AD_AGE_MS)
        return interstitials.containsKey(unitId)
    }

    /** Loads one interstitial for [unitId] into the cache, unless one is already there or loading. */
    fun preloadInterstitial(context: Context, unitId: String, placement: String) {
        if (unitId.isBlank() || hasInterstitial(unitId) || unitId in loadingInterstitials) return
        loadingInterstitials += unitId
        AdLogger.request(AdLogger.INTERSTITIAL, "$placement(preload)", unitId)
        InterstitialAd.load(
            context.applicationContext,
            unitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    loadingInterstitials -= unitId
                    AdLogger.loaded(AdLogger.INTERSTITIAL, "$placement(preload)")
                    interstitials[unitId] = Entry(ad)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadingInterstitials -= unitId
                    AdLogger.failed(AdLogger.INTERSTITIAL, "$placement(preload)", error)
                }
            }
        )
    }

    // ------------------------------------------------------------------ rewarded

    fun putRewarded(unitId: String, ad: RewardedAd) {
        rewardeds[unitId] = Entry(ad)
        AdLogger.skipped(AdLogger.REWARDED, "Cache", "kept for the next placement ($unitId)")
    }

    fun takeRewarded(unitId: String): RewardedAd? {
        dropExpired(rewardeds, MAX_CACHED_AD_AGE_MS)
        return rewardeds.remove(unitId)?.ad
    }

    fun preloadRewarded(context: Context, unitId: String, placement: String) {
        dropExpired(rewardeds, MAX_CACHED_AD_AGE_MS)
        if (unitId.isBlank() || rewardeds.containsKey(unitId) || unitId in loadingRewardeds) return
        loadingRewardeds += unitId
        AdLogger.request(AdLogger.REWARDED, "$placement(preload)", unitId)
        RewardedAd.load(
            context.applicationContext,
            unitId,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    loadingRewardeds -= unitId
                    AdLogger.loaded(AdLogger.REWARDED, "$placement(preload)")
                    rewardeds[unitId] = Entry(ad)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    loadingRewardeds -= unitId
                    AdLogger.failed(AdLogger.REWARDED, "$placement(preload)", error)
                }
            }
        )
    }

    // ------------------------------------------------------------------ app open

    /** A late or unused app open ad (e.g. the splash one): the next return from background shows it. */
    fun putAppOpen(ad: AppOpenAd) {
        appOpen = Entry(ad)
        AdLogger.skipped(AdLogger.APP_OPEN, "Cache", "kept for the next resume")
    }

    fun takeAppOpen(): AppOpenAd? {
        val entry = appOpen ?: return null
        appOpen = null
        return entry.ad.takeIf { AdClock.now() - entry.loadedAt <= APP_OPEN_MAX_AGE_MS }
    }

    private fun <T> dropExpired(map: MutableMap<String, Entry<T>>, maxAgeMs: Long) {
        val now = AdClock.now()
        map.entries.removeAll { now - it.value.loadedAt > maxAgeMs }
    }
}
