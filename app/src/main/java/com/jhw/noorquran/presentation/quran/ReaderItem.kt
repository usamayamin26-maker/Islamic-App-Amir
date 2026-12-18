package com.jhw.noorquran.presentation.quran

import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.view_models.ReaderContent
import com.jhw.noorquran.utils.AyahText

/** What the reader's list is made of, from top to bottom. */
sealed interface ReaderItem {

    /** Above a surah. [showsName] in a juz, where several surahs follow each other. */
    data class Header(val surah: Surah, val bismillah: String?, val showsName: Boolean) : ReaderItem

    /** One ayah, or in the page view several as one flowing text. */
    class Text(val surah: Surah, val ayahs: List<Ayah>, val isPage: Boolean) : ReaderItem {
        val flow: AyahText.Flow = AyahText.flow(ayahs)
        fun contains(id: AyahId) = flow.spans.any { it.id == id }
    }

    data object Footer : ReaderItem

    companion object {
        fun list(content: ReaderContent, isPageView: Boolean): List<ReaderItem> = buildList {
            val isJuz = content.target.juz != null
            content.sections.forEach { section ->
                if (isJuz || section.bismillah != null) add(Header(section.surah, section.bismillah, isJuz))
                val texts = if (isPageView) AyahText.pieces(section.ayahs) else section.ayahs.map(::listOf)
                texts.forEach { add(Text(section.surah, it, isPageView)) }
            }
            add(Footer)
        }
    }
}
