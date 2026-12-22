package com.jhw.noorquran.presentation.components

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import com.jhw.noorquran.R

private const val TAG = "ExactAlarms"

/** Android's page with the app's battery use. Not in the SDK by name, so some phones do not have it. */
private const val BATTERY_PAGE = "android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL"

/** Why Android is going to ask, then its page. Only for Android 12 and newer (PrayerAlarmScheduler.canBeExact). */
fun exactAlarmDialog(context: Context, @StringRes message: Int = R.string.exact_message): Dialog = AppDialog.show(
    context = context,
    popup = "exact_alarm",
    title = context.getString(R.string.exact_title),
    message = context.getString(message),
    primaryLabel = context.getString(R.string.permission_open_settings),
    secondaryLabel = context.getString(R.string.action_not_now),
    onPrimary = { openExactAlarmSettings(context) },
)

@SuppressLint("InlinedApi") // see exactAlarmDialog
private fun openExactAlarmSettings(context: Context) {
    context.openFirst(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
}

/** Where a phone stops apps in the background. */
fun openBatterySettings(context: Context) {
    context.openFirst(BATTERY_PAGE, Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
}

/** The first of these pages for this app that the phone has. */
private fun Context.openFirst(vararg actions: String) {
    actions.forEach { action ->
        try {
            startActivity(Intent(action, Uri.fromParts("package", packageName, null)))
            return
        } catch (e: Exception) {
            Log.w(TAG, "No page $action: ${e.javaClass.simpleName}")
        }
    }
}
