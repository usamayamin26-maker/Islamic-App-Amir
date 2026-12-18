package com.jhw.noorquran.presentation.duas

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityListBinding
import com.jhw.noorquran.domain.view_models.DuaListUiState
import com.jhw.noorquran.domain.view_models.DuaListViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.presentation.components.topicName
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** The duas of one topic. */
class DuaListActivity : BaseActivity<ActivityListBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityListBinding = ActivityListBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: DuaListViewModel by viewModel()
    private val adapter = DuaAdapter { Screens.open(this, Screens.dua(this, it.id)) }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_duas, ::finish)
        englishNote.visibleIf(isEnglishOnlyNoteNeeded())
        list.applyNavigationBarBottomPadding()
        list.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: DuaListUiState) = with(binding) {
        state.topic?.let { topic ->
            header.showTitle(topicName(topic))
            header.showSubtitle(resources.getQuantityString(R.plurals.dua_count, state.duas.size, formatNumber(state.duas.size)))
        }
        adapter.items = state.duas
        loading.root.showSpinner(state.isLoading)
        if (state.error != null && state.duas.isEmpty()) {
            this.state.showError(state.error, R.string.duas_offline_message, viewModel::load)
        } else {
            this.state.root.gone()
        }
    }

    companion object {
        fun intent(context: Context, topic: String): Intent =
            Intent(context, DuaListActivity::class.java).putExtra(DuaListViewModel.KEY_TOPIC, topic)
    }
}
