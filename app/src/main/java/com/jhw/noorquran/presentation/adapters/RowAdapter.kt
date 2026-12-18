package com.jhw.noorquran.presentation.adapters

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding

/**
 * A list of one kind of row. New [items] are bound again altogether, because a row's corners follow its
 * place in the list. The scroll position waits for the first items.
 */
abstract class RowAdapter<T, VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup, Boolean) -> VB,
) : RecyclerView.Adapter<RowAdapter.Holder<VB>>() {

    init {
        stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
    }

    private var shown: List<T> = emptyList()

    var items: List<T>
        get() = shown
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (shown == value) return
            shown = value
            notifyDataSetChanged()
        }

    /** The same rows with a few of them changed, without a flicker of the others. */
    protected fun replace(rows: List<T>, idOf: (T) -> Any) {
        val old = items
        if (old.size != rows.size || old.indices.any { idOf(old[it]) != idOf(rows[it]) }) {
            items = rows
            return
        }
        shown = rows
        rows.indices.filter { old[it] != rows[it] }.forEach { notifyItemChanged(it, CHANGED) }
    }

    abstract fun VB.bind(item: T, index: Int)

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder<VB>, position: Int) {
        holder.binding.bind(items[position], position)
    }

    class Holder<VB : ViewBinding>(val binding: VB) : RecyclerView.ViewHolder(binding.root)

    private companion object {
        /** With a payload the row keeps its holder. */
        const val CHANGED = "changed"
    }
}
