package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.ConcatAdapter
import com.intuit.sdp.R as SdpR
import com.intuit.ssp.R as SspR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityTafsirBinding
import com.jhw.noorquran.databinding.ItemTafsirNoteBinding
import com.jhw.noorquran.databinding.ItemTafsirTextBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.TafsirEdition
import com.jhw.noorquran.domain.view_models.ReaderViewModel
import com.jhw.noorquran.domain.view_models.TafsirUiState
import com.jhw.noorquran.domain.view_models.TafsirViewModel
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setLanguage
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One ayah in one of the API's four tafsirs. The text is the API's own, only set in paragraphs. */
class TafsirActivity : BaseActivity<ActivityTafsirBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityTafsirBinding = ActivityTafsirBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: TafsirViewModel by viewModel()
    private val textAdapter = TextAdapter()
    private val noteAdapter = NoteAdapter()
    private val chips = mutableMapOf<String, TextView>()

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tafsir_title, ::finish)
        paragraphs.applyNavigationBarBottomPadding()
        paragraphs.adapter = ConcatAdapter(textAdapter, noteAdapter)
        viewModel.state.value.editions.forEach(::addChip)
    }

    private fun addChip(edition: TafsirEdition) {
        val style = R.style.Widget_NoorQuran_Chip
        val chip = TextView(ContextThemeWrapper(this, style), null, 0, style)
        chip.text = getString(R.string.details_two, getString(edition.title), getString(edition.languageName))
        chip.onClick(0) { viewModel.select(edition) }
        val gap = resources.getDimensionPixelSize(SdpR.dimen._4sdp)
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.setMargins(gap, gap, gap, gap)
        binding.editions.addView(chip, params)
        chips[edition.key] = chip
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: TafsirUiState) = with(binding) {
        header.showSubtitle(state.surah?.let { ayahReference(it, state.ayah) }.orEmpty())
        chips.forEach { (key, chip) ->
            val isNew = key == state.edition.key && !chip.isSelected
            chip.isSelected = key == state.edition.key
            if (isNew) editionsScroll.post { editionsScroll.requestChildFocus(editions, chip) }
        }
        loading.root.showSpinner(state.isLoading)
        val hasText = state.paragraphs.isNotEmpty()
        paragraphs.visibleIf(hasText)
        when {
            state.error != null -> this.state.showError(state.error, R.string.quran_offline_message, viewModel::load)
            state.isLoading || hasText -> this.state.root.gone()
            else -> this.state.showEmpty(R.drawable.ic_book, R.string.tafsir_empty_title, R.string.tafsir_empty_message)
        }
        if (!hasText) return@with
        val language = if (state.edition.language == "arabic") "ar" else "en"
        textAdapter.items = listOfNotNull(state.arabic?.let { Piece(it, null) }) + state.paragraphs.map { Piece(it, language) }
        noteAdapter.items = listOf(Unit)
        paragraphs.scrollToPosition(0)
    }

    private val TafsirEdition.title: Int
        get() = when (key) {
            "maarif" -> R.string.tafsir_maarif
            "muyassar" -> R.string.tafsir_muyassar
            else -> R.string.tafsir_ibn_kathir
        }

    private val TafsirEdition.languageName: Int
        get() = if (language == "arabic") R.string.language_ar else R.string.language_en

    /** [language] null: the ayah itself. */
    private data class Piece(val text: String, val language: String?)

    private class TextAdapter : RowAdapter<Piece, ItemTafsirTextBinding>(ItemTafsirTextBinding::inflate) {
        override fun ItemTafsirTextBinding.bind(item: Piece, index: Int) = with(root) {
            val isAyah = item.language == null
            setBackgroundResource(
                when {
                    itemCount == 1 -> R.drawable.shape_row_single_fill
                    index == 0 -> R.drawable.shape_row_top_fill
                    index == itemCount - 1 -> R.drawable.shape_row_bottom_fill
                    else -> R.drawable.shape_row_middle_fill
                }
            )
            setLanguage(item.language ?: "ar")
            if (isAyah) typeface = ResourcesCompat.getFont(context, R.font.amiri_quran)
            val size = if (isAyah) SspR.dimen._20ssp else if (item.language == "ar") SspR.dimen._16ssp else SspR.dimen._12ssp
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(size))
            // Long Latin text needs air between its lines; the Arabic fonts bring their own.
            setLineSpacing(0f, if (item.language == "en") LATIN_LINES else 1f)
            setTextColor(ContextCompat.getColor(context, if (isAyah) R.color.text_primary else R.color.text_body))
            text = item.text
        }

        private companion object {
            const val LATIN_LINES = 1.2f
        }
    }

    private class NoteAdapter : RowAdapter<Unit, ItemTafsirNoteBinding>(ItemTafsirNoteBinding::inflate) {
        override fun ItemTafsirNoteBinding.bind(item: Unit, index: Int) = Unit
    }

    companion object {
        fun intent(context: Context, id: AyahId): Intent = Intent(context, TafsirActivity::class.java)
            .putExtra(ReaderViewModel.KEY_SURAH, id.surah)
            .putExtra(ReaderViewModel.KEY_AYAH, id.ayah)
    }
}
