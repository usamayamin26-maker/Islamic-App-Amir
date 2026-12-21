package com.jhw.noorquran.presentation.components

import android.app.Activity
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.snackbar.Snackbar
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.jhw.noorquran.R
import com.jhw.noorquran.ads.AdsController

/**
 * Google Play's in-app update, the same as in the other JH apps. Create it in `onCreate`: it registers for an
 * activity result, which has to happen before the activity is STARTED. It follows the lifecycle by itself.
 *
 * `in_app_update_type` in the ads JSON (not touched by `all_ads_on`):
 * - 0 off
 * - 1 flexible (default): it downloads while the app is used, then a snackbar offers to restart.
 * - 2 immediate: Play's full screen, which has to be taken; refusing it closes the app.
 *
 * It only finds an update for an app installed from Google Play (internal testing is enough).
 */
class InAppUpdateManager(
    private val activity: ComponentActivity,
    /** What the snackbar stays above. */
    private val snackbarAnchor: () -> View?,
) : DefaultLifecycleObserver {

    private val updates: AppUpdateManager = AppUpdateManagerFactory.create(activity)
    private var restartSnackbar: Snackbar? = null

    private val updateType: Int = when (AdsController.config().int("in_app_update_type", 1)) {
        1 -> AppUpdateType.FLEXIBLE
        2 -> AppUpdateType.IMMEDIATE
        else -> TYPE_OFF
    }

    private val launcher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            if (updateType == AppUpdateType.IMMEDIATE && result.resultCode != Activity.RESULT_OK) activity.finish()
        }

    private val installListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) showRestartSnackbar()
    }

    init {
        activity.lifecycle.addObserver(this)
        if (updateType == AppUpdateType.FLEXIBLE) updates.registerListener(installListener)
    }

    /** Asks Play, once per process, and starts the update when there is one. */
    fun checkForUpdate() {
        if (updateType == TYPE_OFF || isChecked) return
        isChecked = true
        updates.appUpdateInfo
            .addOnSuccessListener { info ->
                val isThere = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                if (isThere && info.isUpdateTypeAllowed(updateType)) startUpdate(info)
            }
            .addOnFailureListener { Log.w(TAG, "No update check: not installed from Play?", it) }
    }

    private fun startUpdate(info: AppUpdateInfo) {
        if (activity.isFinishing || activity.isDestroyed) return
        // Play's screen covers the app: the way back from it shows no app open ad.
        AdsController.skipNextResume()
        updates.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(updateType).build())
    }

    override fun onResume(owner: LifecycleOwner) {
        if (updateType == TYPE_OFF) return
        updates.appUpdateInfo.addOnSuccessListener { info ->
            val isInProgress = info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            when {
                // Downloaded while the app was in the background.
                info.installStatus() == InstallStatus.DOWNLOADED -> showRestartSnackbar()
                // An immediate update that was left half way.
                updateType == AppUpdateType.IMMEDIATE && isInProgress -> startUpdate(info)
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        updates.unregisterListener(installListener)
        restartSnackbar = null
    }

    private fun showRestartSnackbar() {
        if (restartSnackbar?.isShownOrQueued == true || activity.isFinishing || activity.isDestroyed) return
        val root = activity.findViewById<View>(android.R.id.content) ?: return
        restartSnackbar = Snackbar.make(root, R.string.update_downloaded, Snackbar.LENGTH_INDEFINITE).apply {
            setAction(R.string.update_restart) { updates.completeUpdate() }
            setActionTextColor(activity.getColor(R.color.accent))
            anchorView = snackbarAnchor()
            view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text)?.typeface =
                ResourcesCompat.getFont(activity, R.font.ui_regular)
            view.findViewById<TextView>(com.google.android.material.R.id.snackbar_action)?.typeface =
                ResourcesCompat.getFont(activity, R.font.ui_bold)
            show()
        }
    }

    private companion object {
        const val TAG = "InAppUpdateManager"
        const val TYPE_OFF = -1

        /** Not again each time MainActivity is built, as after a change of language. */
        var isChecked = false
    }
}
