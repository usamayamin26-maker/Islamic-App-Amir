package com.jhw.noorquran.presentation.hadith

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ItemHadithBinding
import com.jhw.noorquran.databinding.ItemPageEdgeBinding
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.view_models.PageEdge
import com.jhw.noorquran.presentation.components.hadithNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/**
 * The hadith that are loaded. A page put above the others keeps the rows on screen where they are: DiffUtil
 * sees it as rows inserted, not as a new list.
 */
class HadithAdapter(private val onClick: (Hadith) -> Unit) : ListAdapter<Hadith, HadithAdapter.Holder>(SAME) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemHadithBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(getItem(position))

    inner class Holder(private val row: ItemHadithBinding) : RecyclerView.ViewHolder(row.root) {
        fun bind(hadith: Hadith) = with(row) {
            val context = root.context
            hadithNumber.text = context.hadithNumber(hadith.number)
            // Arabic only where the English is empty: never a blank row.
            val text = hadith.english.ifBlank { hadith.arabic }
            hadithText.text = text
            hadithText.textDirection = if (hadith.english.isBlank()) android.view.View.TEXT_DIRECTION_RTL else android.view.View.TEXT_DIRECTION_LTR
            hadithGrade.visibleIf(hadith.grade != null)
            hadithGrade.text = hadith.grade?.let { context.getString(R.string.hadith_grade, it) }
            root.onClick(button = "hadith_item") { onClick(hadith) }
        }
    }

    private companion object {
        val SAME = object : DiffUtil.ItemCallback<Hadith>() {
            override fun areItemsTheSame(old: Hadith, new: Hadith) = old.id == new.id
            override fun areContentsTheSame(old: Hadith, new: Hadith) = old == new
        }
    }
}

/** One row at an end of the list while a page is coming there, or with "Try again" when it did not come. */
class EdgeAdapter(private val onRetry: () -> Unit) : RecyclerView.Adapter<EdgeAdapter.Holder>() {

    var edge: PageEdge? = null
        set(value) {
            val old = field
            field = value
            when {
                old == null && value != null -> notifyItemInserted(0)
                old != null && value == null -> notifyItemRemoved(0)
                old != value -> notifyItemChanged(0)
            }
        }

    override fun getItemCount() = if (edge == null) 0 else 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemPageEdgeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(edge ?: PageEdge(isLoading = true))

    inner class Holder(private val row: ItemPageEdgeBinding) : RecyclerView.ViewHolder(row.root) {
        fun bind(edge: PageEdge) = with(row) {
            val error = edge.error
            edgeProgress.visibleIf(error == null)
            edgeError.visibleIf(error != null)
            edgeMessage.setText(if (error == ApiError.NO_INTERNET) R.string.hadith_page_offline else R.string.hadith_page_failed)
            edgeRetry.onClick { onRetry() }
        }
    }
}
