package com.jhw.noorquran.presentation.hadith

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityHadithListBinding
import com.jhw.noorquran.domain.view_models.HadithListEvent
import com.jhw.noorquran.domain.view_models.HadithListUiState
import com.jhw.noorquran.domain.view_models.HadithListViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.hadithNumber
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * One collection, from where it was left. Pages come before an end is reached, in both directions; one that does
 * not come leaves a row with "Try again".
 */
class HadithListActivity : BaseActivity<ActivityHadithListBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityHadithListBinding = ActivityHadithListBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: HadithListViewModel by viewModel()
    private val top = EdgeAdapter { viewModel.loadAbove() }
    private val rows = HadithAdapter { Screens.open(this, Screens.hadith(this, it.collection, it.number)) }
    private val bottom = EdgeAdapter { viewModel.loadBelow() }
    private val layoutManager by lazy { binding.list.layoutManager as LinearLayoutManager }

    /** A place to show once its row is in the list. */
    private var pendingScroll: Int? = null

    /** The place of the first row the list shows now: the list changes a moment after the state. */
    private var shownFirst = 0

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_hadith, ::finish)
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_search, R.string.hadith_search) {
            Screens.open(this@HadithListActivity, Screens.hadithSearch(this@HadithListActivity, viewModel.key, viewModel.state.value.collection?.name))
        }
        englishNote.visibleIf(isEnglishOnlyNoteNeeded())
        list.applyNavigationBarBottomPadding()
        list.itemAnimator = null
        list.adapter = ConcatAdapter(top, rows, bottom)
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = reportScroll()

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) recyclerView.hideKeyboard()
                if (newState == RecyclerView.SCROLL_STATE_IDLE) rememberPlace()
            }
        })
        jumpField.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_GO) jump()
            true
        }
        jumpButton.onClick { jump() }
        jumpButton.expandTouchTarget()
    }

    private fun jump() = with(binding.jumpField) {
        val typed = text.toString()
        if (typed.isBlank()) return@with
        hideKeyboard()
        viewModel.jumpTo(typed)
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.events.collectEvents(::onEvent)
    }

    private fun show(state: HadithListUiState) = with(binding) {
        state.collection?.let { collection ->
            header.showTitle(collection.name, isEnglish = true)
            header.showSubtitle(getString(R.string.hadith_count, formatNumber(collection.total, isGrouped = true)))
        }
        top.edge = state.top.takeIf { state.hasMoreAbove && (it.isLoading || it.error != null) }
        bottom.edge = if (state.hasMoreBelow && state.hadiths.isNotEmpty()) state.bottom else null
        val first = state.firstPosition
        rows.submitList(state.hadiths) {
            shownFirst = first
            scrollIfReady()
        }
        loading.root.showSpinner(state.isLoading)
        jumpRow.visibleIf(state.collection != null)
        if (state.error != null && state.hadiths.isEmpty()) {
            this.state.showError(state.error, R.string.hadith_offline_message, viewModel::retry)
        } else {
            this.state.root.gone()
        }
    }

    private fun onEvent(event: HadithListEvent) {
        when (event) {
            is HadithListEvent.ScrollTo -> {
                pendingScroll = event.position
                scrollIfReady()
            }
            is HadithListEvent.Missing -> toast(
                getString(
                    R.string.hadith_missing, hadithNumber(event.number), viewModel.state.value.collection?.name.orEmpty(),
                ),
                long = true,
            )
            is HadithListEvent.Failed -> toast(
                getString(if (event.error == ApiError.NO_INTERNET) R.string.hadith_jump_offline else R.string.error_message)
            )
        }
    }

    private fun scrollIfReady() {
        val position = pendingScroll ?: return
        val index = position - shownFirst
        if (index !in rows.currentList.indices) return
        pendingScroll = null
        layoutManager.scrollToPositionWithOffset(top.itemCount + index, 0)
    }

    /** The places (from 0) of the first and last hadith on screen. */
    private fun reportScroll() {
        if (rows.currentList.isEmpty() || pendingScroll != null) return
        val first = layoutManager.findFirstVisibleItemPosition() - top.itemCount
        val last = layoutManager.findLastVisibleItemPosition() - top.itemCount
        if (last < 0) return
        viewModel.onScrolled(shownFirst + first.coerceAtLeast(0), shownFirst + last)
    }

    private fun rememberPlace() {
        if (pendingScroll != null || rows.currentList.isEmpty()) return
        val index = layoutManager.findFirstVisibleItemPosition() - top.itemCount
        if (index in rows.currentList.indices) viewModel.rememberPlace(shownFirst + index)
    }

    override fun onPause() {
        rememberPlace()
        super.onPause()
    }

    companion object {
        fun intent(context: Context, collection: String): Intent =
            Intent(context, HadithListActivity::class.java).putExtra(HadithListViewModel.KEY_COLLECTION, collection)
    }
}
