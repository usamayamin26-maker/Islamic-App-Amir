package com.jhw.noorquran.presentation.quran

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.FragmentQuranBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.view_models.QuranSegment
import com.jhw.noorquran.domain.view_models.QuranUiState
import com.jhw.noorquran.domain.view_models.QuranViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.JuzAdapter
import com.jhw.noorquran.presentation.adapters.SavedAyahAdapter
import com.jhw.noorquran.presentation.adapters.SurahAdapter
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The 114 surahs, the 30 juz and the saved ayahs. */
class QuranFragment : BaseFragment<FragmentQuranBinding>(), SkyTab {

    /** The header is dark and stays. */
    override val isSkyGone: Boolean = false

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentQuranBinding = FragmentQuranBinding::inflate

    private val viewModel: QuranViewModel by viewModel()

    private val surahAdapter = SurahAdapter { open(AyahId(it.number, 1)) }
    private val juzAdapter = JuzAdapter { Screens.open(requireContext(), Screens.juz(requireContext(), it.juz)) }
    private val savedAdapter = SavedAyahAdapter(::open)

    private fun open(id: AyahId) = Screens.open(requireContext(), Screens.reader(requireContext(), id))

    override fun setupViews(): Unit = with(binding) {
        header.root.applyStatusBarTopMargin()
        header.tabTitle.setText(R.string.nav_quran)
        header.tabAction.showHeaderIcon(R.drawable.ic_search, R.string.quran_search_ayahs) {
            Screens.open(requireContext(), Screens.search(requireContext()))
        }
        segments.setUp(R.string.quran_surah, R.string.quran_juz, R.string.quran_saved) {
            segments.hideKeyboard()
            viewModel.select(QuranSegment.entries[it])
        }
        surahs.adapter = surahAdapter
        juzs.adapter = juzAdapter
        saved.adapter = savedAdapter
        with(searchField) {
            search.setHint(R.string.quran_search_hint)
            search.doAfterTextChanged { text ->
                searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
                viewModel.filter(text.toString())
                // What fits begins at the top. An empty text is also what a recreated screen starts with.
                if (!text.isNullOrEmpty()) surahs.scrollToPosition(0)
            }
            search.setOnEditorActionListener { view, _, _ ->
                view.hideKeyboard()
                true
            }
            searchClear.onClick(0) { search.text?.clear() }
        }
        surahs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) recyclerView.hideKeyboard()
            }
        })
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: QuranUiState) = with(binding) {
        segments.selected = state.segment.ordinal
        surahAdapter.items = state.surahs
        juzAdapter.items = state.juzs
        savedAdapter.names = state.names
        savedAdapter.items = state.saved.orEmpty()
        val hasError = state.error != null && state.segment != QuranSegment.SAVED
        searchField.root.visibleIf(state.segment == QuranSegment.SURAH)
        surahs.visibleIf(state.segment == QuranSegment.SURAH && !hasError)
        juzs.visibleIf(state.segment == QuranSegment.JUZ && !hasError)
        saved.visibleIf(state.segment == QuranSegment.SAVED)
        loading.root.showSpinner(state.isLoading && state.segment != QuranSegment.SAVED)
        val isEmpty = when (state.segment) {
            QuranSegment.SURAH -> !state.isLoading && state.surahs.isEmpty()
            QuranSegment.JUZ -> false
            QuranSegment.SAVED -> state.saved?.isEmpty() == true
        }
        when {
            hasError -> this.state.showError(requireNotNull(state.error), R.string.quran_offline_message, viewModel::load)
            !isEmpty -> this.state.root.gone()
            state.segment == QuranSegment.SAVED -> this.state.showEmpty(
                R.drawable.ic_bookmark, R.string.quran_nothing_saved_title, R.string.quran_nothing_saved_message
            )
            else -> this.state.showEmpty(R.drawable.ic_search, R.string.quran_no_surah_title, R.string.quran_no_surah_message)
        }
    }
}
