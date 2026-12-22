package com.jhw.noorquran.presentation.hadith

import android.view.LayoutInflater
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityListBinding
import com.jhw.noorquran.databinding.ItemHadithCollectionBinding
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.view_models.HadithUiState
import com.jhw.noorquran.domain.view_models.HadithViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.collectionDetails
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The ten collections. */
class HadithActivity : BaseActivity<ActivityListBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityListBinding = ActivityListBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: HadithViewModel by viewModel()
    private val adapter = CollectionAdapter { Screens.open(this, Screens.hadithList(this, it.key)) }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_hadith, ::finish)
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_search, R.string.hadith_search) {
            Screens.open(this@HadithActivity, Screens.hadithSearch(this@HadithActivity, null))
        }
        englishNote.visibleIf(isEnglishOnlyNoteNeeded())
        list.applyNavigationBarBottomPadding()
        list.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: HadithUiState) = with(binding) {
        adapter.items = state.collections
        loading.root.showSpinner(state.isLoading && state.collections.isEmpty())
        if (state.error != null && state.collections.isEmpty()) {
            this.state.showError(state.error, R.string.hadith_offline_message, viewModel::load)
        } else {
            this.state.root.gone()
        }
    }

    private class CollectionAdapter(private val onClick: (HadithCollection) -> Unit) :
        RowAdapter<HadithCollection, ItemHadithCollectionBinding>(ItemHadithCollectionBinding::inflate) {

        override fun ItemHadithCollectionBinding.bind(item: HadithCollection, index: Int) {
            root.showAsCardRow(index, itemCount)
            collectionName.text = item.name
            collectionDetails.text = root.context.collectionDetails(item)
            collectionArabic.text = item.nameArabic
            collectionArabic.visibleIf(item.nameArabic.isNotBlank())
            root.onClick(button = "collection_item") { onClick(item) }
        }
    }
}
