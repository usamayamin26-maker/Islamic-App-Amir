package com.jhw.noorquran.presentation.adapters

import android.view.View
import androidx.core.content.ContextCompat
import android.content.res.ColorStateList
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemAudioSurahBinding
import com.jhw.noorquran.domain.entities.AudioDownload
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.presentation.components.ayahCount
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/** [isCurrent]: it is in the player; [isPlaying]: and heard. [isAsking]: its size is being looked up. */
data class AudioSurahRow(
    val surah: Surah,
    val isCurrent: Boolean,
    val isPlaying: Boolean,
    val download: AudioDownload?,
    val isAsking: Boolean,
)

class AudioSurahAdapter(
    private val onPlay: (Surah) -> Unit,
    private val onDownload: (AudioSurahRow) -> Unit,
) : RowAdapter<AudioSurahRow, ItemAudioSurahBinding>(ItemAudioSurahBinding::inflate) {

    /** Progress changes one row twice a second: only what is different is bound again. */
    fun show(rows: List<AudioSurahRow>) = replace(rows) { it.surah.number }

    override fun ItemAudioSurahBinding.bind(item: AudioSurahRow, index: Int) {
        val context = root.context
        root.showAsCardRow(index, itemCount)
        audioTitle.text = context.surahName(item.surah)
        audioSubtitle.text = context.getString(
            R.string.details_two, context.formatNumber(item.surah.number), context.ayahCount(item.surah.versesCount)
        )
        audioPlay.setBackgroundResource(if (item.isCurrent) R.drawable.shape_round_brand else R.drawable.shape_round_brand_soft)
        audioPlay.imageTintList =
            ColorStateList.valueOf(ContextCompat.getColor(context, if (item.isCurrent) R.color.on_brand else R.color.brand))
        audioPlay.setImageResource(if (item.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        root.onClick(0, button = "surah_item") { onPlay(item.surah) }
        bindDownload(item)
    }

    private fun ItemAudioSurahBinding.bindDownload(item: AudioSurahRow) {
        val context = root.context
        val download = item.download
        val isActive = download?.isActive == true
        val isComplete = download?.state == DownloadState.COMPLETE
        audioDownload.setImageResource(
            when {
                isComplete -> R.drawable.ic_check
                isActive -> R.drawable.ic_close
                else -> R.drawable.ic_download
            }
        )
        audioDownload.contentDescription = context.getString(
            when {
                isComplete -> R.string.downloads_done
                isActive -> R.string.action_cancel
                else -> R.string.action_download
            }
        )
        audioDownload.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(context, if (isComplete) R.color.brand else R.color.text_secondary)
        )
        audioDownload.onClick { onDownload(item) }
        audioDownload.expandTouchTarget()
        val hasProgress = isActive && download.downloadedBytes > 0 && download.totalBytes > 0
        // An indicator changes between its two kinds only while it is hidden.
        if (audioProgress.isIndeterminate == hasProgress) audioProgress.visibility = View.GONE
        audioProgress.isIndeterminate = !hasProgress
        if (hasProgress) audioProgress.progress = (100 * download.downloadedBytes / download.totalBytes).toInt()
        audioProgress.visibleIf(isActive || item.isAsking)
    }
}
