package com.jhw.noorquran.presentation.adapters

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.databinding.ItemToolBinding
import com.jhw.noorquran.utils.onClick

/** A tile of More. [screen] answers null while the screen is not built (Screens). */
class Tool(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
    @param:StringRes val hint: Int,
    @param:ColorRes val background: Int,
    @param:ColorRes val foreground: Int,
    val screen: (Context) -> Intent,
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

    override fun getItemCount(): Int = tools.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemToolBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(tools[position])

    inner class Holder(private val binding: ItemToolBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(tool: Tool) = with(binding) {
            val context = root.context
            root.setCardBackgroundColor(ContextCompat.getColor(context, tool.background))
            toolIcon.setImageResource(tool.icon)
            ImageViewCompat.setImageTintList(toolIcon, ContextCompat.getColorStateList(context, tool.foreground))
            toolTitle.setText(tool.title)
            toolHint.text = hints[tool.title] ?: context.getString(tool.hint)
            root.onClick { onClick(tool) }
        }
    }
}
