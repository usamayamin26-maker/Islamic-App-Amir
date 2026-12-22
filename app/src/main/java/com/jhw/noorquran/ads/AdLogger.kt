package com.jhw.noorquran.ads

import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

/**
 * Logs every ad format's lifecycle under one "AdmobAd" tag, so QA can follow request / load /
 * show / fail (including no-fill) with `adb logcat -s AdmobAd`. Kept in release builds on purpose.
 *
 * [placement] is the banner/native screen key, or the hosting activity's class name for
 * full-screen formats.
 */
object AdLogger {

    private const val TAG = "AdmobAd"

    const val BANNER = "BANNER"
    const val NATIVE = "NATIVE"
    const val FULL_SCREEN_NATIVE = "FULL_SCREEN_NATIVE"
    const val INTERSTITIAL = "INTERSTITIAL"
    const val REWARDED = "REWARDED"
    const val REWARDED_INTER = "REWARDED_INTER"
    const val APP_OPEN = "APP_OPEN"
    const val PIP = "PIP"

    /** Placement for the app open ad shown on return from background (see ResumeAppOpenManager). */
    const val RESUME_APP_OPEN_PLACEMENT = "ResumeAppOpen"

    fun disabled(format: String, placement: String) =
        info(format, placement, "DISABLED", "(flag off or unit id blank)")

    fun cacheHit(format: String, placement: String) = info(format, placement, "CACHE_HIT")

    fun skipped(format: String, placement: String, reason: String) =
        info(format, placement, "SKIPPED", "($reason)")

    fun request(
        format: String,
        placement: String,
        adUnitId: String,
        layoutType: Int? = null,
        adSize: String? = null
    ) = info(
        format, placement, "REQUEST",
        "unit=$adUnitId" + (layoutType?.let { " layout=$it" } ?: "") + (adSize?.let { " size=$it" } ?: "")
    )

    fun loaded(format: String, placement: String, adSize: String? = null) =
        info(format, placement, "LOADED", adSize?.let { "size=$it" } ?: "")

    fun impression(format: String, placement: String) = info(format, placement, "IMPRESSION")

    fun clicked(format: String, placement: String) = info(format, placement, "CLICKED")

    fun shown(format: String, placement: String) = info(format, placement, "SHOWN")

    fun dismissed(format: String, placement: String) = info(format, placement, "DISMISSED")

    fun timeout(format: String, placement: String, timeoutMs: Long) =
        warn(format, placement, "TIMEOUT", "after ${timeoutMs}ms")

    fun failed(format: String, placement: String, error: LoadAdError) =
        warn(format, placement, "FAILED", describe(error.code.value, error.code.name, error.message))

    fun showFailed(format: String, placement: String, error: FullScreenContentError) =
        warn(format, placement, "SHOW_FAILED", describe(error.code.value, error.code.name, error.message))

    private fun info(format: String, placement: String, status: String, details: String = "") {
        Log.i(TAG, line(format, placement, status, details))
    }

    private fun warn(format: String, placement: String, status: String, details: String) {
        Log.w(TAG, line(format, placement, status, details))
    }

    private fun line(format: String, placement: String, status: String, details: String): String =
        "[$format] $placement $status $details".trimEnd()

    private fun describe(code: Int, codeName: String, message: String): String =
        "code=$code $codeName msg=\"$message\""
}
