package com.jhw.noorquran.presentation.settings

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivitySettingsBinding
import com.jhw.noorquran.databinding.ItemSettingBinding
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.ReaderPage
import com.jhw.noorquran.domain.view_models.SettingsUiEvent
import com.jhw.noorquran.domain.view_models.SettingsUiState
import com.jhw.noorquran.domain.view_models.SettingsViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.formatSize
import com.jhw.noorquran.presentation.components.madhabLabel
import com.jhw.noorquran.presentation.components.methodLabel
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.quran.title
import com.jhw.noorquran.utils.Constants
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.shareText
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * Every choice of the app with what it is set to now, the space it uses, and the way to the company. Opened from
 * Home and More. Each row's own screen does the choosing; reading is set right here.
 */
class SettingsActivity : BaseActivity<ActivitySettingsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySettingsBinding = ActivitySettingsBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: SettingsViewModel by viewModel()
    private val screenAds: ScreenAds by inject()
    private var dialog: Dialog? = null

    private lateinit var languageRow: ItemSettingBinding
    private lateinit var translationsRow: ItemSettingBinding
    private lateinit var reciterRow: ItemSettingBinding
    private lateinit var prayerRow: ItemSettingBinding
    private lateinit var downloadsRow: ItemSettingBinding
    private lateinit var audioRow: ItemSettingBinding
    private lateinit var quranRow: ItemSettingBinding
    private lateinit var textsRow: ItemSettingBinding
    private lateinit var clearRow: ItemSettingBinding

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.action_settings, screenAds.back(this@SettingsActivity, AdPlace.SETTINGS))
        screenAds.slots(this@SettingsActivity, this@SettingsActivity, AdPlace.SETTINGS, adSlotTop, adSlotMid, adSlotBottom)
        scroll.applyNavigationBarBottomPadding()

        languageRow = appRows.row(R.string.settings_language, lead = R.drawable.ic_globe) { openAfterAd(Screens.language(this@SettingsActivity)) }
        translationsRow = appRows.row(R.string.translations_title, lead = R.drawable.ic_book) { open(Screens.translations(this@SettingsActivity)) }
        reciterRow = appRows.row(R.string.reciter_label, lead = R.drawable.ic_headphones) { open(Screens.reciters(this@SettingsActivity, isForAyahs = false)) }
        prayerRow = appRows.row(R.string.prayer_settings_title, lead = R.drawable.ic_nav_prayer) { open(Screens.prayerSettings(this@SettingsActivity)) }
        downloadsRow = appRows.row(R.string.downloads_title, lead = R.drawable.ic_download) { openAfterAd(Screens.downloads(this@SettingsActivity)) }
        appRows.showAsCard()

        views.setUp(R.string.reader_by_ayah, R.string.reader_page_view) { viewModel.setPageView(it == 1) }
        pages.setUp(R.string.reader_light, R.string.reader_sepia, R.string.reader_dark) { viewModel.setPage(ReaderPage.entries[it]) }
        size.addOnChangeListener { _, value, isFromUser -> if (isFromUser) viewModel.setArabicSize(value.toInt()) }

        audioRow = storageRows.row(R.string.settings_storage_audio, icon = null, lead = R.drawable.ic_headphones)
        quranRow = storageRows.row(R.string.settings_storage_quran, icon = null, lead = R.drawable.ic_book)
        textsRow = storageRows.row(R.string.settings_storage_texts, icon = null, lead = R.drawable.ic_words)
        clearRow = storageRows.row(R.string.settings_clear_texts, icon = null, lead = R.drawable.ic_delete) { askToClear() }
        clearRow.hint(getString(R.string.settings_clear_texts_hint))
        storageRows.showAsCard()

        aboutRows.row(R.string.settings_share_app, lead = R.drawable.ic_share) { shareApp() }
        aboutRows.row(R.string.settings_rate, lead = R.drawable.ic_star) { rate() }
        aboutRows.row(R.string.settings_feedback, lead = R.drawable.ic_hadith) { sendFeedback() }.hint(Constants.FEEDBACK_EMAIL)
        // No address yet: the row stays away rather than open nothing (docs/release-checklist.md).
        if (Constants.PRIVACY_POLICY_URL.isNotEmpty()) aboutRows.row(R.string.settings_privacy, lead = R.drawable.ic_shield) { openLink(Constants.PRIVACY_POLICY_URL) }
        if (Constants.TERMS_URL.isNotEmpty()) aboutRows.row(R.string.settings_terms, lead = R.drawable.ic_book) { openLink(Constants.TERMS_URL) }
        aboutRows.row(R.string.settings_credits, lead = R.drawable.ic_check) { open(Screens.credits(this@SettingsActivity)) }.hint(getString(R.string.settings_credits_hint))
        aboutRows.showAsCard()

        version.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME, formatNumber(BuildConfig.VERSION_CODE))
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.events.collectEvents { event ->
            if (event == SettingsUiEvent.TextsCleared) toast(getString(R.string.settings_cleared))
        }
    }

    /** Every return may come from a screen that changed one of the choices. */
    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun show(state: SettingsUiState) = with(binding) {
        languageRow.hint(AppLanguage.of(state.languageTag)?.let { getString(it.nativeName) })
        val names = state.translations.map { getString(it.title) }
        translationsRow.hint(if (names.size < 2) names.firstOrNull() else getString(R.string.list_two, names[0], names[1]))
        reciterRow.hint(state.reciter?.let(::reciterName))
        prayerRow.hint(
            state.prayerMethod.takeIf { it.isNotEmpty() }?.let {
                getString(R.string.dot_join, getString(methodLabel(it)), getString(madhabLabel(state.asrMadhab)))
            },
        )
        downloadsRow.hint(
            if (state.downloadCount == 0) getString(R.string.downloads_empty_title)
            else getString(R.string.downloads_used, formatSize(state.downloadBytes)),
        )
        views.selected = if (state.isPageView) 1 else 0
        pages.selected = state.page.ordinal
        if (state.arabicSize > 0 && size.value.toInt() != state.arabicSize) size.value = state.arabicSize.toFloat()
        sizeTitle.text = getString(R.string.dot_join, getString(R.string.reader_arabic_size), formatNumber(state.arabicSize))
        val counting = getString(R.string.settings_counting)
        audioRow.hint(state.storage?.let { formatSize(it.audio) } ?: counting)
        quranRow.hint(state.storage?.let { formatSize(it.quran) } ?: counting)
        textsRow.hint(state.storage?.let { formatSize(it.otherTexts) } ?: counting)
        clearRow.root.isEnabled = !state.isClearing
    }

    private fun LinearLayout.row(
        @StringRes title: Int,
        @DrawableRes icon: Int? = R.drawable.ic_chevron,
        @DrawableRes lead: Int? = null,
        onClick: (() -> Unit)? = null,
    ): ItemSettingBinding {
        val row = ItemSettingBinding.inflate(layoutInflater, this, true)
        row.settingTitle.setText(title)
        row.settingHint.visibleIf(false)
        row.settingIcon.visibleIf(icon != null)
        icon?.let(row.settingIcon::setImageResource)
        row.settingLead.visibleIf(lead != null)
        lead?.let(row.settingLead::setImageResource)
        if (onClick != null) {
            row.root.onClick { onClick() }
        } else {
            row.root.isClickable = false
            row.root.isFocusable = false
        }
        return row
    }

    private fun open(screen: Intent) = Screens.open(this, screen)

    /** Not for the translations and the reciters: they belong to the Quran. */
    private fun openAfterAd(screen: Intent) = screenAds.forward(this, AdPlace.SETTINGS) { open(screen) }

    private fun ItemSettingBinding.hint(text: String?) {
        settingHint.text = text
        settingHint.visibleIf(!text.isNullOrEmpty())
    }

    private fun LinearLayout.showAsCard() {
        for (i in 0 until childCount) getChildAt(i).showAsCardRow(i, childCount)
    }

    private fun askToClear() {
        dialog?.dismiss()
        dialog = AppDialog.show(
            this,
            title = getString(R.string.settings_clear_title),
            message = getString(R.string.settings_clear_message),
            primaryLabel = getString(R.string.action_clear),
            secondaryLabel = getString(R.string.action_cancel),
            onPrimary = viewModel::clearTexts,
        )
    }

    private fun shareApp() = shareText(
        getString(R.string.settings_share_app_text, Constants.PLAY_STORE_WEB + packageName),
        getString(R.string.action_share),
    )

    /** The Play Store app, or its web page where there is none. */
    private fun rate() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Constants.PLAY_STORE_APP + packageName)))
        } catch (_: ActivityNotFoundException) {
            openLink(Constants.PLAY_STORE_WEB + packageName)
        }
    }

    /** Only the app's version, Android's version and the phone's model go with it, all visible in the mail. */
    private fun sendFeedback() {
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

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            toast(getString(R.string.settings_no_app))
        }
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }
}
