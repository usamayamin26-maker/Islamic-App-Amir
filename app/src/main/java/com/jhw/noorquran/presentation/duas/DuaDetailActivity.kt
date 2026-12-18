package com.jhw.noorquran.presentation.duas

import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityDuaDetailBinding
import com.jhw.noorquran.databinding.ItemDuaPageBinding
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.view_models.DuaDetailUiState
import com.jhw.noorquran.domain.view_models.DuaDetailViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.duaCopyText
import com.jhw.noorquran.presentation.components.duaSource
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.shareTextOf
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.ayahTextSize
import com.jhw.noorquran.utils.copyWithConfirmation
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.shareText
import com.jhw.noorquran.utils.vibrate
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One dua, the others of its topic a swipe away. The Arabic has the reader's size. */
class DuaDetailActivity : BaseActivity<ActivityDuaDetailBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDuaDetailBinding = ActivityDuaDetailBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: DuaDetailViewModel by viewModel()
    private val adapter = PageAdapter()

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_duas, ::finish)
        bottomBar.applyNavigationBarBottomPadding()
        pager.adapter = adapter
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = viewModel.onPageSelected(position)
        })
        previous.onClick(0) { pager.currentItem = pager.currentItem - 1 }
        next.onClick(0) { pager.currentItem = pager.currentItem + 1 }
        listOf(previous, next).forEach { it.expandTouchTarget() }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: DuaDetailUiState) = with(binding) {
        adapter.show(state)
        if (pager.currentItem != state.index && state.duas.isNotEmpty()) pager.setCurrentItem(state.index, false)
        loading.root.showSpinner(state.isLoading)
        if (state.error != null && state.duas.isEmpty()) {
            this.state.showError(state.error, R.string.duas_offline_message, viewModel::load)
        } else {
            this.state.root.gone()
        }
        bottomBar.visibleIf(state.duas.size > 1)
        previous.isEnabled = state.index > 0
        next.isEnabled = state.index < state.duas.size - 1
        val dua = state.dua ?: return@with
        header.showTitle(dua.title, isEnglish = true)
        header.showSubtitle(
            if (state.duas.size > 1) getString(R.string.position_of, formatNumber(state.index + 1), formatNumber(state.duas.size)) else ""
        )
        val isSaved = dua.id in state.savedIds
        header.headerIconFirst.showHeaderIcon(
            if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            if (isSaved) R.string.action_unsave else R.string.action_save,
        ) { viewModel.toggleSaved(dua) }
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_share, R.string.ayah_share) {
            Screens.open(this@DuaDetailActivity, Screens.shareCard(this@DuaDetailActivity, shareTextOf(dua)))
        }
    }

    /** One more time said: a short tap of the motor, a longer one at the number asked for. */
    private fun count(dua: Dua) {
        val count = viewModel.count(dua)
        if (viewModel.isVibrating) vibrate(if (count == dua.repeat) TARGET_VIBRATION_MS else COUNT_VIBRATION_MS)
    }

    private inner class PageAdapter : RecyclerView.Adapter<PageAdapter.Holder>() {
        private var state = DuaDetailUiState()

        fun show(new: DuaDetailUiState) {
            val old = state
            state = new
            if (old.duas != new.duas) {
                @Suppress("NotifyDataSetChanged") notifyDataSetChanged()
            } else if (old.counts != new.counts) {
                new.duas.forEachIndexed { index, dua ->
                    if (old.counts[dua.id] != new.counts[dua.id]) notifyItemChanged(index, COUNT)
                }
            }
        }

        override fun getItemCount() = state.duas.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemDuaPageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(state.duas[position])

        override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
            if (COUNT in payloads) holder.showCount(state.duas[position]) else onBindViewHolder(holder, position)
        }

        inner class Holder(private val page: ItemDuaPageBinding) : RecyclerView.ViewHolder(page.root) {
            fun bind(dua: Dua) = with(page) {
                val context = root.context
                val note = dua.authenticityNote?.takeIf { it.isNotBlank() }
                noteBox.visibleIf(note != null)
                noteText.text = note
                duaArabic.text = dua.arabic
                duaArabic.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.ayahTextSize(viewModel.arabicSize))
                duaTransliteration.text = dua.transliteration
                duaTransliteration.visibleIf(dua.transliteration.isNotBlank())
                duaMeaning.text = dua.translation
                duaSource.text = context.duaSource(dua)
                englishNote.visibleIf(context.isEnglishOnlyNoteNeeded())
                counterBox.visibleIf(dua.repeat > 1)
                counter.onClick(0) { count(dua) }
                counterReset.onClick { viewModel.resetCount(dua) }
                copy.onClick { context.copyWithConfirmation(context.duaCopyText(dua), context.getString(R.string.copied)) }
                shareText.onClick { context.shareText(context.duaCopyText(dua), context.getString(R.string.action_share)) }
                showCount(dua)
            }

            fun showCount(dua: Dua) = with(page) {
                val context = root.context
                val count = state.counts[dua.id] ?: 0
                counter.text = context.getString(R.string.count_of, context.formatNumber(count), context.formatNumber(dua.repeat))
                counter.contentDescription = context.getString(
                    R.string.dua_counter_description, context.formatNumber(count), context.formatNumber(dua.repeat),
                )
                counterReset.visibility = if (count > 0) android.view.View.VISIBLE else android.view.View.INVISIBLE
            }
        }
    }

    companion object {
        private const val COUNT = "count"
        private const val COUNT_VIBRATION_MS = 25L
        private const val TARGET_VIBRATION_MS = 250L

        fun intent(context: Context, id: Int): Intent =
            Intent(context, DuaDetailActivity::class.java).putExtra(DuaDetailViewModel.KEY_DUA, id)
    }
}
