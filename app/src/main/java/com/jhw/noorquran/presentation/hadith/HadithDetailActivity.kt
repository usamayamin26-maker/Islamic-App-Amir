package com.jhw.noorquran.presentation.hadith

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityHadithDetailBinding
import com.jhw.noorquran.domain.view_models.HadithDetailUiState
import com.jhw.noorquran.domain.view_models.HadithDetailViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.hadithCopyText
import com.jhw.noorquran.presentation.components.hadithNumber
import com.jhw.noorquran.presentation.components.hadithReference
import com.jhw.noorquran.presentation.components.isEnglishOnlyNoteNeeded
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.shareTextOf
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.showTitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.copyWithConfirmation
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.shareText
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * One hadith: Arabic, English, number, and its grade only as the API gives it, letter for letter. Without one,
 * no grade is shown at all.
 */
class HadithDetailActivity : BaseActivity<ActivityHadithDetailBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityHadithDetailBinding = ActivityHadithDetailBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: HadithDetailViewModel by viewModel()
    private var shownId: String? = null

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_hadith, ::finish)
        bottomBar.applyNavigationBarBottomPadding()
        englishNote.visibleIf(isEnglishOnlyNoteNeeded())
        previous.onClick(0) { viewModel.previous() }
        next.onClick(0) { viewModel.next() }
        listOf(previous, next).forEach { it.expandTouchTarget() }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.failures.collectEvents { error ->
            toast(getString(if (error == ApiError.NO_INTERNET) R.string.hadith_page_offline else R.string.error_message))
        }
    }

    private fun show(state: HadithDetailUiState) = with(binding) {
        loading.root.showSpinner(state.isLoading)
        val hadith = state.hadith
        if (hadith == null) {
            content.gone()
            bottomBar.gone()
            when {
                state.error == ApiError.NOT_FOUND ->
                    this.state.showEmpty(R.drawable.ic_hadith, R.string.hadith_not_found_title, R.string.hadith_not_found_message)
                state.error != null -> this.state.showError(state.error, R.string.hadith_offline_message, viewModel::load)
            }
            return@with
        }
        this.state.root.gone()
        content.visibleIf(true)
        bottomBar.visibleIf(state.total > 1)
        previous.isEnabled = state.hasPrevious && !state.isMoving
        next.isEnabled = state.hasNext && !state.isMoving
        header.showTitle(getString(R.string.hadith_title, hadithNumber(hadith.number)))
        header.showSubtitle(hadith.collectionName, isEnglish = true)
        header.headerIconFirst.showHeaderIcon(
            if (state.isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            if (state.isSaved) R.string.action_unsave else R.string.action_save,
        ) { viewModel.toggleSaved() }
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_share, R.string.ayah_share) {
            Screens.open(this@HadithDetailActivity, Screens.shareCard(this@HadithDetailActivity, shareTextOf(hadith)))
        }
        if (shownId == hadith.id) return@with
        shownId = hadith.id
        // An empty text leaves its block out, and the line between them with it.
        hadithArabic.visibleIf(hadith.arabic.isNotBlank())
        hadithArabic.text = hadith.arabic
        hadithEnglish.visibleIf(hadith.english.isNotBlank())
        hadithEnglish.text = hadith.english
        hadithDivider.visibleIf(hadith.arabic.isNotBlank() && hadith.english.isNotBlank())
        hadithReference.text = hadithReference(hadith)
        hadithGrade.visibleIf(hadith.grade != null)
        hadithGrade.text = hadith.grade?.let { getString(R.string.hadith_grade, it) }
        copy.onClick { copyWithConfirmation(hadithCopyText(hadith), getString(R.string.copied)) }
        shareText.onClick {
            this@HadithDetailActivity.shareText(hadithCopyText(hadith), getString(R.string.action_share))
        }
        scroll.scrollTo(0, 0)
    }

    companion object {
        fun intent(context: Context, collection: String, number: String): Intent =
            Intent(context, HadithDetailActivity::class.java)
                .putExtra(HadithDetailViewModel.KEY_COLLECTION, collection)
                .putExtra(HadithDetailViewModel.KEY_NUMBER, number)
    }
}
