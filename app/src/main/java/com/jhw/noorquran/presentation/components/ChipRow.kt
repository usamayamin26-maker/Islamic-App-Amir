package com.jhw.noorquran.presentation.components

import android.view.ContextThemeWrapper
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.doOnLayout
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.onClick

/**
 * A row of chips, one of them chosen. The same labels keep their views, so only the choice changes; the chosen
 * one is scrolled into sight.
 */
fun LinearLayout.showChips(labels: List<String>, selected: Int, onClick: (Int) -> Unit) {
    val current = children.map { (it as TextView).text.toString() }.toList()
    if (current != labels) {
        removeAllViews()
        labels.forEachIndexed { index, label ->
            val chip = TextView(ContextThemeWrapper(context, R.style.Widget_NoorQuran_Chip), null, 0, R.style.Widget_NoorQuran_Chip)
            chip.text = label
            chip.onClick(0) { onClick(index) }
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.marginEnd = resources.getDimensionPixelSize(SdpR.dimen._6sdp)
            addView(chip, params)
        }
    }
    children.forEachIndexed { index, chip ->
        val wasSelected = chip.isSelected
        chip.isSelected = index == selected
        if (index == selected && !wasSelected) {
            val scroll = parent as? HorizontalScrollView ?: return@forEachIndexed
            chip.doOnLayout { scroll.post { scroll.smoothScrollTo(chip.left - (scroll.width - chip.width) / 2, 0) } }
        }
    }
}
