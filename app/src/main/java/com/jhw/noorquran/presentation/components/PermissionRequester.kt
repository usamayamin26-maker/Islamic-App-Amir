package com.jhw.noorquran.presentation.components

import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.jhw.noorquran.R
import kotlin.reflect.KMutableProperty0

/**
 * Asks for one runtime permission. The screen has already said why, beside its button, so Android's
 * prompt comes at once. Denied for good, when Android no longer shows its prompt, a dialog
 * ([settingsTitle], [settingsMessage]) offers the app's page in Settings; coming back from there with
 * the permission runs [onGranted].
 *
 * [refused] is kept on the phone: without it a first prompt that was only dismissed looks the same to
 * the app as one that is denied for good.
 *
 * Create it as a property of the activity: the launchers must be registered before it starts.
 */
class PermissionRequester(
    private val activity: AppCompatActivity,
    private val permission: String,
    private val refused: KMutableProperty0<Boolean>,
    @param:StringRes private val settingsTitle: Int,
    @param:StringRes private val settingsMessage: Int,
    private val onGranted: () -> Unit,
) {
    private var dialog: Dialog? = null

    private val requestLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            refused.set(false)
            onGranted()
        } else {
            val canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
            if (!canAskAgain && refused.get()) showSettingsDialog()
            refused.set(true)
        }
    }

    private val settingsLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (isGranted()) onGranted()
    }

    fun isGranted(): Boolean =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    fun request() = if (isGranted()) onGranted() else requestLauncher.launch(permission)

    /** Call from onDestroy. */
    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    fun showSettingsDialog() {
        dialog?.dismiss()
        dialog = AppDialog.show(
            context = activity,
            popup = "permission_settings",
            title = activity.getString(settingsTitle),
            message = activity.getString(settingsMessage),
            primaryLabel = activity.getString(R.string.permission_open_settings),
            secondaryLabel = activity.getString(R.string.action_cancel),
            onPrimary = {
                try {
                    settingsLauncher.launch(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", activity.packageName, null))
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Opening the app's settings failed", e)
                }
            },
        )
    }

    private companion object {
        const val TAG = "PermissionRequester"
    }
}
