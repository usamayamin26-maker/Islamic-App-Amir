package com.jhw.noorquran.presentation.service

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.R

/**
 * Push messages while the app is open, and data-only ones. With the app closed Firebase draws a console message by
 * itself, with the channel, icon and colour named in the manifest. Nothing of a message is stored or logged.
 *
 * Debug builds write the phone's token to Logcat ("FcmToken"), to send a test message to it from the console.
 */
class AppMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        if (BuildConfig.DEBUG) Log.d(TOKEN_TAG, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val text = message.notification?.body ?: message.data["body"] ?: return
        val title = message.notification?.title ?: message.data["title"] ?: getString(R.string.app_name)
        GeneralNotifications.show(this, title, text)
    }

    private companion object {
        const val TOKEN_TAG = "FcmToken"
    }
}
