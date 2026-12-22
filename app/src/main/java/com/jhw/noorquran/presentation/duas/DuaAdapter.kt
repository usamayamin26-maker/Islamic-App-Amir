package com.jhw.noorquran.presentation.duas

import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemDuaBinding
import com.jhw.noorquran.databinding.ItemDuaTopicBinding
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.presentation.components.topicName
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/** A dua in a list: a note on its source is marked here already, and how often it is said. */
class DuaAdapter(private val onClick: (Dua) -> Unit) : RowAdapter<Dua, ItemDuaBinding>(ItemDuaBinding::inflate) {

    override fun ItemDuaBinding.bind(item: Dua, index: Int) {
        val context = root.context
        root.showAsCardRow(index, itemCount)
        duaNumber.text = context.formatNumber(index + 1)
        duaTitle.text = item.title
        duaMeaning.text = item.translation
        val hasNote = !item.authenticityNote.isNullOrBlank()
        duaRepeat.visibleIf(item.repeat > 1)
        duaRepeat.text = context.resources.getQuantityString(R.plurals.dua_times, item.repeat, context.formatNumber(item.repeat))
        duaNoteMark.visibleIf(hasNote)
        duaMarks.visibleIf(hasNote || item.repeat > 1)
        root.contentDescription = listOfNotNull(
            item.title, item.translation, if (hasNote) context.getString(R.string.dua_note_mark) else null,
        ).joinToString(". ")
        root.onClick(button = "dua_item") { onClick(item) }
    }
}

class TopicAdapter(private val onClick: (DuaCategory) -> Unit) :
    RowAdapter<DuaCategory, ItemDuaTopicBinding>(ItemDuaTopicBinding::inflate) {

    override fun ItemDuaTopicBinding.bind(item: DuaCategory, index: Int) {
        val context = root.context
        topicName.text = context.topicName(item)
        topicCount.text = context.resources.getQuantityString(R.plurals.dua_count, item.count, context.formatNumber(item.count))
        root.onClick(button = "topic_item") { onClick(item) }
    }
}
