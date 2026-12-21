package com.jhw.noorquran.utils

import android.os.Handler
import android.os.Looper
import com.jhw.noorquran.ads.AdsController

/**
 * The app's one [RateUsPrompt], with its saved values and Remote Config keys; `RateUsHost` shows the sheet.
 * A success is a daily goal reached, a download done or a picture shared or saved. The keys sit in the ads JSON,
 * but this is no ad: `all_ads_on` does not touch them.
 */
class RateUs(sharedPref: SharedPref) {

    private val main = Handler(Looper.getMainLooper())

    /** Main thread only. */
    val prompt = RateUsPrompt(PrefStore(sharedPref), ::remoteConfig)

    /** Set by the resumed `RateUsHost`: the sheet may have just become due. */
    var onDue: (() -> Unit)? = null

    /** Any thread. */
    fun onSuccess() {
        main.post {
            prompt.onSuccess()
            if (prompt.isAutoDue()) onDue?.invoke()
        }
    }

    private fun remoteConfig(): RateUsPrompt.Config {
        val config = AdsController.config()
        return RateUsPrompt.Config(
            autoOn = config.int("is_show_rate_us_auto", 1) == 1,
            afterCount = config.int("rate_us_after_count", RateUsPrompt.DEFAULT_COUNT),
            exitOn = config.int("is_show_rate_us_on_exit", 1) == 1,
        )
    }

    private class PrefStore(private val sharedPref: SharedPref) : RateUsPrompt.Store {
        override var count by sharedPref::rateUsCount
        override var rated by sharedPref::isAppRated
    }
}
