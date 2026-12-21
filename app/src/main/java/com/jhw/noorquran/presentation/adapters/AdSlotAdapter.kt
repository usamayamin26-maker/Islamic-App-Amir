package com.jhw.noorquran.presentation.adapters

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** One row of a list that holds the screen's mid ad slot. The view is the screen's, so its ad can be filled in at any time. */
class AdSlotAdapter(private val view: View) : RecyclerView.Adapter<AdSlotAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view)

    override fun getItemCount(): Int = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(view).apply { setIsRecyclable(false) }

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
