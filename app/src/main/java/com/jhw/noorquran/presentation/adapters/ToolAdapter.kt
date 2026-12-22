package com.jhw.noorquran.presentation.adapters

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.databinding.ItemToolBinding
import com.jhw.noorquran.presentation.components.enter
import com.jhw.noorquran.utils.onClick

/** A tile of More. [screen] answers null while the screen is not built (Screens). */
class Tool(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
    @param:StringRes val hint: Int,
    @param:DrawableRes val ground: Int,
    val screen: (Context) -> Intent,
    /** False for the screens of worship: they open at once. */
    val mayFollowAd: Boolean = false,
)

class ToolAdapter(private val tools: List<Tool>, private val onClick: (Tool) -> Unit) :
    RecyclerView.Adapter<ToolAdapter.Holder>() {

    /** Hints that are not the tool's fixed text, by the tool's title. */
    var hints: Map<Int, String> = emptyMap()
        set(value) {
            if (field == value) return
            field = value
            tools.forEachIndexed { index, tool -> if (tool.title in value) notifyItemChanged(index) }
        }

    /** Each tile comes in once, the first time More is seen. */
    private var entered = 0

    override fun onViewAttachedToWindow(holder: Holder) {
        val position = holder.bindingAdapterPosition
        if (position < entered) return
        entered = position + 1
        holder.itemView.enter(position)
    }

    override fun getItemCount(): Int = tools.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemToolBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(tools[position])

    inner class Holder(private val binding: ItemToolBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(tool: Tool) = with(binding) {
            toolGround.setBackgroundResource(tool.ground)
            toolIcon.setImageResource(tool.icon)
            toolTitle.setText(tool.title)
            toolHint.text = hints[tool.title] ?: root.context.getString(tool.hint)
            root.onClick(button = root.resources.getResourceEntryName(tool.title)) { onClick(tool) }
        }
    }
}
