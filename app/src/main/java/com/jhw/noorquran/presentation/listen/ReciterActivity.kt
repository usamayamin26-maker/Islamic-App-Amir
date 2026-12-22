package com.jhw.noorquran.presentation.listen

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityReciterBinding
import com.jhw.noorquran.databinding.ItemReciterBinding
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.view_models.ReciterUiState
import com.jhw.noorquran.domain.view_models.ReciterViewModel
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.reciterDetails
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showInitials
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One reciter for whole surahs, or one for the reader. */
class ReciterActivity : BaseActivity<ActivityReciterBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityReciterBinding = ActivityReciterBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: ReciterViewModel by viewModel()

    /** What is paused stays where it is while this is open. */
    private val connection: PlayerConnection by inject()
    private val adapter = ReciterAdapter { viewModel.choose(it) }

    override fun setupViews(): Unit = with(binding) {
        lifecycle.addObserver(connection)
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(if (viewModel.isForAyahs) R.string.reciters_ayah_title else R.string.reciters_title, ::finish)
        list.applyNavigationBarBottomPadding()
        list.itemAnimator = null
        list.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: ReciterUiState) = with(binding) {
        adapter.show(state.reciters.map { it to (it.id == state.selected) })
        loading.root.showSpinner(state.isLoading)
        if (state.error == null) this.state.root.gone() else {
            this.state.showError(state.error, R.string.listen_offline_message, viewModel::load)
        }
    }

    private class ReciterAdapter(private val onChoose: (Reciter) -> Unit) :
        RowAdapter<Pair<Reciter, Boolean>, ItemReciterBinding>(ItemReciterBinding::inflate) {

        fun show(rows: List<Pair<Reciter, Boolean>>) = replace(rows) { it.first.id }

        override fun ItemReciterBinding.bind(item: Pair<Reciter, Boolean>, index: Int) {
            val (reciter, isSelected) = item
            root.showAsCardRow(index, itemCount)
            root.isSelected = isSelected
            reciterInitials.showInitials(reciter)
            reciterName.text = root.context.reciterName(reciter)
            reciterStyle.text = root.context.reciterDetails(reciter)
            reciterCheck.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
            root.onClick(0, button = "reciter_item") { onChoose(reciter) }
        }
    }

    companion object {
        fun intent(context: Context, isForAyahs: Boolean): Intent = Intent(context, ReciterActivity::class.java)
            .putExtra(ReciterViewModel.KEY_AYAHS, isForAyahs)
    }
}
