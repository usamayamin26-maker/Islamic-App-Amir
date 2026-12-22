package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogReaderSettingsBinding
import com.jhw.noorquran.domain.entities.ReaderPage
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.QuranDownloadStatus
import com.jhw.noorquran.domain.view_models.QuranDownloadUiState
import com.jhw.noorquran.domain.view_models.ReaderSettings
import com.jhw.noorquran.domain.view_models.ReaderViewModel
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/** Every change shows on the page behind the sheet at once. The script is missing while IndoPak has no font. */
class ReaderSettingsSheet(
    private val context: Context,
    private val viewModel: ReaderViewModel,
    player: AudioPlayer,
    onReciters: () -> Unit,
    onTranslations: () -> Unit,
) {
    private val binding = DialogReaderSettingsBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet).asPopup("reader_settings")

    init {
        dialog.setContentView(binding.root)
        dialog.behavior.skipCollapsed = true
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        with(binding) {
            views.setUp(R.string.reader_by_ayah, R.string.reader_page_view) { viewModel.setPageView(it == 1) }
            pages.setUp(R.string.reader_light, R.string.reader_sepia, R.string.reader_dark) {
                viewModel.setPage(ReaderPage.entries[it])
            }
            translationRow.onClick { onTranslations() }
            reciterRow.onClick { onReciters() }
            continueSwitch.isChecked = player.continuesNextSurah.value
            continueRow.onClick(0) {
                continueSwitch.isChecked = !continueSwitch.isChecked
                player.setContinuesNextSurah(continueSwitch.isChecked)
            }
            show(viewModel.state.value.settings)
            size.addOnChangeListener { _, value, isFromUser -> if (isFromUser) viewModel.setArabicSize(value.toInt()) }
            downloadButton.onClick {
                if (viewModel.download.value.isActive) viewModel.cancelDownload() else viewModel.startDownload()
            }
        }
    }

    fun show(settings: ReaderSettings) = with(binding) {
        views.selected = if (settings.isPageView) 1 else 0
        pages.selected = settings.page.ordinal
        if (size.value.toInt() != settings.arabicSize) size.value = settings.arabicSize.toFloat()
        val names = settings.translations.map { context.getString(it.title) }
        translationNames.text = if (names.size < 2) names.firstOrNull() else {
            context.getString(R.string.list_two, names[0], names[1])
        }
    }

    fun show(reciter: Reciter?) {
        binding.reciterName.text = reciter?.let(context::reciterName)
        binding.reciterName.visibleIf(reciter != null)
    }

    fun show(download: QuranDownloadUiState) = with(binding) {
        val saved = context.formatNumber(download.saved)
        val total = context.formatNumber(download.total)
        downloadStatus.text = when {
            download.isDone -> context.getString(R.string.download_done)
            download.status == QuranDownloadStatus.WAITING -> context.getString(R.string.download_waiting, saved, total)
            download.status == QuranDownloadStatus.FAILED -> context.getString(R.string.download_failed, saved, total)
            else -> context.getString(R.string.download_progress, saved, total)
        }
        downloadButton.visibleIf(!download.isDone)
        downloadButton.setText(if (download.isActive) R.string.action_cancel else R.string.action_save)
        downloadProgress.visibleIf(download.isActive)
        downloadProgress.max = download.total
        downloadProgress.setProgressCompat(download.saved, false)
    }
}
