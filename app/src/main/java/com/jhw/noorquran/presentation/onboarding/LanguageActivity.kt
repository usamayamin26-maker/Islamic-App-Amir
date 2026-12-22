package com.jhw.noorquran.presentation.onboarding

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import android.view.LayoutInflater
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AnalyticsScreen
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.databinding.ActivityLanguageBinding
import com.jhw.noorquran.domain.view_models.LanguageViewModel
import com.jhw.noorquran.presentation.adapters.AppLanguageAdapter
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.reportTap
import com.jhw.noorquran.utils.visible
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * The app's language. A tap only moves the tick; Done stores and applies it. On the first run nothing has
 * the tick and Done waits for a choice; there is no way back and Done goes on to the onboarding; from Settings ([fromSettings]) Done returns there and
 * the Quran translation stays as it is.
 *
 * Applying a locale recreates the activity, and the new instance cannot tell why it was created:
 * [SharedPref.isLocaleChangePending] carries that across. Choosing the language already in effect
 * recreates nothing, so that case moves on directly.
 */
class LanguageActivity : BaseActivity<ActivityLanguageBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityLanguageBinding = ActivityLanguageBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: LanguageViewModel by viewModel()
    private val sharedPref: SharedPref by inject()
    private val screenAds: ScreenAds by inject()
    private val adapter = AppLanguageAdapter { viewModel.onLanguageSelected(it) }

    override val screenName: String
        get() = (if (isFromSettings) AnalyticsScreen.SETTINGS_LANGUAGE else AnalyticsScreen.LANGUAGE).id

    private val isFromSettings: Boolean
        get() = intent.getBooleanExtra(EXTRA_FROM_SETTINGS, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sharedPref.isLocaleChangePending) {
            sharedPref.isLocaleChangePending = false
            leave()
        }
    }

    override fun setupViews(): Unit = with(binding) {
        header.setUp(
            R.string.language_title,
            onBack = if (isFromSettings) screenAds.back(this@LanguageActivity, AdPlace.SETTINGS_LANGUAGE) else null,
        )
        languages.applyNavigationBarBottomPadding()
        header.headerAction.visible()
        header.headerAction.setText(R.string.action_done)
        header.headerAction.expandTouchTarget()
        header.headerAction.onClick(report = false) {
            it.reportTap("done", "language" to viewModel.selected.value?.tag)
            // Before the language is applied: applying it recreates this screen.
            if (isFromSettings) apply(viewModel.store()) else {
                AdsController.launchInterstitial(
                    this@LanguageActivity,
                    "is_show_admob_language_done_btn_inter",
                    unitKey = "admob_language_done_btn_inter_id",
                ) { if (!isFinishing) apply(viewModel.store()) }
            }
        }
        val place = if (isFromSettings) AdPlace.SETTINGS_LANGUAGE else AdPlace.LANGUAGE
        screenAds.slots(this@LanguageActivity, this@LanguageActivity, place, top = adSlotTop, bottom = adSlotBottom)
        // On the first run Back does nothing: it must not close the app, as in the other JH apps.
        if (!isFromSettings) onBackPressedDispatcher.addCallback(this@LanguageActivity) { }
        languages.itemAnimator = null
        languages.adapter = adapter
    }

    override fun observeState() {
        viewModel.selected.collectState {
            adapter.selected = it
            binding.header.headerAction.isEnabled = it != null
            binding.header.headerAction.alpha = if (it != null) 1f else DONE_OFF_ALPHA
        }
    }

    private fun apply(tag: String?) {
        if (tag == null) return
        if (currentLocaleTags() == tag) {
            leave()
            return
        }
        sharedPref.isLocaleChangePending = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    private fun currentLocaleTags(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags()
        } else {
            AppCompatDelegate.getApplicationLocales().toLanguageTags()
        }

    private fun leave() {
        if (isFromSettings) finish() else LaunchFlow.openNext(this, sharedPref, LaunchFlow.Step.LANGUAGE)
    }

    companion object {
        private const val DONE_OFF_ALPHA = 0.45f
        private const val EXTRA_FROM_SETTINGS = "extra_from_settings"

        fun fromSettings(context: Context): Intent =
            Intent(context, LanguageActivity::class.java).putExtra(EXTRA_FROM_SETTINGS, true)
    }
}
