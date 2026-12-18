package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.GridLayoutManager
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityWordByWordBinding
import com.jhw.noorquran.databinding.ItemWordBinding
import com.jhw.noorquran.databinding.ItemWordsHeaderBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.QuranWord
import com.jhw.noorquran.domain.view_models.ReaderViewModel
import com.jhw.noorquran.domain.view_models.WordByWordUiState
import com.jhw.noorquran.domain.view_models.WordByWordViewModel
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.utils.applyNavigationBarBottomMargin
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** An ayah word by word, each with its sound and its meaning (the API has them in English only). */
class WordByWordActivity : BaseActivity<ActivityWordByWordBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityWordByWordBinding = ActivityWordByWordBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: WordByWordViewModel by viewModel()
    private val ayahAdapter = AyahAdapter()
    private val wordAdapter = WordAdapter()

    override fun setupViews(): Unit = with(binding) {
        header.setUp(R.string.words_title, ::finish)
        steps.applyNavigationBarBottomMargin()
        buttonPrevious.onClick(STEP_PAUSE_MS) { viewModel.previous() }
        buttonNext.onClick(STEP_PAUSE_MS) { viewModel.next() }
        words.adapter = ConcatAdapter(ayahAdapter, wordAdapter)
        words.layoutManager = GridLayoutManager(this@WordByWordActivity, COLUMNS).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = if (position < ayahAdapter.itemCount) COLUMNS else 1
            }
        }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: WordByWordUiState) = with(binding) {
        header.showSubtitle(state.surah?.let { ayahReference(it, state.ayah) }.orEmpty())
        buttonPrevious.isEnabled = state.hasPrevious
        buttonNext.isEnabled = state.hasNext
        loading.root.showSpinner(state.isLoading)
        words.visibleIf(state.error == null)
        if (state.error == null) this.state.root.gone() else {
            this.state.showError(state.error, R.string.quran_offline_message, viewModel::load)
        }
        if (state.isLoading) return@with // the ayah before stays until the next one is here
        val isOther = ayahAdapter.items != listOf(state.arabic)
        ayahAdapter.items = listOf(state.arabic)
        wordAdapter.items = state.words
        if (isOther) words.scrollToPosition(0)
    }

    private class AyahAdapter : RowAdapter<String, ItemWordsHeaderBinding>(ItemWordsHeaderBinding::inflate) {
        override fun ItemWordsHeaderBinding.bind(item: String, index: Int) {
            root.text = item
        }
    }

    private class WordAdapter : RowAdapter<QuranWord, ItemWordBinding>(ItemWordBinding::inflate) {
        override fun ItemWordBinding.bind(item: QuranWord, index: Int) {
            wordArabic.text = item.arabic
            wordSound.text = item.transliteration?.text
            wordSound.visibleIf(!item.transliteration?.text.isNullOrBlank())
            wordMeaning.text = item.translation
        }
    }

    companion object {
        private const val COLUMNS = 2
        private const val STEP_PAUSE_MS = 150L

        fun intent(context: Context, id: AyahId): Intent = Intent(context, WordByWordActivity::class.java)
            .putExtra(ReaderViewModel.KEY_SURAH, id.surah)
            .putExtra(ReaderViewModel.KEY_AYAH, id.ayah)
    }
}
