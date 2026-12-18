package com.jhw.noorquran.presentation.names

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityNameDetailBinding
import com.jhw.noorquran.databinding.ItemNamePageBinding
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.view_models.NamesUiState
import com.jhw.noorquran.domain.view_models.NamesViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.shareTextOf
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One name on the Fajr sky; a swipe goes on to the next, from 1 to 99. */
class NameDetailActivity : BaseActivity<ActivityNameDetailBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNameDetailBinding = ActivityNameDetailBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val viewModel: NamesViewModel by viewModel()
    private val adapter = PageAdapter()
    private var hasStarted = false

    /** The name shown when the process was killed: it opens there again. */
    private var restoredNumber: Int? = null

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        restoredNumber = savedInstanceState?.getInt(KEY_NUMBER)
        super.onCreate(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: android.os.Bundle) {
        super.onSaveInstanceState(outState)
        viewModel.state.value.names.getOrNull(binding.pager.currentItem)?.let { outState.putInt(KEY_NUMBER, it.number) }
    }

    override fun setupViews(): Unit = with(binding) {
        sky.keepClearOf(column)
        header.setUp(R.string.names_title, ::finish)
        val white = ColorStateList.valueOf(getColor(R.color.on_brand))
        ImageViewCompat.setImageTintList(header.backButton.root, white)
        ImageViewCompat.setImageTintList(header.headerIconFirst, white)
        ImageViewCompat.setImageTintList(header.headerIconSecond, white)
        header.headerTitle.setTextColor(getColor(R.color.on_brand))
        bottomBar.applyNavigationBarBottomPadding()
        pager.adapter = adapter
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = showHeader(viewModel.state.value)
        })
        previous.onClick(0) { pager.currentItem = pager.currentItem - 1 }
        next.onClick(0) { pager.currentItem = pager.currentItem + 1 }
        listOf(previous, next).forEach { it.expandTouchTarget() }
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: NamesUiState) = with(binding) {
        adapter.items = state.names
        if (!hasStarted && state.names.isNotEmpty()) {
            hasStarted = true
            val number = restoredNumber ?: intent.getIntExtra(KEY_NUMBER, 1)
            pager.setCurrentItem(state.names.indexOfFirst { it.number == number }.coerceAtLeast(0), false)
        }
        loading.root.showSpinner(state.isLoading && state.names.isEmpty())
        if (state.names.isEmpty() && state.error != null) {
            this.state.showError(state.error, R.string.names_offline_message, viewModel::load)
        } else {
            this.state.root.gone()
        }
        showHeader(state)
    }

    private fun showHeader(state: NamesUiState) = with(binding) {
        val name = state.names.getOrNull(pager.currentItem) ?: return@with
        header.showTitle(getString(R.string.position_of, formatNumber(name.number), formatNumber(state.names.size)))
        previous.isEnabled = pager.currentItem > 0
        next.isEnabled = pager.currentItem < state.names.size - 1
        val isSaved = name.number in state.savedNumbers
        header.headerIconFirst.showHeaderIcon(
            if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            if (isSaved) R.string.action_unsave else R.string.action_save,
        ) { viewModel.toggleSaved(name) }
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_share, R.string.ayah_share) {
            Screens.open(this@NameDetailActivity, Screens.shareCard(this@NameDetailActivity, shareTextOf(name)))
        }
    }

    private class PageAdapter : RecyclerView.Adapter<PageAdapter.Holder>() {
        var items: List<NameOfAllah> = emptyList()
            set(value) {
                if (field == value) return
                field = value
                @Suppress("NotifyDataSetChanged") notifyDataSetChanged()
            }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemNamePageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

        class Holder(private val page: ItemNamePageBinding) : RecyclerView.ViewHolder(page.root) {
            fun bind(name: NameOfAllah) = with(page) {
                pageArabic.text = name.arabic
                pageLatin.text = name.transliteration
                pageEnglish.text = name.english
                pageMeaning.text = name.meaning
            }
        }
    }

    companion object {
        private const val KEY_NUMBER = "number"

        fun intent(context: Context, number: Int): Intent =
            Intent(context, NameDetailActivity::class.java).putExtra(KEY_NUMBER, number)
    }
}
