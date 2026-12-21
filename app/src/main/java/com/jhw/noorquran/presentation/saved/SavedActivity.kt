package com.jhw.noorquran.presentation.saved

import android.view.LayoutInflater
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.snackbar.Snackbar
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivitySavedBinding
import com.jhw.noorquran.databinding.ItemSavedBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.BookmarkType
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.view_models.SavedUiState
import com.jhw.noorquran.domain.view_models.SavedViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.hadithNumber
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showChips
import com.jhw.noorquran.presentation.components.showEmpty
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setLanguage
import com.jhw.noorquran.utils.visibleIf
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Ayahs, duas, hadith and names saved anywhere, newest first. A removal can be undone. */
class SavedActivity : BaseActivity<ActivitySavedBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySavedBinding = ActivitySavedBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: SavedViewModel by viewModel()
    private val screenAds: ScreenAds by inject()
    private val adapter = SavedAdapter(onOpen = ::open, onRemove = ::remove)
    private val filters = listOf(null, BookmarkType.AYAH, BookmarkType.DUA, BookmarkType.HADITH, BookmarkType.NAME)

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_saved, screenAds.back(this@SavedActivity, AdPlace.SAVED))
        adSlotBottom.applyNavigationBarBottomPadding()
        screenAds.slot(this@SavedActivity, this@SavedActivity, adSlotBottom, AdPlace.SAVED)
        list.applyNavigationBarBottomPadding()
        list.itemAnimator = null
        list.adapter = adapter
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: SavedUiState) = with(binding) {
        val all = state.all ?: return@with
        header.showSubtitle(resources.getQuantityString(R.plurals.saved_count, all.size, formatNumber(all.size)))
        val labels = filters.map { type ->
            getString(R.string.chip_count, getString(type.filterLabel), formatNumber(state.count(type)))
        }
        chips.showChips(labels, filters.indexOf(state.filter)) { viewModel.show(filters[it]) }
        adapter.surahs = state.surahs
        adapter.items = state.shown
        list.visibleIf(state.shown.isNotEmpty())
        if (state.shown.isNotEmpty()) this.state.root.gone() else {
            val (title, message) = when (state.filter) {
                null -> R.string.saved_empty_title to R.string.saved_empty_message
                BookmarkType.AYAH -> R.string.saved_empty_ayahs to R.string.saved_empty_ayahs_message
                BookmarkType.DUA -> R.string.saved_empty_duas to R.string.saved_empty_duas_message
                BookmarkType.HADITH -> R.string.saved_empty_hadith to R.string.saved_empty_hadith_message
                BookmarkType.NAME -> R.string.saved_empty_names to R.string.saved_empty_names_message
            }
            this.state.showEmpty(R.drawable.ic_bookmark, title, message)
        }
    }

    private fun open(bookmark: Bookmark) {
        val screen = when (bookmark.type) {
            BookmarkType.AYAH -> AyahId.of(bookmark.refId)?.let { Screens.reader(this, it) }
            BookmarkType.DUA -> bookmark.refId.toIntOrNull()?.let { Screens.dua(this, it) }
            BookmarkType.HADITH -> Screens.hadith(this, Hadith.collectionOf(bookmark.refId), Hadith.numberOf(bookmark.refId))
            BookmarkType.NAME -> bookmark.refId.toIntOrNull()?.let { Screens.name(this, it) }
        }
        screen?.let { startActivity(it) }
    }

    private fun remove(bookmark: Bookmark) {
        viewModel.remove(bookmark)
        Snackbar.make(binding.root, R.string.saved_removed, Snackbar.LENGTH_LONG)
            .setAction(R.string.action_undo) { viewModel.undo(bookmark) }
            .setActionTextColor(getColor(R.color.accent))
            .show()
    }

    private class SavedAdapter(
        private val onOpen: (Bookmark) -> Unit,
        private val onRemove: (Bookmark) -> Unit,
    ) : RowAdapter<Bookmark, ItemSavedBinding>(ItemSavedBinding::inflate) {

        var surahs: Map<Int, Surah> = emptyMap()

        override fun ItemSavedBinding.bind(item: Bookmark, index: Int) {
            val context = root.context
            root.showAsCardRow(index, itemCount)
            savedKind.setText(item.type.kindLabel)
            savedTitle.text = when (item.type) {
                BookmarkType.AYAH -> AyahId.of(item.refId)?.let { id ->
                    surahs[id.surah]?.let { context.ayahReference(it, id.ayah) }
                } ?: "${item.title} ${item.refId}"
                BookmarkType.HADITH -> context.getString(
                    R.string.hadith_reference, item.title, context.hadithNumber(Hadith.numberOf(item.refId)),
                )
                else -> item.title
            }
            // A surah's name is in the app's language; the other titles come from the API in English.
            val isEnglishTitle = item.type != BookmarkType.AYAH
            savedTitle.textDirection = if (isEnglishTitle) View.TEXT_DIRECTION_LTR else View.TEXT_DIRECTION_LOCALE
            savedTitle.textAlignment = if (isEnglishTitle) View.TEXT_ALIGNMENT_TEXT_START else View.TEXT_ALIGNMENT_VIEW_START
            savedTitle.typeface = ResourcesCompat.getFont(context, if (isEnglishTitle) R.font.manrope_bold else R.font.ui_bold)
            // An ayah is always whole; the others are cut after a few lines.
            val isAyah = item.type == BookmarkType.AYAH
            savedArabic.typeface = ResourcesCompat.getFont(
                context, if (isAyah) R.font.amiri_quran else R.font.amiri_regular,
            )
            savedArabic.maxLines = if (isAyah) Int.MAX_VALUE else 3
            savedArabic.ellipsize = if (isAyah) null else android.text.TextUtils.TruncateAt.END
            savedArabic.visibleIf(item.arabic.isNotBlank())
            savedArabic.text = item.arabic
            savedText.visibleIf(item.text.isNotBlank())
            savedText.text = item.text
            savedText.setLanguage(languageOf(item.text, context.resources.configuration.locales[0].language))
            root.onClick { onOpen(item) }
            savedRemove.onClick(0) { onRemove(item) }
        }
    }

    private companion object {
        /** A saved text is English, or an ayah's translation: in Arabic letters, Urdu unless the app is in Arabic. */
        fun languageOf(text: String, appLanguage: String): String = when {
            text.none { Character.UnicodeBlock.of(it) == Character.UnicodeBlock.ARABIC } -> "en"
            appLanguage == "ar" -> "ar"
            else -> "ur"
        }

        val BookmarkType?.filterLabel: Int
            get() = when (this) {
                null -> R.string.saved_all
                BookmarkType.AYAH -> R.string.saved_ayahs
                BookmarkType.DUA -> R.string.saved_duas
                BookmarkType.HADITH -> R.string.saved_hadith
                BookmarkType.NAME -> R.string.saved_names
            }

        val BookmarkType.kindLabel: Int
            get() = when (this) {
                BookmarkType.AYAH -> R.string.saved_kind_ayah
                BookmarkType.DUA -> R.string.saved_kind_dua
                BookmarkType.HADITH -> R.string.saved_kind_hadith
                BookmarkType.NAME -> R.string.saved_kind_name
            }
    }
}
