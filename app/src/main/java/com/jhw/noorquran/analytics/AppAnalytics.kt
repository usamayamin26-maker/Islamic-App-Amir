package com.jhw.noorquran.analytics

import android.content.Context
import android.util.Log
import androidx.core.os.bundleOf
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind
import com.jhw.noorquran.utils.RateUsPrompt

/**
 * The one door to Firebase Analytics and Crashlytics (as in the other JH apps), which never throws. Only the
 * fixed names of [AnalyticsEvent], [AnalyticsScreen] and [AnalyticsProblem] go through it, and parameter values
 * that are numbers or come from enums: no free text, no user id, no user property, no location, no search, no
 * zakat figure, no own dhikr, nothing about what is saved. Debug builds send nothing (the manifest switches
 * collection off too) and write to Logcat instead.
 */
object AppAnalytics {

    /** Where events go; the tests put their own here. Parameter values are String or Long. */
    internal interface Sink {
        fun event(name: String, params: Map<String, Any>)
        fun crashScreen(name: String)
        fun nonFatal(error: Throwable)
    }

    const val PARAM_SCREEN_NAME = FirebaseAnalytics.Param.SCREEN_NAME
    const val KEY_SCREEN = "screen"
    const val ON = "on"
    const val OFF = "off"
    private const val TAG = "AppAnalytics"

    @Volatile
    internal var sink: Sink? = null

    private var lastScreen: AnalyticsScreen? = null

    /** Once, from `Application.onCreate`. */
    fun init(context: Context) {
        if (BuildConfig.DEBUG) {
            sink = LogSink
            return
        }
        safely {
            sink = FirebaseSink(FirebaseAnalytics.getInstance(context), FirebaseCrashlytics.getInstance())
            // After Crashlytics put its own handler in place: it then only sees the cleaned crash.
            val crashlytics = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                crashlytics?.uncaughtException(thread, withoutMessages(error))
            }
        }
    }

    fun onboardingDone() = send(AnalyticsEvent.ONBOARDING_DONE)

    fun languageChanged(language: AppLanguage) = send(AnalyticsEvent.LANGUAGE_CHANGED, AnalyticsParam.LANGUAGE to language.tag)

    fun surahOpened(number: Int) {
        if (number in 1..SURAHS) send(AnalyticsEvent.SURAH_OPENED, AnalyticsParam.SURAH to number.toLong())
    }

    fun audioStarted(reciterId: Int) {
        if (reciterId > 0) send(AnalyticsEvent.AUDIO_STARTED, AnalyticsParam.RECITER to reciterId.toLong())
    }

    fun downloadDone() = send(AnalyticsEvent.DOWNLOAD_DONE)

    fun prayerAlertsChanged(isOn: Boolean) = send(AnalyticsEvent.PRAYER_ALERTS_CHANGED, AnalyticsParam.STATE to if (isOn) ON else OFF)

    fun sharePicture(kind: ShareKind, format: ShareFormat) = send(
        AnalyticsEvent.SHARE_PICTURE,
        AnalyticsParam.KIND to kind.name.lowercase(),
        AnalyticsParam.FORMAT to format.name.lowercase(),
    )

    fun toolOpened(tool: AnalyticsTool) = send(AnalyticsEvent.TOOL_OPENED, AnalyticsParam.TOOL to tool.id)

    fun rateUsShown(trigger: RateUsPrompt.Trigger) =
        send(AnalyticsEvent.RATE_US_SHOWN, AnalyticsParam.TRIGGER to trigger.name.lowercase())

    fun rateUsSubmitted(stars: Int) = send(AnalyticsEvent.RATE_US_SUBMIT, AnalyticsParam.STARS to stars.toLong())

    /** The screen in front; the same one again (back from the recents list) counts once. */
    fun screen(screen: AnalyticsScreen) = safely {
        if (screen == lastScreen) return@safely
        lastScreen = screen
        sink?.crashScreen(screen.id)
        sink?.event(FirebaseAnalytics.Event.SCREEN_VIEW, mapOf(PARAM_SCREEN_NAME to screen.id))
    }

    /** A handled error that matters ([AnalyticsProblem]); only its types and stack traces are sent. */
    fun handledError(problem: AnalyticsProblem, error: Throwable) = safely {
        sink?.nonFatal(HandledError(problem.id, withoutMessages(error)))
    }

    private fun send(event: AnalyticsEvent, vararg params: Pair<AnalyticsParam, Any>) = safely {
        sink?.event(event.id, params.associate { (param, value) -> param.id to value })
    }

    private inline fun safely(block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            if (BuildConfig.DEBUG) Log.w(TAG, "failed", e)
        }
    }

    private const val SURAHS = 114

    /** Its message is the problem's fixed name; the real error is its cause, without messages. */
    class HandledError(problem: String, cause: Throwable) : Exception(problem, cause) {
        init {
            stackTrace = cause.stackTrace
        }
    }

    private object LogSink : Sink {
        override fun event(name: String, params: Map<String, Any>) { Log.d(TAG, "$name $params") }
        override fun crashScreen(name: String) = Unit
        override fun nonFatal(error: Throwable) { Log.w(TAG, error) }
    }

    private class FirebaseSink(
        private val analytics: FirebaseAnalytics,
        private val crashlytics: FirebaseCrashlytics,
    ) : Sink {
        override fun event(name: String, params: Map<String, Any>) =
            analytics.logEvent(name, bundleOf(*params.toList().toTypedArray()))
        override fun crashScreen(name: String) = crashlytics.setCustomKey(KEY_SCREEN, name)
        override fun nonFatal(error: Throwable) = crashlytics.recordException(error)
    }
}
