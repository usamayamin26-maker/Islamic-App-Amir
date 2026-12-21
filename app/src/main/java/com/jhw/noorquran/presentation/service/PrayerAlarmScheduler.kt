package com.jhw.noorquran.presentation.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.getSystemService
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.analytics.AnalyticsProblem
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.worker.PrayerRefreshWorker
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.AlertPlan
import com.jhw.noorquran.utils.PrayerAlert
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The alarms of the next 14 days, for the prayers whose bell is on. [plan] may run at any time and as often
 * as it likes: an alarm is replaced, never doubled, and one that is no longer wanted is cancelled.
 */
class PrayerAlarmScheduler(
    private val context: Context,
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val sharedPref: SharedPref,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val alarmManager get() = context.getSystemService<AlarmManager>()
    private val mutex = Mutex()

    /** Now, and again after every change of place, method, madhab, rule, bell or language. */
    @OptIn(FlowPreview::class)
    suspend fun planOnEveryChange() = sharedPref.alertChanges.debounce(CHANGES_PAUSE_MS).collect {
        try {
            PrayerNotifications.createChannel(context)
            GeneralNotifications.createChannel(context)
            PrayerRefreshWorker.scheduleDaily(context)
            plan()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Some phones refuse an alarm or a channel: the app itself goes on.
            Log.e(TAG, "Planning failed", e)
            AppAnalytics.handledError(AnalyticsProblem.ALARM_PLANNING, e)
        }
    }

    /** From what is on the phone at once, then with the months that had to be loaded. */
    suspend fun plan() {
        planSaved()
        val query = placeRepository.getPrayerQuery() ?: return
        val month = YearMonth.from(today(query))
        if (isSaved(query, month) && isSaved(query, month.plusMonths(1))) return
        val answers = listOf(month, month.plusMonths(1)).map { prayerRepository.getMonth(query, it) }
        planSaved()
        if (answers.any { it.data == null }) PrayerRefreshWorker.runWhenOnline(context)
    }

    /** Without the network: for a receiver, which has only seconds. */
    suspend fun planSaved() = mutex.withLock {
        val query = placeRepository.getPrayerQuery()
        val now = clock.instant()
        val days = query?.let { savedDays(it) }.orEmpty()
        val alerts = AlertPlan.ahead(now, days, sharedPref::isAlertOn)
        val due = AlertPlan.due(now, days).map { it.slot }.toSet()
        val isExact = canBeExact()
        val planned = alerts.associateBy { it.slot }
        repeat(AlertPlan.SLOTS) { slot ->
            val alert = planned[slot]
            if (alert != null && query != null) set(alert, query, isExact) else if (slot !in due) {
                cancel(slot)
                cancel(SECOND + slot)
            }
        }
        if (BuildConfig.DEBUG) Log.i(TAG, "Planned ${alerts.size} alerts, exact: $isExact")
    }

    /** False on Android 12 and newer until the person allows it: then Android may deliver a little later. */
    fun canBeExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager?.canScheduleExactAlarms() == true

    private suspend fun savedDays(query: PrayerQuery) = today(query).let { today ->
        // Yesterday's Isha can be after midnight. On the first of a month yesterday may not be on the phone.
        prayerRepository.getSavedDays(query, today.minusDays(1), AlertPlan.DAYS_AHEAD + 1)
            .ifEmpty { prayerRepository.getSavedDays(query, today, AlertPlan.DAYS_AHEAD) }
    }

    private suspend fun isSaved(query: PrayerQuery, month: YearMonth): Boolean =
        prayerRepository.getSavedDays(query, month.atDay(1), month.lengthOfMonth()).size == month.lengthOfMonth()

    private fun today(query: PrayerQuery): LocalDate = LocalDate.now(clock.withZone(ZoneId.of(query.timezone)))

    private fun set(alert: PrayerAlert, query: PrayerQuery, isExact: Boolean) {
        val manager = alarmManager ?: return
        val at = alert.at.toEpochMilli()
        fun intent(code: Int) = PendingIntent.getBroadcast(
            context, code, PrayerAlarmReceiver.intent(context, alert, query), FLAGS or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (isExact) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(alert.slot))
                cancel(SECOND + alert.slot)
                return
            } catch (e: SecurityException) {
                // Taken back between the question and the alarm.
                Log.w(TAG, "Exact alarms are not allowed any more", e)
            }
        }
        // Android may deliver this one an hour late. The second one comes within ten minutes, but not while the
        // phone is in Doze. The receiver shows whichever is first and only that.
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(alert.slot))
        manager.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, intent(SECOND + alert.slot))
    }

    private fun cancel(code: Int) {
        val intent = PendingIntent.getBroadcast(
            context, code, Intent(context, PrayerAlarmReceiver::class.java), FLAGS or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        alarmManager?.cancel(intent)
        intent.cancel()
    }

    private companion object {
        const val TAG = "PrayerAlarmScheduler"
        const val FLAGS = PendingIntent.FLAG_IMMUTABLE

        /** The request codes of the second, inexact alarms. */
        const val SECOND = 100

        /** Android 12 and newer allow no shorter one. */
        const val WINDOW_MS = 10 * 60_000L

        /** A new place is seven values written one after the other. */
        const val CHANGES_PAUSE_MS = 300L
    }
}
