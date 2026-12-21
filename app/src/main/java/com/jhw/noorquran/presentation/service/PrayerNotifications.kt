package com.jhw.noorquran.presentation.service

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.MainTab
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.formatTime
import com.jhw.noorquran.utils.withLanguage
import java.time.Instant
import java.time.ZoneId
import org.koin.core.context.GlobalContext

/** The prayer alerts' channel and their texts, in the app's language. The sound is the system's own. */
object PrayerNotifications {
    private const val TAG = "PrayerNotifications"
    private const val CHANNEL = "prayer"
    private const val ALERT_ID = 2001
    private const val TEST_ID = 2002

    /** Also gives it its name in a new language. */
    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
            .setName(context.inAppLanguage().getString(R.string.alert_channel))
            .setVibrationEnabled(true)
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** Allowed for the app, and the channel not switched off by itself. */
    fun areOn(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled() && manager.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** The next prayer's alert takes the place of this one. One that [isLate] says when the prayer began. */
    fun show(context: Context, prayer: Prayer, at: Instant, place: Place, isLate: Boolean) {
        val texts = context.inAppLanguage()
        val name = texts.getString(prayer.label)
        val city = place.nameIn(languageTag())
        val time = texts.formatTime(at, ZoneId.of(place.timezone))
        post(
            context, ALERT_ID,
            title = texts.getString(R.string.list_two, name, if (isLate) city else time),
            text = if (isLate) texts.getString(R.string.alert_text_late, name, time) else texts.getString(R.string.alert_text, name, city),
            at = at.toEpochMilli(),
        )
    }

    fun showTest(context: Context) {
        val texts = context.inAppLanguage()
        post(
            context, TEST_ID, texts.getString(R.string.alert_test_title), texts.getString(R.string.alert_test_text),
            System.currentTimeMillis(),
        )
    }

    @SuppressLint("MissingPermission") // areOn
    private fun post(context: Context, id: Int, title: String, text: String, at: Long) {
        createChannel(context)
        if (!areOn(context)) return
        val open = PendingIntent.getActivity(
            context, id, MainActivity.intent(context, MainTab.PRAYER),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_nav_prayer)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(at)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // Android 7 has no channels.
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
            ScreenAds.onPrayerAlert()
        } catch (e: SecurityException) {
            Log.w(TAG, "Notifications were switched off meanwhile", e)
        }
    }

    /** From the app's one SharedPref (Koin starts in BaseApp, before any receiver runs). */
    private fun languageTag(): String = GlobalContext.get().get<SharedPref>().languageTag
}

/** Texts of a notification: a receiver or a service has the phone's language, not the app's. */
internal fun Context.inAppLanguage(): Context = withLanguage(GlobalContext.get().get<SharedPref>().languageTag)
