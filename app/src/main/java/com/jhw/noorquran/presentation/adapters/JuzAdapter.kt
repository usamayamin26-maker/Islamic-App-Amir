package com.jhw.noorquran.presentation.adapters

import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemSurahBinding
import com.jhw.noorquran.domain.view_models.JuzRow
import com.jhw.noorquran.presentation.components.ayahCount
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick

class JuzAdapter(private val onClick: (JuzRow) -> Unit) :
    RowAdapter<JuzRow, ItemSurahBinding>(ItemSurahBinding::inflate) {

    override fun ItemSurahBinding.bind(item: JuzRow, index: Int) {
        val context = root.context
        val number = context.formatNumber(item.juz)
        root.showAsCardRow(index, itemCount)
        surahNumber.text = number
        surahTitle.text = context.getString(R.string.juz_title, number)
        surahSubtitle.text = context.getString(
            R.string.details_two,
            context.getString(R.string.juz_starts, context.ayahReference(item.surah, item.ayah)),
            context.ayahCount(item.ayahs),
        )
        surahArabic.gone()
        root.onClick(button = "juz_item") { onClick(item) }
    }
}
