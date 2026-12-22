package com.jhw.noorquran.presentation.names

import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityNamesBinding
import com.jhw.noorquran.databinding.ItemNameBinding
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.view_models.NamesUiState
import com.jhw.noorquran.domain.view_models.NamesViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The 99 names in a grid, searched on the phone. */
class NamesActivity : BaseActivity<ActivityNamesBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNamesBinding = ActivityNamesBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: NamesViewModel by viewModel()
    private val adapter = NameAdapter { Screens.open(this, Screens.name(this, it.number)) }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.names_title, ::finish)
        searchField.search.setHint(R.string.names_search_hint)
        searchField.search.doAfterTextChanged { text ->
            searchField.searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
            viewModel.search(text.toString())
        }
        searchField.search.setOnEditorActionListener { view, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) view.hideKeyboard()
            true
        }
        searchField.searchClear.onClick(0) { searchField.search.text?.clear() }
        list.layoutManager = GridLayoutManager(this@NamesActivity, 2)
        list.applyNavigationBarBottomPadding()
        list.adapter = adapter
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) recyclerView.hideKeyboard()
            }
        })
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: NamesUiState) = with(binding) {
        adapter.items = state.shown
        loading.root.showSpinner(state.isLoading && state.names.isEmpty())
        when {
            state.names.isEmpty() && state.error != null ->
                this.state.showError(state.error, R.string.names_offline_message, viewModel::load)
            state.names.isNotEmpty() && state.shown.isEmpty() ->
                this.state.showEmpty(R.drawable.ic_search, R.string.search_empty_title, R.string.names_search_empty)
            else -> this.state.root.gone()
        }
    }

    private class NameAdapter(private val onClick: (NameOfAllah) -> Unit) :
        RowAdapter<NameOfAllah, ItemNameBinding>(ItemNameBinding::inflate) {

        override fun ItemNameBinding.bind(item: NameOfAllah, index: Int) {
            nameNumber.text = root.context.formatNumber(item.number)
            nameArabic.text = item.arabic
            nameLatin.text = item.transliteration
            nameMeaning.text = item.english
            root.onClick(button = "name_item") { onClick(item) }
        }
    }
}
