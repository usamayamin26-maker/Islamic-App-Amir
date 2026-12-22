package com.jhw.noorquran.presentation.home

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.databinding.ActivityShareCardBinding
import com.jhw.noorquran.databinding.ItemSharePageBinding
import com.jhw.noorquran.domain.entities.ShareBackground
import com.jhw.noorquran.domain.entities.ShareContent
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.domain.view_models.ShareCardUiState
import com.jhw.noorquran.domain.view_models.ShareCardViewModel
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.ShareCardRenderer
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showChips
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.utils.RateUs
import com.jhw.noorquran.utils.SerializingHelper
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.plainText
import com.jhw.noorquran.utils.ShareSets
import com.jhw.noorquran.utils.shareText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import java.io.File

/**
 * An ayah, dua, hadith or name as a picture to share or keep. Each drawing goes off the main thread into its own
 * cache folder ([ShareSets]): a set that was shared stays a day, for the app that reads it; the others go when another
 * look is chosen. Saving to the gallery needs no permission on Android 10 and later; before that only sharing is offered.
 */
class ShareCardActivity : BaseActivity<ActivityShareCardBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityShareCardBinding = ActivityShareCardBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: ShareCardViewModel by viewModel()
    private val rateUs: RateUs by inject()
    private val adapter = PreviewAdapter()
    private var rendered: Rendered? = null
    private var renderJob: Job? = null
    private var isCleanedUp = false

    /** Every file step of the share sets, one after the other, in the order they were asked for. */
    private val fileWork = Dispatchers.IO.limitedParallelism(1)
    private val backgrounds = ShareBackground.entries
    private val canSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private data class Rendered(val state: ShareCardUiState, val set: File, val files: List<File>)

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.share_picture, ::finish)
        bottomBar.applyNavigationBarBottomPadding()
        preview.adapter = adapter
        preview.offscreenPageLimit = 1
        preview.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = showPageCount()
        })
        formats.setUp(R.string.share_square, R.string.share_status) { viewModel.choose(ShareFormat.entries[it]) }
        contents.setUp(R.string.share_both, R.string.share_arabic, R.string.share_meaning) {
            viewModel.choose(ShareContent.entries[it])
        }
        save.visibleIf(canSave)
        save.onClick { saveToGallery() }
        share.onClick { sharePictures() }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: ShareCardUiState) = with(binding) {
        if (state.text == null) {
            finish()
            return@with
        }
        val all = this@ShareCardActivity.backgrounds
        backgrounds.showChips(all.map { getString(it.label) }, all.indexOf(state.background)) { viewModel.choose(all[it]) }
        formats.selected = state.format.ordinal
        contents.visibleIf(state.canChooseContent)
        contents.selected = state.content.ordinal
        if (rendered?.state != state) render(state)
    }

    private fun render(state: ShareCardUiState) {
        val text = state.text ?: return
        renderJob?.cancel()
        setBusy(true)
        val earlier = rendered
        renderJob = lifecycleScope.launch {
            var set: File? = null
            val files = try {
                withContext(fileWork) {
                    // Once per screen, before anything is drawn: sets of earlier visits that are no longer needed.
                    if (!isCleanedUp) ShareSets.cleanUp(cacheDir, System.currentTimeMillis())
                    isCleanedUp = true
                    earlier?.set?.let(ShareSets::dropIfUnshared)
                    val folder = ShareSets.newSet(cacheDir, System.currentTimeMillis()).also { set = it }
                    ShareCardRenderer(this@ShareCardActivity).render(
                        text, state.background, state.format, state.content, folder, System.currentTimeMillis(),
                    )
                }
            } catch (e: CancellationException) {
                // Another look was chosen or the screen closed: no half set stays behind.
                withContext(NonCancellable + fileWork) { set?.deleteRecursively() }
                throw e
            }
            rendered = Rendered(state, requireNotNull(set), files)
            adapter.show(files, state.format)
            binding.preview.setCurrentItem(0, false)
            showPageCount()
            setBusy(false)
        }
    }

    private fun setBusy(isBusy: Boolean) = with(binding) {
        loading.root.showSpinner(isBusy)
        save.isEnabled = !isBusy
        share.isEnabled = !isBusy
    }

    private fun showPageCount() = with(binding) {
        val count = rendered?.files?.size ?: 0
        pageCount.visibleIf(count > 1)
        pageCount.text = getString(
            R.string.share_pictures_count, formatNumber(preview.currentItem + 1), formatNumber(count),
        )
    }

    /** More than [MANY_PICTURES]: the text itself may serve better, so it is offered first. Nothing is ever cut. */
    private fun sharePictures() {
        val done = rendered ?: return
        if (done.files.size <= MANY_PICTURES) return sendPictures(done)
        val count = formatNumber(done.files.size)
        AppDialog.show(
            this,
            popup = "share_many",
            title = getString(R.string.share_many_title),
            message = getString(R.string.share_many_message, count),
            primaryLabel = getString(R.string.action_share_text),
            secondaryLabel = getString(R.string.share_all_pictures),
            onPrimary = { viewModel.state.value.text?.let { shareText(it.plainText(), getString(R.string.action_share)) } },
            onSecondary = { sendPictures(done) },
        )
    }

    private fun sendPictures(done: Rendered) {
        if (done.files.isEmpty()) return
        reportPicture()
        val uris = ArrayList<Uri>(done.files.map { FileProvider.getUriForFile(this, "$packageName.files", it) })
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        send.type = "image/jpeg"
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        lifecycleScope.launch {
            // Marked before the other app can read it, and before another look could drop it.
            withContext(fileWork) { ShareSets.markShared(done.set, System.currentTimeMillis()) }
            startActivity(Intent.createChooser(send, getString(R.string.action_share)))
            rateUs.onSuccess()
        }
    }

    private fun saveToGallery() {
        if (!canSave) return
        val files = rendered?.files.orEmpty()
        if (files.isEmpty()) return
        reportPicture()
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) { files.count(::saveOne) }
            if (saved == files.size) rateUs.onSuccess()
            toast(
                if (saved == files.size) {
                    resources.getQuantityString(R.plurals.share_saved, saved, formatNumber(saved))
                } else getString(R.string.share_save_failed)
            )
        }
    }

    private fun reportPicture() {
        val state = viewModel.state.value
        state.text?.let { AppAnalytics.sharePicture(it.kind, state.format) }
    }

    private fun saveOne(file: File): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$GALLERY_FOLDER")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return runCatching {
            contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                ?: error("no stream")
            contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }.onFailure { contentResolver.delete(uri, null, null) }.isSuccess
    }

    /** Previews at half size: enough for the screen, a quarter of the memory. */
    private class PreviewAdapter : RecyclerView.Adapter<PreviewAdapter.Holder>() {
        private var files: List<File> = emptyList()
        private var format = ShareFormat.SQUARE

        fun show(files: List<File>, format: ShareFormat) {
            this.files = files
            this.format = format
            @Suppress("NotifyDataSetChanged") notifyDataSetChanged()
        }

        override fun getItemCount() = files.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemSharePageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(files[position], position, files.size)

        class Holder(binding: ItemSharePageBinding) : RecyclerView.ViewHolder(binding.root) {
            private val image: ImageView = binding.root

            fun bind(file: File, index: Int, count: Int) {
                val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                image.setImageBitmap(BitmapFactory.decodeFile(file.path, options))
                val context = image.context
                image.contentDescription = context.getString(
                    R.string.share_preview_description, context.formatNumber(index + 1), context.formatNumber(count),
                )
            }
        }
    }

    private val ShareBackground.label: Int
        get() = when (this) {
            ShareBackground.FAJR -> R.string.prayer_fajr
            ShareBackground.DHUHR -> R.string.prayer_dhuhr
            ShareBackground.ASR -> R.string.prayer_asr
            ShareBackground.MAGHRIB -> R.string.prayer_maghrib
            ShareBackground.ISHA -> R.string.prayer_isha
            ShareBackground.PLAIN -> R.string.share_plain
        }

    companion object {
        private const val GALLERY_FOLDER = "Noor Quran"
        private const val MANY_PICTURES = 10

        fun intent(context: Context, text: ShareText): Intent =
            Intent(context, ShareCardActivity::class.java)
                .putExtra(ShareCardViewModel.KEY_TEXT, SerializingHelper.toJson(text))
    }
}
