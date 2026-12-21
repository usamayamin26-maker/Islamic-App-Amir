package com.jhw.noorquran.presentation.onboarding

import android.app.Activity
import android.content.Intent
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.utils.SharedPref

/**
 * Splash, Language, Onboarding, (first run: Location and alerts), Home, as in the other JH apps:
 * `first_time_language_screen` / `first_time_onboarding_screen` (default 1) on the first run and
 * `second_time_*` (default 0) on every later one.
 */
object LaunchFlow {

    enum class Step { SPLASH, LANGUAGE, ONBOARDING }

    fun openNext(activity: Activity, sharedPref: SharedPref, from: Step) {
        val isFirst = !sharedPref.onboardingSeen
        val next = when {
            from < Step.LANGUAGE && isOn("language", isFirst) -> LanguageActivity::class.java
            from < Step.ONBOARDING && isOn("onboarding", isFirst) -> OnboardingActivity::class.java
            isFirst -> SetupActivity::class.java
            else -> MainActivity::class.java
        }
        activity.startActivity(Intent(activity, next))
        activity.finish()
    }

    private fun isOn(screen: String, isFirst: Boolean): Boolean {
        val time = if (isFirst) "first" else "second"
        return AdsController.config().int("${time}_time_${screen}_screen", if (isFirst) 1 else 0) == 1
    }
}
