package com.jhw.noorquran.presentation.duas

import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityDuasBinding
import com.jhw.noorquran.domain.view_models.DuasUiState
import com.jhw.noorquran.domain.view_models.DuasViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The 27 topics, and a search through all 127 duas that works offline. */
class DuasActivity : BaseActivity<ActivityDuasBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDuasBinding = ActivityDuasBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: DuasViewModel by viewModel()
    private val topicAdapter = TopicAdapter { Screens.open(this, Screens.duaTopic(this, it.id)) }
    private val resultAdapter = DuaAdapter { Screens.open(this, Screens.dua(this, it.id)) }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_duas, ::finish)
        englishNote.visibleIf(isEnglishOnlyNoteNeeded())
        searchField.search.setHint(R.string.duas_search_hint)
        searchField.search.doAfterTextChanged { text ->
            searchField.searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
            viewModel.search(text.toString())
        }
        searchField.search.setOnEditorActionListener { view, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) view.hideKeyboard()
            true
        }
        searchField.searchClear.onClick(0) { searchField.search.text?.clear() }
        val grid = GridLayoutManager(this@DuasActivity, 2)
        grid.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (list.adapter === resultAdapter) 2 else 1
        }
        list.layoutManager = grid
        list.applyNavigationBarBottomPadding()
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) recyclerView.hideKeyboard()
            }
        })
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: DuasUiState) = with(binding) {
        val isSearching = state.results != null
        val adapter: RecyclerView.Adapter<*> = if (isSearching) resultAdapter else topicAdapter
        if (list.adapter !== adapter) {
            list.adapter = adapter
            // Topic cards carry their own margin; result rows run from gutter to gutter.
            val side = resources.getDimensionPixelSize(if (isSearching) SdpR.dimen._14sdp else SdpR.dimen._10sdp)
            list.setPaddingRelative(side, list.paddingTop, side, list.paddingBottom)
        }
        topicAdapter.items = state.topics
        resultAdapter.items = state.results.orEmpty()
        loading.root.showSpinner(state.isLoading && state.topics.isEmpty())
        when {
            state.topics.isEmpty() && state.error != null ->
                this.state.showError(state.error, R.string.duas_offline_message, viewModel::load)
            isSearching && state.results.isEmpty() ->
                this.state.showEmpty(R.drawable.ic_search, R.string.search_empty_title, R.string.duas_search_empty)
            else -> this.state.root.gone()
        }
    }
}
