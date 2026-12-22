package com.jhw.noorquran.presentation.adapters

import com.jhw.noorquran.databinding.ItemSurahBinding
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.presentation.components.isArabicScript
import com.jhw.noorquran.presentation.components.surahDetails
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

class SurahAdapter(private val onClick: (Surah) -> Unit) :
    RowAdapter<Surah, ItemSurahBinding>(ItemSurahBinding::inflate) {

    override fun ItemSurahBinding.bind(item: Surah, index: Int) {
        val context = root.context
        root.showAsCardRow(index, itemCount)
        surahNumber.text = context.formatNumber(item.number)
        surahTitle.text = context.surahName(item)
        surahSubtitle.text = context.surahDetails(item)
        surahArabic.text = item.nameArabic
        // There the title already is the Arabic name.
        surahArabic.visibleIf(!context.isArabicScript())
        root.onClick(button = "surah_item") { onClick(item) }
    }
}
