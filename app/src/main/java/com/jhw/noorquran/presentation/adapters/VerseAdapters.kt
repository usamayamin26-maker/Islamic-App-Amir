package com.jhw.noorquran.presentation.adapters

import com.jhw.noorquran.R
import com.jhw.noorquran.presentation.components.hadithNumber
import com.jhw.noorquran.databinding.ItemVerseBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Bookmark
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.QuranSearchResult
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.highlight
import com.jhw.noorquran.presentation.components.highlightSnippet
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setLanguage
import com.jhw.noorquran.utils.visibleIf

/** The saved ayahs of the Quran tab: the ayah and where it is from. */
class SavedAyahAdapter(private val onClick: (AyahId) -> Unit) :
    RowAdapter<Bookmark, ItemVerseBinding>(ItemVerseBinding::inflate) {

    var names: Map<Int, Surah> = emptyMap()

    override fun ItemVerseBinding.bind(item: Bookmark, index: Int) {
        val id = AyahId.of(item.refId) ?: return
        root.showAsCardRow(index, itemCount)
        verseNumber.text = root.context.formatNumber(id.ayah)
        verseTitle.text = names[id.surah]?.let { root.context.ayahReference(it, id.ayah) } ?: item.title
        verseArabic.text = item.arabic
        verseText.gone()
        root.onClick(button = "verse_item") { onClick(id) }
    }
}

/** An ayah, with what was searched for marked where it was found. */
class QuranResultAdapter(private val onClick: (AyahId) -> Unit) :
    RowAdapter<QuranSearchResult, ItemVerseBinding>(ItemVerseBinding::inflate) {

    var query = ""
    var translationLanguage = "en"
    var names: Map<Int, Surah> = emptyMap()

    override fun ItemVerseBinding.bind(item: QuranSearchResult, index: Int) {
        val context = root.context
        val isSound = item.matchedIn == QuranSearchResult.IN_TRANSLITERATION
        val isArabic = item.matchedIn == QuranSearchResult.IN_ARABIC
        root.showAsCardRow(index, itemCount)
        verseNumber.text = context.formatNumber(item.ayah)
        verseTitle.text = names[item.surah]?.let { context.ayahReference(it, item.ayah) }
            ?: context.getString(R.string.ayah_reference, item.surahName, context.formatNumber(item.surah), context.formatNumber(item.ayah))
        verseArabic.visibleIf(isArabic)
        if (isArabic) verseArabic.text = context.highlight(item.arabic, query)
        val text = (if (isSound) item.transliteration else item.translation).orEmpty()
        verseText.visibleIf(text.isNotEmpty())
        verseText.setLanguage(if (isSound) "en" else translationLanguage)
        verseText.text = context.highlightSnippet(text, query)
        root.onClick(button = "verse_item") { onClick(AyahId(item.surah, item.ayah)) }
    }
}

class HadithResultAdapter(private val onClick: (Hadith) -> Unit) :
    RowAdapter<Hadith, ItemVerseBinding>(ItemVerseBinding::inflate) {

    var query = ""

    override fun ItemVerseBinding.bind(item: Hadith, index: Int) {
        root.showAsCardRow(index, itemCount)
        verseNumber.text = root.context.hadithNumber(item.number)
        verseTitle.text = item.collectionName
        verseArabic.gone()
        verseText.setLanguage("en")
        verseText.text = root.context.highlightSnippet(item.english, query)
        root.onClick(button = "hadith_item") { onClick(item) }
    }
}
