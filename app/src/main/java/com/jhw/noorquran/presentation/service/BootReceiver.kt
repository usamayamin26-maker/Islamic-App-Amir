package com.jhw.noorquran.presentation.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.analytics.AnalyticsProblem
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.worker.PrayerRefreshWorker
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Plans the alerts again after everything that makes Android forget them or moves the clock: a restart, an
 * update of the app, a new time or time zone, and exact alarms being allowed.
 */
class BootReceiver : BroadcastReceiver(), KoinComponent {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        if (BuildConfig.DEBUG) Log.i(TAG, "${intent.action}")
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(TIME_LIMIT) {
                    get<PrayerAlarmScheduler>().planSaved()
                    // Loads what is missing, if anything is, outside the receiver's few seconds.
                    PrayerRefreshWorker.runWhenOnline(context)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Planning failed", e)
                AppAnalytics.handledError(AnalyticsProblem.ALARM_PLANNING, e)
            } finally {
                result.finish()
            }
        }
    }

    @SuppressLint("InlinedApi") // the last action is only ever sent by Android 12 and newer
    private companion object {
        const val TAG = "BootReceiver"
        val TIME_LIMIT = 8.seconds
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
