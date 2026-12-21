package com.jhw.noorquran.ads

import android.content.Context

/**
 * Battery Emoji port: the first app open after install ("first session") versus every open after it
 * ("second session"), for the splash interstitial's unit (`admob_splash_second_time_inter_id`).
 *
 * [start] is called once per app open, from SplashActivity (not on a recreate): it reads and then
 * marks the saved flag. It is not tied to the process, which the overlay services keep alive across
 * many opens. Before the first [start] of a process, [isFirst] is false.
 */
object SplashSession {

    private const val PREFS = "ads_splash_session"
    private const val KEY_FIRST_OPEN_DONE = "first_open_done"

    @Volatile
    var isFirst: Boolean = false
        private set

    fun start(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        isFirst = !prefs.getBoolean(KEY_FIRST_OPEN_DONE, false)
        if (isFirst) prefs.edit().putBoolean(KEY_FIRST_OPEN_DONE, true).apply()
    }
}
