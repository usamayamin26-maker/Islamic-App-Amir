package com.jhw.noorquran.presentation.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Intent
import android.os.Build
import android.view.LayoutInflater
import androidx.activity.addCallback
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivitySetupBinding
import com.jhw.noorquran.domain.view_models.PlaceUiEvent
import com.jhw.noorquran.domain.view_models.PlaceUiState
import com.jhw.noorquran.domain.view_models.PlaceViewModel
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.PermissionRequester
import com.jhw.noorquran.presentation.components.exactAlarmDialog
import com.jhw.noorquran.presentation.components.placeErrorText
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyNavigationBarBottomMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The two things prayer times need, each explained beside its button. Both can be left out. */
@SuppressLint("InlinedApi") // POST_NOTIFICATIONS is only asked for on Android 13+
class SetupActivity : BaseActivity<ActivitySetupBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySetupBinding = ActivitySetupBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: PlaceViewModel by viewModel()
    private val sharedPref: SharedPref by inject()
    private val scheduler: PrayerAlarmScheduler by inject()
    private var exactDialog: Dialog? = null

    private val location by lazy(LazyThreadSafetyMode.NONE) {
        PermissionRequester(
            activity = this,
            permission = Manifest.permission.ACCESS_COARSE_LOCATION,
            refused = sharedPref::isLocationRefused,
            settingsTitle = R.string.permission_location_title,
            settingsMessage = R.string.permission_location_message,
            onGranted = viewModel::useLocation,
        )
    }
    private val alerts by lazy(LazyThreadSafetyMode.NONE) {
        PermissionRequester(
            activity = this,
            permission = Manifest.permission.POST_NOTIFICATIONS,
            refused = sharedPref::isAlertsRefused,
            settingsTitle = R.string.permission_alerts_title,
            settingsMessage = R.string.permission_alerts_message,
            onGranted = {
                showAlerts()
                askForExactAlarms()
            },
        )
    }

    override fun setupViews(): Unit = with(binding) {
        // Both register their launchers now, before the activity starts.
        location
        alerts
        header.setUp(R.string.setup_title, onBack = null)
        openApp.applyNavigationBarBottomMargin()
        locationButton.expandTouchTarget()
        alertsButton.expandTouchTarget()
        locationButton.onClick { location.request() }
        cityRow.onClick { Screens.open(this@SetupActivity, Screens.city(this@SetupActivity)) }
        alertsButton.onClick { onAlertsClicked() }
        openApp.onClick {
            startActivity(Intent(this@SetupActivity, MainActivity::class.java))
            finish()
        }
        onBackPressedDispatcher.addCallback(this@SetupActivity) { moveTaskToBack(true) }
    }

    override fun observeState() {
        viewModel.state.collectState(::showPlace)
        viewModel.events.collectEvents { event ->
            if (event is PlaceUiEvent.Failed) toast(getString(placeErrorText(event.code)), long = true)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
        showAlerts()
    }

    private fun showPlace(state: PlaceUiState) = with(binding) {
        val place = state.place
        locationTitle.text = place?.nameIn(appLocale.language) ?: getString(R.string.setup_location_title)
        locationHint.setText(if (place == null) R.string.setup_location_hint else R.string.setup_location_set)
        locationLoading.root.visibleIf(state.isFinding)
        locationButton.visibleIf(!state.isFinding)
        locationButton.setText(if (place == null) R.string.setup_use_gps else R.string.setup_found)
        locationButton.showDone(place != null)
    }

    /** Before Android 13 there is nothing to ask for: only notifications that were switched off. */
    private fun onAlertsClicked() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !alerts.isGranted()) {
            alerts.request()
        } else if (!areAlertsOn()) {
            alerts.showSettingsDialog()
        }
    }

    /** Once here. Skipped, the Prayer tab asks one more time (SharedPref.isExactAlarmExplained). */
    private fun askForExactAlarms() {
        if (exactDialog != null || scheduler.canBeExact()) return
        exactDialog = exactAlarmDialog(this, R.string.setup_exact_message)
    }

    private fun areAlertsOn(): Boolean = NotificationManagerCompat.from(this).areNotificationsEnabled()

    private fun showAlerts() = with(binding.alertsButton) {
        val isOn = areAlertsOn()
        setText(if (isOn) R.string.setup_allowed else R.string.setup_allow)
        showDone(isOn)
    }

    private fun MaterialButton.showDone(isDone: Boolean) {
        backgroundTintList =
            ContextCompat.getColorStateList(context, if (isDone) R.color.brand_soft else R.color.brand)
        setTextColor(ContextCompat.getColor(context, if (isDone) R.color.brand else R.color.on_brand))
    }

    override fun onDestroy() {
        location.dismiss()
        alerts.dismiss()
        exactDialog?.dismiss()
        super.onDestroy()
    }
}
