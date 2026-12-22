package com.jhw.noorquran.presentation.listen

import android.app.Dialog
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.FragmentListenBinding
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.view_models.ListenEvent
import com.jhw.noorquran.domain.view_models.ListenUiState
import com.jhw.noorquran.domain.view_models.ListenViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.AudioSurahAdapter
import com.jhw.noorquran.presentation.adapters.AudioSurahRow
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.formatSize
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showInitials
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.onKeyboardChanged
import com.jhw.noorquran.utils.visibleIf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Whole surahs by the chosen reciter. */
class ListenFragment : BaseFragment<FragmentListenBinding>(), SkyTab {

    /** The header is dark and stays. */
    override val isSkyGone: Boolean = false

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentListenBinding = FragmentListenBinding::inflate

    private val viewModel: ListenViewModel by viewModel()
    private val player: AudioPlayer by inject()
    private val adapter by lazy { AudioSurahAdapter(viewModel::onSurahClicked, ::onDownloadIcon) }
    private var dialog: Dialog? = null
    private var isTyping = false

    override fun onStart() {
        super.onStart()
        viewModel.refresh()
    }

    override fun setupViews(): Unit = with(binding) {
        header.root.applyStatusBarTopMargin()
        root.onKeyboardChanged { height ->
            isTyping = height > 0
            reciterCard.visibleIf(!isTyping && viewModel.state.value.reciter != null)
        }
        header.tabTitle.setText(R.string.nav_listen)
        header.tabAction.showHeaderIcon(R.drawable.ic_download, R.string.downloads_title) {
            Screens.open(requireContext(), Screens.downloads(requireContext()))
        }
        reciterCard.onClick { Screens.open(requireContext(), Screens.reciters(requireContext(), isForAyahs = false)) }
        surahs.adapter = adapter
        surahs.itemAnimator = null
        with(searchField) {
            search.setHint(R.string.quran_search_hint)
            search.doAfterTextChanged { text ->
                searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
                viewModel.filter(text.toString())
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

    private data class Playing(val surah: Int, val reciterId: Int, val isPlaying: Boolean)

    override fun observeState() {
        val playing = player.state.map { state ->
            state.track?.takeIf { it.isWholeSurah }?.let { Playing(it.surah, it.reciterId, state.isPlaying) }
        }.distinctUntilChanged()
        combine(viewModel.state, playing) { state, now -> state to now }
            .stateIn(viewLifecycleOwner.lifecycleScope, SharingStarted.Eagerly, viewModel.state.value to null)
            .collectState { (state, now) -> show(state, now) }
        viewModel.events.collectEvents(::onEvent)
    }

    private fun show(state: ListenUiState, playing: Playing?) = with(binding) {
        val reciter = state.reciter
        reciterCard.visibleIf(!isTyping && reciter != null)
        if (reciter != null) {
            reciterInitials.showInitials(reciter)
            reciterName.text = requireContext().reciterName(reciter)
        }
        adapter.show(
            state.surahs.map { surah ->
                val isCurrent = playing != null && playing.surah == surah.number && playing.reciterId == reciter?.id
                AudioSurahRow(
                    surah = surah,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playing.isPlaying,
                    download = state.downloads[surah.number],
                    isAsking = state.asking == surah.number,
                )
            }
        )
        surahs.visibleIf(state.error == null)
        searchField.root.visibleIf(state.error == null)
        loading.root.showSpinner(state.isLoading)
        when {
            state.error != null -> this.state.showError(state.error, R.string.listen_offline_message, viewModel::load)
            state.isLoading || state.surahs.isNotEmpty() -> this.state.root.gone()
            else -> this.state.showEmpty(R.drawable.ic_search, R.string.quran_no_surah_title, R.string.quran_no_surah_message)
        }
    }

    private fun onDownloadIcon(row: AudioSurahRow) {
        val download = row.download
        when {
            download?.state == DownloadState.COMPLETE -> Screens.open(requireContext(), Screens.downloads(requireContext()))
            download?.isActive == true -> viewModel.cancelDownload(download)
            else -> viewModel.onDownloadClicked(row.surah)
        }
    }

    private fun onEvent(event: ListenEvent) {
        when (event) {
            is ListenEvent.AskDownload -> ask(event)
            is ListenEvent.Failed -> showToast(
                getString(
                    when (event.error) {
                        ApiError.NO_INTERNET -> R.string.offline_title
                        ApiError.NO_SPACE -> R.string.downloads_no_space
                        ApiError.NOT_FOUND -> R.string.audio_error_missing
                        else -> R.string.error_message
                    }
                )
            )
        }
    }

    private fun ask(event: ListenEvent.AskDownload) {
        val context = requireContext()
        val details = getString(
            R.string.downloads_ask_message, context.reciterName(event.reciter), context.formatSize(event.size)
        )
        dialog?.dismiss()
        dialog = AppDialog.show(
            context = context,
            popup = "download_ask",
            title = getString(R.string.downloads_ask_title, context.surahName(event.surah)),
            message = if (event.waitsForWifi) "$details\n\n${getString(R.string.downloads_ask_wifi)}" else details,
            primaryLabel = getString(R.string.action_download),
            secondaryLabel = getString(R.string.action_cancel),
            onPrimary = { viewModel.download(event) },
        )
    }

    override fun onDestroyView() {
        dialog?.dismiss()
        dialog = null
        super.onDestroyView()
    }
}
