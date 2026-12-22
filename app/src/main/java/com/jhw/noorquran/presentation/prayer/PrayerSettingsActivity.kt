package com.jhw.noorquran.presentation.prayer

import android.Manifest
import android.app.Dialog
import android.os.Build
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityPrayerSettingsBinding
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.databinding.ItemSettingBinding
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.view_models.PrayerSettingsUiState
import com.jhw.noorquran.domain.view_models.PrayerSettingsViewModel
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.adapters.showChoice
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.PermissionRequester
import com.jhw.noorquran.presentation.components.exactAlarmDialog
import com.jhw.noorquran.presentation.components.hijriText
import com.jhw.noorquran.presentation.components.hint
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.presentation.components.methodLabel
import com.jhw.noorquran.presentation.components.openBatterySettings
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.signedNumber
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.presentation.service.PrayerNotifications
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import java.util.Locale
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** How the times are worked out, and whether the alerts can come on time. */
class PrayerSettingsActivity : BaseActivity<ActivityPrayerSettingsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityPrayerSettingsBinding = ActivityPrayerSettingsBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: PrayerSettingsViewModel by viewModel()
    private val sharedPref: SharedPref by inject()
    private val scheduler: PrayerAlarmScheduler by inject()
    private var dialog: Dialog? = null

    @Suppress("InlinedApi") // POST_NOTIFICATIONS is only asked for on Android 13+
    private val alerts by lazy(LazyThreadSafetyMode.NONE) {
        PermissionRequester(
            activity = this,
            permission = Manifest.permission.POST_NOTIFICATIONS,
            refused = sharedPref::isAlertsRefused,
            settingsTitle = R.string.permission_alerts_title,
            settingsMessage = R.string.permission_alerts_message,
            onGranted = { PrayerNotifications.showTest(this) },
        )
    }

    override fun setupViews(): Unit = with(binding) {
        alerts // registers its launchers before the activity starts
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.prayer_settings_title, ::finish)
        scroll.applyNavigationBarBottomPadding()
        madhab.setUp(R.string.asr_hanafi, R.string.asr_shafi) { viewModel.onMadhabSelected(isHanafi = it == 0) }
        val adjustments = HijriDates.ADJUSTMENTS.toList()
        hijri.setUp(adjustments.map(::signedNumber)) { viewModel.onHijriAdjusted(adjustments[it]) }
        testRow.set(R.string.settings_test, R.string.settings_test_hint, R.drawable.ic_bell) { sendTest() }
        lateRow.set(R.string.settings_late, R.string.settings_late_hint, R.drawable.ic_chevron) { openBatterySettings(this@PrayerSettingsActivity) }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    /** Back from one of Android's own pages. */
    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        showAlertRows()
    }

    private fun show(state: PrayerSettingsUiState) = with(binding) {
        val country = state.country?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(appLocale) }
        showChoices(methods, state.methods, state.method, viewModel::onMethodSelected) { method ->
            val usual = if (method == state.usualMethod && !country.isNullOrEmpty()) getString(R.string.settings_method_usual, country) else null
            getString(methodLabel(method)) to usual
        }
        madhab.selected = if (state.isHanafi) 0 else 1
        hijri.selected = state.hijriAdjustment - HijriDates.ADJUSTMENTS.first
        hijriToday.text = getString(R.string.settings_hijri_today, hijriText(state.hijriToday))
        ruleGroup.visibleIf(state.highLatitudeRule != null)
        state.highLatitudeRule?.let { rule ->
            showChoices(rules, HighLatitudeRule.entries, rule, viewModel::onRuleSelected) { getString(it.label) to getString(it.hint) }
        }
    }

    /** One card of rows with a tick. The rows stay; only their texts and the tick change. */
    private fun <T> showChoices(
        card: LinearLayout,
        choices: List<T>,
        selected: T,
        onSelected: (T) -> Unit,
        texts: (T) -> Pair<String, String?>,
    ) {
        choices.forEachIndexed { index, choice ->
            val row = if (index < card.childCount) ItemChoiceBinding.bind(card.getChildAt(index)) else {
                ItemChoiceBinding.inflate(layoutInflater, card, true)
            }
            val (title, subtitle) = texts(choice)
            row.choiceTitle.text = title
            row.choiceSubtitle.text = subtitle
            row.choiceSubtitle.visibleIf(subtitle != null)
            row.showChoice(choice == selected, index, choices.size)
            row.root.onClick(0, button = "choice_item") { onSelected(choice) }
        }
    }

    private fun showAlertRows() = with(binding) {
        // Before Android 12 every app may ring on time: nothing to show.
        val hasExactRow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val isExact = scheduler.canBeExact()
        exactRow.root.visibleIf(hasExactRow)
        exactRow.set(
            R.string.settings_exact,
            if (isExact) R.string.settings_exact_on else R.string.settings_exact_off,
            if (isExact) R.drawable.ic_check else R.drawable.ic_chevron,
        ) {
            dialog?.dismiss()
            dialog = exactAlarmDialog(this@PrayerSettingsActivity)
        }
        exactRow.root.isClickable = !isExact
        val rows = listOfNotNull(exactRow.takeIf { hasExactRow }, testRow, lateRow)
        rows.forEachIndexed { index, row -> row.root.showAsCardRow(index, rows.size) }
    }

    private fun ItemSettingBinding.set(@StringRes title: Int, @StringRes hint: Int, @DrawableRes icon: Int, onClick: () -> Unit) {
        settingTitle.setText(title)
        settingHint.setText(hint)
        settingIcon.setImageResource(icon)
        root.onClick(button = resources.getResourceEntryName(title)) { onClick() }
    }

    private fun sendTest() {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !alerts.isGranted() -> alerts.request()
            !PrayerNotifications.areOn(this) -> alerts.showSettingsDialog()
            else -> PrayerNotifications.showTest(this)
        }
    }

    override fun onDestroy() {
        dialog?.dismiss()
        alerts.dismiss()
        super.onDestroy()
    }
}
