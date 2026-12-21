package com.jhw.noorquran.presentation.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.presentation.onboarding.SplashActivity

/** The company's messages (Firebase console), on a channel of their own: switching them off leaves the prayer alerts. */
object GeneralNotifications {

    /** The same as `default_notification_channel_id` in the manifest. */
    private const val CHANNEL = "general"
    private const val MESSAGE_ID = 1001

    /** Also gives it its name in a new language. */
    fun createChannel(context: Context) {
        val channel = NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
            .setName(context.inAppLanguage().getString(R.string.general_channel))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    /** A new message takes the place of the last one. A tap opens the app. */
    @SuppressLint("MissingPermission") // areNotificationsEnabled
    fun show(context: Context, title: String, text: String) {
        createChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, MESSAGE_ID, Intent(context, SplashActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        manager.notify(MESSAGE_ID, notification)
    }
}
