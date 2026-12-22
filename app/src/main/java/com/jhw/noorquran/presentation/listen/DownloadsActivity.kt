package com.jhw.noorquran.presentation.listen

import android.app.Dialog
import android.view.LayoutInflater
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityDownloadsBinding
import com.jhw.noorquran.databinding.ItemDownloadBinding
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.view_models.DownloadRow
import com.jhw.noorquran.domain.view_models.DownloadsUiState
import com.jhw.noorquran.domain.view_models.DownloadsViewModel
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.formatSize
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** What is on the phone and on its way, with the room it takes. */
class DownloadsActivity : BaseActivity<ActivityDownloadsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDownloadsBinding = ActivityDownloadsBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: DownloadsViewModel by viewModel()
    private val screenAds: ScreenAds by inject()

    /** What is paused stays where it is while this is open. */
    private val connection: PlayerConnection by inject()
    private val adapter = DownloadAdapter(::onRemove) { viewModel.tryAgain(it.download) }
    private var dialog: Dialog? = null

    override fun setupViews(): Unit = with(binding) {
        lifecycle.addObserver(connection)
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.downloads_title, screenAds.back(this@DownloadsActivity, AdPlace.DOWNLOADS))
        screenAds.slots(this@DownloadsActivity, this@DownloadsActivity, AdPlace.DOWNLOADS, adSlotTop, mid = null, adSlotBottom)
        list.applyNavigationBarBottomPadding()
        list.itemAnimator = null
        list.adapter = adapter
        wifiRow.onClick(0) { viewModel.setWifiOnly(!viewModel.state.value.isWifiOnly) }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.errors.collectEvents { error ->
            showToast(getString(if (error == ApiError.NO_SPACE) R.string.downloads_no_space else R.string.error_message))
        }
    }

    private fun show(state: DownloadsUiState) = with(binding) {
        wifiSwitch.isChecked = state.isWifiOnly
        val rows = state.rows ?: return
        adapter.show(rows)
        used.visibleIf(rows.isNotEmpty())
        used.text = getString(R.string.downloads_used, formatSize(state.usedBytes))
        if (rows.isNotEmpty()) this.state.root.gone() else {
            this.state.showEmpty(R.drawable.ic_download, R.string.downloads_empty_title, R.string.downloads_empty_message)
        }
    }

    /** What is still loading is cancelled at once; a finished surah asks first. */
    private fun onRemove(row: DownloadRow) {
        if (row.download.state != DownloadState.COMPLETE) return viewModel.remove(row.download)
        dialog?.dismiss()
        dialog = AppDialog.show(
            context = this,
            popup = "download_delete",
            title = getString(R.string.downloads_delete_title, surahName(row.surah)),
            message = getString(R.string.downloads_delete_message),
            primaryLabel = getString(R.string.action_delete),
            secondaryLabel = getString(R.string.action_cancel),
            onPrimary = { viewModel.remove(row.download) },
        )
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private class DownloadAdapter(
        private val onRemove: (DownloadRow) -> Unit,
        private val onTryAgain: (DownloadRow) -> Unit,
    ) : RowAdapter<DownloadRow, ItemDownloadBinding>(ItemDownloadBinding::inflate) {

        fun show(rows: List<DownloadRow>) = replace(rows) { it.download.reciterId to it.download.surah }

        override fun ItemDownloadBinding.bind(item: DownloadRow, index: Int) {
            val context = root.context
            val download = item.download
            val isComplete = download.state == DownloadState.COMPLETE
            val hasFailed = download.state == DownloadState.FAILED
            root.showAsCardRow(index, itemCount)
            downloadIcon.setImageResource(if (isComplete) R.drawable.ic_check else R.drawable.ic_download)
            downloadTitle.text = context.surahName(item.surah)
            downloadReciter.text = context.reciterName(item.reciter)
            val loaded = context.getString(
                R.string.downloads_progress, context.formatSize(download.downloadedBytes), context.formatSize(download.totalBytes)
            )
            downloadStatus.text = when {
                isComplete -> context.formatSize(download.totalBytes)
                hasFailed && download.error == ApiError.NO_SPACE -> context.getString(R.string.downloads_no_space)
                hasFailed -> context.getString(R.string.downloads_failed)
                item.wait == DownloadRow.Wait.WIFI -> context.getString(R.string.downloads_waiting_wifi)
                item.wait == DownloadRow.Wait.INTERNET -> context.getString(R.string.downloads_waiting_internet)
                item.wait == DownloadRow.Wait.TURN -> context.getString(R.string.downloads_waiting)
                else -> loaded
            }
            downloadProgress.visibleIf(download.isActive)
            downloadProgress.progress =
                if (download.totalBytes <= 0) 0 else (downloadProgress.max * download.downloadedBytes / download.totalBytes).toInt()
            downloadRemove.setImageResource(if (download.isActive) R.drawable.ic_close else R.drawable.ic_delete)
            downloadRemove.contentDescription =
                context.getString(if (download.isActive) R.string.action_cancel else R.string.action_delete)
            downloadRemove.expandTouchTarget()
            downloadRemove.onClick { onRemove(item) }
            root.onClick(button = "download_item") { if (hasFailed) onTryAgain(item) }
            root.isClickable = hasFailed
        }
    }
}
