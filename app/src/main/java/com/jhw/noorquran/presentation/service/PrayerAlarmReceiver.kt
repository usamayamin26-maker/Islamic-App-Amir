package com.jhw.noorquran.presentation.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.utils.AlertPlan
import com.jhw.noorquran.utils.PrayerAlert
import com.jhw.noorquran.utils.SharedPref
import java.time.Instant
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** A prayer begins. Everything is checked again: much can have changed since the alarm was set. */
class PrayerAlarmReceiver : BroadcastReceiver(), KoinComponent {

    override fun onReceive(context: Context, intent: Intent) {
        val prayer = Prayer.entries.getOrNull(intent.getIntExtra(KEY_PRAYER, -1)) ?: return
        val at = Instant.ofEpochMilli(intent.getLongExtra(KEY_AT, 0))
        val end = intent.getLongExtra(KEY_END, 0).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
        val now = Instant.now()
        val sharedPref = get<SharedPref>()
        val places = get<PlaceRepository>()
        val place = places.getPlace()
        val alert = "$prayer $at"
        val reason = when {
            place == null || places.getPrayerQuery().hashCode() != intent.getIntExtra(KEY_QUERY, 0) -> "other settings"
            !sharedPref.isAlertOn(prayer) -> "bell off"
            !AlertPlan.isInTime(at, end, now) -> "too late"
            // The phone's clock was set back over it.
            sharedPref.lastAlert == alert -> "shown already"
            !PrayerNotifications.areOn(context) -> "notifications off"
            else -> null
        }
        if (BuildConfig.DEBUG) Log.i(TAG, "$prayer, ${now.toEpochMilli() - at.toEpochMilli()} ms after its time: ${reason ?: "shown"}")
        if (reason != null || place == null) return
        sharedPref.lastAlert = alert
        PrayerNotifications.show(context, prayer, at, place, isLate = AlertPlan.isLate(at, now))
    }

    companion object {
        private const val TAG = "PrayerAlarmReceiver"
        private const val KEY_PRAYER = "prayer"
        private const val KEY_AT = "at"
        private const val KEY_END = "end"
        private const val KEY_QUERY = "query"

        /** [query] goes along as a number only: an alarm of an earlier city or method shows nothing. */
        fun intent(context: Context, alert: PrayerAlert, query: PrayerQuery): Intent =
            Intent(context, PrayerAlarmReceiver::class.java)
                .putExtra(KEY_PRAYER, alert.prayer.ordinal)
                .putExtra(KEY_AT, alert.at.toEpochMilli())
                .putExtra(KEY_END, alert.end?.toEpochMilli() ?: 0)
                .putExtra(KEY_QUERY, query.hashCode())
    }
}
