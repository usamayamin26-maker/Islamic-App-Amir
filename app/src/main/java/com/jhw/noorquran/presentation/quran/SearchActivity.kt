package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivitySearchBinding
import com.jhw.noorquran.databinding.ItemRecentBinding
import com.jhw.noorquran.databinding.ItemRecentHeaderBinding
import com.jhw.noorquran.domain.view_models.SearchUiState
import com.jhw.noorquran.domain.view_models.SearchViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.HadithResultAdapter
import com.jhw.noorquran.presentation.adapters.QuranResultAdapter
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.showKeyboard
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The Quran and the hadith collections, searched while typing. */
class SearchActivity : BaseActivity<ActivitySearchBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySearchBinding = ActivitySearchBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: SearchViewModel by viewModel()

    private val quranAdapter = QuranResultAdapter { id ->
        viewModel.remember()
        Screens.open(this, Screens.reader(this, id))
    }
    private val hadithAdapter = HadithResultAdapter { hadith ->
        viewModel.remember()
        Screens.open(this, Screens.hadith(this, hadith.collection, hadith.number))
    }
    private val recentHeaderAdapter = RecentHeaderAdapter { viewModel.clearRecent() }
    private val recentAdapter = RecentAdapter(onClick = ::searchAgain, onDelete = { viewModel.deleteRecent(it) })

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.action_search, ::finish)
        searchField.search.setHint(R.string.search_hint)
        searchField.search.doAfterTextChanged { text ->
            searchField.searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
            viewModel.onTyped(text.toString())
        }
        searchField.search.setOnEditorActionListener { view, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                view.hideKeyboard()
                viewModel.onSubmitted()
            }
            true
        }
        searchField.searchClear.onClick(0) {
            searchField.search.text?.clear()
            searchField.search.showKeyboard()
        }
        segments.setUp(R.string.nav_quran, R.string.tool_hadith) { viewModel.showHadith(it == 1) }
        // From the hadith screens only hadith are searched: the Quran's tab would lead elsewhere.
        val state = viewModel.state.value
        segments.visibleIf(!state.isHadith)
        if (state.isHadith) {
            searchField.search.setHint(R.string.hadith_search_hint)
            val collectionName = state.collection?.let { intent.getStringExtra(EXTRA_NAME) }
            header.showTitle(collectionName ?: getString(R.string.hadith_search), isEnglish = collectionName != null)
        }
        recents.adapter = ConcatAdapter(recentHeaderAdapter, recentAdapter)
        listOf(results, recents).forEach { list ->
            list.applyNavigationBarBottomPadding()
            list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_DRAGGING) list.hideKeyboard()
                }
            })
        }
        if (viewModel.state.value.query.isEmpty()) searchField.search.post { searchField.search.showKeyboard() }
    }

    private fun searchAgain(query: String) = with(binding.searchField.search) {
        setText(query)
        setSelection(query.length)
        hideKeyboard()
        viewModel.onSubmitted()
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: SearchUiState) = with(binding) {
        segments.selected = if (state.isHadith) 1 else 0
        val isSearching = state.query.isNotEmpty()
        recents.visibleIf(!isSearching && state.recents.isNotEmpty())
        recentHeaderAdapter.items = if (state.recents.isEmpty()) emptyList() else listOf(Unit)
        recentAdapter.items = state.recents
        loading.root.showSpinner(state.isLoading)
        showResults(state)
        resultCount.visibleIf(state.count > 0)
        resultCount.text = if (state.count >= SearchViewModel.MOST_RESULTS) {
            getString(R.string.search_count_most, formatNumber(state.count))
        } else {
            resources.getQuantityString(R.plurals.search_count, state.count, formatNumber(state.count))
        }
        when {
            state.error != null -> this.state.showError(state.error, R.string.search_offline_message, viewModel::tryAgain)
            state.isLoading || state.count > 0 || recents.visibility == View.VISIBLE -> this.state.root.gone()
            !isSearching -> this.state.showEmpty(R.drawable.ic_search, R.string.search_start_title, R.string.search_start_message)
            else -> this.state.showEmpty(
                R.drawable.ic_search, R.string.search_empty_title,
                if (state.isArabicQuery) R.string.search_empty_arabic else R.string.search_empty_message,
            )
        }
    }

    private fun showResults(state: SearchUiState) = with(binding) {
        results.visibleIf(state.count > 0)
        val adapter: RecyclerView.Adapter<*> = if (state.isHadith) hadithAdapter else quranAdapter
        if (results.adapter !== adapter) results.adapter = adapter
        hadithAdapter.query = state.query
        hadithAdapter.items = state.hadiths
        quranAdapter.query = state.query
        quranAdapter.translationLanguage = state.translation.languageTag
        quranAdapter.names = state.names
        quranAdapter.items = state.quran
    }

    companion object {
        private const val EXTRA_NAME = "name"

        /** Hadith only: in [collection], or in all ten. */
        fun forHadith(context: Context, collection: String?, name: String? = null): Intent =
            Intent(context, SearchActivity::class.java)
                .putExtra(SearchViewModel.KEY_HADITH, true)
                .putExtra(SearchViewModel.KEY_COLLECTION, collection)
                .putExtra(EXTRA_NAME, name)
    }

    private class RecentHeaderAdapter(private val onClear: () -> Unit) :
        RowAdapter<Unit, ItemRecentHeaderBinding>(ItemRecentHeaderBinding::inflate) {
        override fun ItemRecentHeaderBinding.bind(item: Unit, index: Int) = recentClear.onClick { onClear() }
    }

    private class RecentAdapter(private val onClick: (String) -> Unit, private val onDelete: (String) -> Unit) :
        RowAdapter<String, ItemRecentBinding>(ItemRecentBinding::inflate) {
        override fun ItemRecentBinding.bind(item: String, index: Int) {
            root.showAsCardRow(index, itemCount)
            recentText.text = item
            root.onClick(button = "recent_search") { onClick(item) }
            recentDelete.onClick(0) { onDelete(item) }
        }
    }
}
