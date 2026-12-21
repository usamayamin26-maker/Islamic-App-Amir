package com.jhw.noorquran.presentation.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.Constants
import com.jhw.noorquran.utils.toast

/** The app's page in the Play Store app, or on the web where there is none. */
fun Activity.openPlayStore() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.PLAY_STORE_APP + packageName)))
    } catch (_: ActivityNotFoundException) {
        openLink(Constants.PLAY_STORE_WEB + packageName)
    }
}

/** Only the app's version, Android's version and the phone's model go with it, all visible in the mail. */
fun Activity.sendFeedback() {
    val body = getString(
        R.string.settings_feedback_body,
        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "${Build.MANUFACTURER} ${Build.MODEL}",
    )
    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(Constants.FEEDBACK_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.settings_feedback_subject))
        .putExtra(Intent.EXTRA_TEXT, body)
    try {
        startActivity(mail)
    } catch (_: ActivityNotFoundException) {
        toast(getString(R.string.settings_no_app))
    }
}

fun Activity.openLink(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        toast(getString(R.string.settings_no_app))
    }
}
