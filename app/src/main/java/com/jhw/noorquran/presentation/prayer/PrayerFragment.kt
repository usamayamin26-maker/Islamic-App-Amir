package com.jhw.noorquran.presentation.prayer

import android.Manifest
import android.app.Dialog
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.FragmentPrayerBinding
import com.jhw.noorquran.databinding.ItemPrayerBinding
import com.jhw.noorquran.databinding.ViewPrayerNoticeBinding
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerTimes
import com.jhw.noorquran.domain.view_models.PlaceUiEvent
import com.jhw.noorquran.domain.view_models.PlaceViewModel
import com.jhw.noorquran.domain.view_models.PrayerUiState
import com.jhw.noorquran.domain.view_models.PrayerViewModel
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.presentation.components.PermissionRequester
import com.jhw.noorquran.presentation.components.SkyScrim
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.presentation.components.bearingText
import com.jhw.noorquran.presentation.components.exactAlarmDialog
import com.jhw.noorquran.presentation.components.hijriText
import com.jhw.noorquran.presentation.components.icon
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.presentation.components.madhabLabel
import com.jhw.noorquran.presentation.components.methodLabel
import com.jhw.noorquran.presentation.components.placeErrorText
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.presentation.service.PrayerNotifications
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.formatDate
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.formatTime
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.reportTap
import com.jhw.noorquran.utils.sitCloseUnder
import com.jhw.noorquran.utils.visibleIf
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One day's times, each prayer with its own alert, and what stands in the way of the alerts. */
class PrayerFragment : BaseFragment<FragmentPrayerBinding>(), SkyTab {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentPrayerBinding =
        FragmentPrayerBinding::inflate

    private val viewModel: PrayerViewModel by viewModel()
    private val placeViewModel: PlaceViewModel by viewModel()
    private val sharedPref: SharedPref by inject()
    private val scheduler: PrayerAlarmScheduler by inject()
    private lateinit var alerts: PermissionRequester
    private lateinit var location: PermissionRequester
    private var dialog: Dialog? = null
    private var skyScrim: SkyScrim? = null
    override val isSkyGone: Boolean get() = skyScrim?.isSkyGone == true

    private val rows: Map<Prayer, ItemPrayerBinding>
        get() = with(binding) {
            mapOf(Prayer.FAJR to fajr, Prayer.DHUHR to dhuhr, Prayer.ASR to asr, Prayer.MAGHRIB to maghrib, Prayer.ISHA to isha)
        }

    /** MainActivity adds its tabs in its onCreate, so the launchers are there before it starts. */
    @Suppress("InlinedApi") // POST_NOTIFICATIONS is only asked for on Android 13+
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity = requireActivity() as AppCompatActivity
        alerts = PermissionRequester(
            activity = activity,
            permission = Manifest.permission.POST_NOTIFICATIONS,
            refused = sharedPref::isAlertsRefused,
            settingsTitle = R.string.permission_alerts_title,
            settingsMessage = R.string.permission_alerts_message,
            onGranted = { if (view != null) showAlertsNotice() },
        )
        location = PermissionRequester(
            activity = activity,
            permission = Manifest.permission.ACCESS_COARSE_LOCATION,
            refused = sharedPref::isLocationRefused,
            settingsTitle = R.string.permission_location_title,
            settingsMessage = R.string.permission_location_message,
            onGranted = placeViewModel::useLocation,
        )
    }

    override fun setupViews(): Unit = with(binding) {
        sky.keepClearOf(hero)
        heroBar.applyStatusBarTopMargin()
        heroBar.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ -> sky.setArcTop(bottom.toFloat()) }
        skyScrim = SkyScrim(statusScrim, scroll, { hero.bottom }) { (requireActivity() as MainActivity).updateStatusBarIcons() }
        val context = requireContext()
        monthButton.onClick { Screens.open(context, Screens.monthTimes(context)) }
        settingsButton.onClick { Screens.open(context, Screens.prayerSettings(context)) }
        cityButton.onClick { Screens.open(context, Screens.city(context)) }
        qiblaBox.onClick { Screens.open(context, Screens.qibla(context)) }
        ramadanBox.onClick { Screens.open(context, Screens.ramadan(context)) }
        previousDay.onClick(0) { viewModel.onDayChanged(-1) }
        nextDay.onClick(0) { viewModel.onDayChanged(1) }
        dayButton.onClick(0) { viewModel.onTodayClicked() }
        listOf(monthButton, settingsButton, cityButton, previousDay, nextDay).forEach { it.expandTouchTarget() }
        qiblaTitle.setText(R.string.tool_qibla)
        alertsNotice.set(R.drawable.ic_bell, R.string.prayer_alerts_off)
        alertsNotice.noticeHint.setText(R.string.prayer_alerts_off_hint)
        alertsNotice.root.onClick { allowAlerts() }
        movedNotice.set(R.drawable.ic_pin, R.string.prayer_moved)
        movedNotice.root.onClick { location.request() }
        savedNotice.set(R.drawable.ic_wifi, R.string.prayer_saved_until)
        savedNotice.root.onClick { viewModel.refresh() }
        rows.forEach { (prayer, row) ->
            row.prayerName.setText(prayer.label)
            row.prayerIcon.setImageResource(prayer.icon)
            row.prayerSwitch.contentDescription = getString(R.string.prayer_alert_for, getString(prayer.label))
            row.root.onClick(0, report = false) {
                val isOn = !row.prayerSwitch.isChecked
                it.reportTap("prayer_bell", "prayer" to prayer.name.lowercase(Locale.ROOT), "state" to if (isOn) "on" else "off")
                onBellClicked(prayer, isOn)
            }
        }
    }

    private fun ViewPrayerNoticeBinding.set(@DrawableRes icon: Int, @StringRes title: Int) {
        noticeIcon.setImageResource(icon)
        noticeTitle.setText(title)
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        placeViewModel.state.collectState { showMoved(viewModel.state.value.hasMoved, it.isFinding) }
        placeViewModel.events.collectEvents { event ->
            when (event) {
                PlaceUiEvent.Saved -> viewModel.refresh()
                is PlaceUiEvent.Failed -> showToast(getString(placeErrorText(event.code)))
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { tick() }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.refresh()
        showAlertsNotice()
    }

    override fun onResume() {
        super.onResume()
        skyScrim?.update()
        showAlertsNotice()
        explainExactAlarms()
    }

    /** Moves "Now" on at the next prayer, and the day at midnight. */
    private suspend fun tick() {
        var last = Instant.MIN
        while (true) {
            val now = viewModel.now()
            val moment = viewModel.state.value.moment
            if (moment != null && (now >= moment.validUntil || now < last)) viewModel.onTimePassed()
            last = now
            delay(1000L - now.toEpochMilli() % 1000)
        }
    }

    // ---- alerts ----

    private fun onBellClicked(prayer: Prayer, isOn: Boolean) {
        viewModel.onAlertChanged(prayer, isOn)
        if (isOn && !PrayerNotifications.areOn(requireContext())) allowAlerts()
    }

    /** Before Android 13 there is nothing to ask for: only notifications that were switched off. */
    private fun allowAlerts() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !alerts.isGranted()) {
            alerts.request()
        } else {
            alerts.showSettingsDialog()
        }
    }

    private fun showAlertsNotice() =
        binding.alertsNotice.root.visibleIf(sharedPref.cityName != null && !PrayerNotifications.areOn(requireContext()))

    /** Once, and only when there is something to be on time for. Prayer settings always has it. */
    private fun explainExactAlarms() {
        if (sharedPref.isExactAlarmExplained || sharedPref.cityName == null) return
        if (scheduler.canBeExact() || !PrayerNotifications.areOn(requireContext())) return
        sharedPref.isExactAlarmExplained = true
        dialog = exactAlarmDialog(requireContext())
    }

    // ---- state ----

    private fun show(state: PrayerUiState): Unit = with(binding) {
        val moment = state.moment ?: return
        val today = state.today ?: return
        val context = requireContext()
        sky.show(moment.sky, moment.sunProgress)
        val place = state.place
        val city = place?.nameIn(context.appLocale.language) ?: getString(R.string.home_no_city)
        cityButton.text = getString(R.string.list_two, city, context.formatDate(today, "EEEdMMM"))
        showMoved(state.hasMoved, placeViewModel.state.value.isFinding)
        savedNotice.root.visibleIf(state.savedUntil != null)
        state.savedUntil?.let {
            savedNotice.noticeHint.text = getString(R.string.prayer_saved_until_hint, context.formatDate(it, "dMMMM"))
        }
        val failed = place != null && state.day == null && state.error != null
        times.visibleIf(place != null)
        this.state.root.visibleIf(place == null || failed)
        if (place == null) showNoCity() else if (failed) {
            this.state.showError(state.error.orEmpty(), R.string.offline_prayer_message) { viewModel.refresh() }
        }
        showDay(state)
        showBoxes(state, today)
        methodLine.text = getString(R.string.prayer_method_line, getString(methodLabel(state.method)), getString(madhabLabel(state.madhab)))
    }

    private fun showNoCity() = with(binding.state) {
        stateIcon.setImageResource(R.drawable.ic_pin)
        stateTitle.setText(R.string.home_needs_city)
        stateMessage.setText(R.string.setup_intro)
        stateButton.setText(R.string.home_choose_city)
        stateButton.onClick { Screens.open(requireContext(), Screens.city(requireContext())) }
    }

    private fun showDay(state: PrayerUiState) = with(binding) {
        val context = requireContext()
        val times = state.day?.times
        dayTitle.text = if (state.isToday) getString(R.string.prayer_today) else {
            context.formatDate(state.date ?: LocalDate.now(), "EEEEdMMMM")
        }
        dayHijri.text = state.hijri?.let(context::hijriText)
        dayHijri.sitCloseUnder(dayTitle)
        rows.forEach { (prayer, row) ->
            val isNow = state.isToday && state.moment?.current == prayer
            row.root.setBackgroundResource(if (isNow) R.drawable.shape_prayer_row_now else R.drawable.shape_prayer_row)
            row.prayerNow.visibleIf(isNow)
            row.prayerNow.sitCloseUnder(row.prayerName)
            row.prayerTime.text = fullTime(times, times?.of(prayer))
            row.prayerSwitch.isChecked = prayer in state.alertsOn
        }
        sunriseTime.text = fullTime(times, times?.sunrise)
        noTimesNote.visibleIf(times != null && (times.sunrise == null || Prayer.entries.any { times.of(it) == null }))
    }

    private fun fullTime(times: PrayerTimes?, time: String?): String = when {
        time != null -> requireContext().formatTime(time)
        times != null -> getString(R.string.time_none)
        else -> getString(R.string.time_missing)
    }

    private fun showBoxes(state: PrayerUiState, today: LocalDate) = with(binding) {
        val context = requireContext()
        qiblaHint.text = state.qibla?.let(context::bearingText)
        val ramadan = state.ramadan ?: return@with
        ramadanTitle.text = getString(R.string.ramadan_title, context.formatNumber(ramadan.hijriYear))
        ramadanHint.text = if (today in ramadan) {
            getString(R.string.ramadan_day, context.formatNumber(ramadan.dayOf(today)))
        } else {
            getString(R.string.ramadan_expected, context.formatDate(ramadan.start, "dMMM"))
        }
    }

    private fun showMoved(hasMoved: Boolean, isFinding: Boolean) = with(binding.movedNotice) {
        root.visibleIf(hasMoved)
        root.isClickable = !isFinding
        noticeHint.setText(if (isFinding) R.string.prayer_moved_finding else R.string.prayer_moved_hint)
    }

    override fun onDestroy() {
        alerts.dismiss()
        location.dismiss()
        dialog?.dismiss()
        super.onDestroy()
    }
}
