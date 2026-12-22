package com.jhw.noorquran.analytics

import android.content.Context
import android.util.Log
import androidx.core.os.bundleOf
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind

/**
 * The one door to Firebase Analytics and Crashlytics (as in the other JH apps), which never throws. Only the
 * fixed names of [AppEvents], [AnalyticsEvent], [AnalyticsScreen] and [AnalyticsProblem] go through it, and parameter values
 * that are numbers or come from enums: no free text, no user id, no user property, no location, no search, no
 * zakat figure, no own dhikr, nothing about what is saved. Debug builds send nothing (the manifest switches
 * collection off too) and write to Logcat instead.
 */
object AppAnalytics {

    /** Where events go; the tests put their own here. Parameter values are String, Long or Double. */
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
    private const val APP_VERSION = "app_version"
    private const val MAX_NAME_LENGTH = 40
    private const val MAX_STRING_VALUE_LENGTH = 100
    private const val MAX_PARAMS = 25

    @Volatile
    internal var sink: Sink? = null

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

    fun surahOpened(number: Int) {
        if (number in 1..SURAHS) send(AnalyticsEvent.SURAH_OPENED, AnalyticsParam.SURAH to number.toLong())
    }

    fun audioStarted(reciterId: Int) {
        if (reciterId > 0) send(AnalyticsEvent.AUDIO_STARTED, AnalyticsParam.RECITER to reciterId.toLong())
    }

    fun downloadDone() = send(AnalyticsEvent.DOWNLOAD_DONE)

    fun sharePicture(kind: ShareKind, format: ShareFormat) = send(
        AnalyticsEvent.SHARE_PICTURE,
        AnalyticsParam.KIND to kind.name.lowercase(),
        AnalyticsParam.FORMAT to format.name.lowercase(),
    )

    /** A handled error that matters ([AnalyticsProblem]); only its types and stack traces are sent. */
    fun handledError(problem: AnalyticsProblem, error: Throwable) = safely {
        sink?.nonFatal(HandledError(problem.id, withoutMessages(error)))
    }

    private fun send(event: AnalyticsEvent, vararg params: Pair<AnalyticsParam, Any>) =
        log(event.id, mapOf(APP_VERSION to BuildConfig.VERSION_NAME) + params.associate { (param, value) -> param.id to value })

    /**
     * Logs [event] with [params], as in the other JH apps. Firebase's limits are applied here: names cut to
     * [MAX_NAME_LENGTH], strings to [MAX_STRING_VALUE_LENGTH], at most [MAX_PARAMS], nulls left out. Whole numbers go as
     * Long, decimals as Double, Boolean as 1/0, anything else as its string. A `screen_view` also names the screen for
     * a crash report.
     */
    fun log(event: String, params: Map<String, Any?> = emptyMap()) = safely {
        val name = event.take(MAX_NAME_LENGTH)
        val values = params.entries.filter { it.value != null }.take(MAX_PARAMS).associate { (rawKey, value) ->
            rawKey.take(MAX_NAME_LENGTH) to when (value) {
                is Int, is Long, is Short, is Byte -> (value as Number).toLong()
                is Number -> value.toDouble()
                is Boolean -> if (value) 1L else 0L
                else -> value.toString().take(MAX_STRING_VALUE_LENGTH)
            }
        }
        if (name == FirebaseAnalytics.Event.SCREEN_VIEW) (values[PARAM_SCREEN_NAME] as? String)?.let { sink?.crashScreen(it) }
        sink?.event(name, values)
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
