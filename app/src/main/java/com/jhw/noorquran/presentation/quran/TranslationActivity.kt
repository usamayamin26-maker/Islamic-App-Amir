package com.jhw.noorquran.presentation.quran

import android.view.LayoutInflater
import androidx.core.content.res.ResourcesCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityTranslationBinding
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.view_models.TranslationUiState
import com.jhw.noorquran.domain.view_models.TranslationViewModel
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showChoice
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.onClick
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The API's twelve translations: the first one, and a second one or none. */
class TranslationActivity : BaseActivity<ActivityTranslationBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityTranslationBinding = ActivityTranslationBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: TranslationViewModel by viewModel()
    private val adapter = TranslationAdapter { viewModel.choose(it) }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.translations_title, ::finish)
        segments.setUp(R.string.translation_first, R.string.translation_second) { viewModel.showSecond(it == 1) }
        translations.applyNavigationBarBottomPadding()
        translations.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: TranslationUiState) {
        binding.segments.selected = if (state.isSecondOpen) 1 else 0
        // A row is its translation and whether it has the tick, so a new choice is a new list.
        adapter.items = state.choices.map { it to (it == state.selected) }
    }

    private class TranslationAdapter(private val onChoose: (QuranTranslation?) -> Unit) :
        RowAdapter<Pair<QuranTranslation?, Boolean>, ItemChoiceBinding>(ItemChoiceBinding::inflate) {

        override fun ItemChoiceBinding.bind(item: Pair<QuranTranslation?, Boolean>, index: Int) {
            val (translation, isSelected) = item
            if (translation == null) {
                choiceTitle.setText(R.string.translation_none)
                choiceSubtitle.setText(R.string.translation_none_hint)
            } else {
                choiceTitle.setText(translation.title)
                choiceSubtitle.setText(translation.language.englishName)
            }
            val titleFont = if (translation == QuranTranslation.URDU) R.font.noto_nastaliq_bold else {
                if (translation == null) R.font.ui_bold else R.font.manrope_bold
            }
            choiceTitle.typeface = ResourcesCompat.getFont(root.context, titleFont)
            choiceSubtitle.typeface =
                ResourcesCompat.getFont(root.context, if (translation == null) R.font.ui_regular else R.font.manrope_regular)
            showChoice(isSelected, index, itemCount)
            root.onClick(0, button = "translation_item") { onChoose(translation) }
        }
    }
}
