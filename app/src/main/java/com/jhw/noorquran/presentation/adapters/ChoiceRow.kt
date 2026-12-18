package com.jhw.noorquran.presentation.adapters

import android.view.View
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemChoiceBinding

/** The tick, and the row's place in its card. */
fun ItemChoiceBinding.showChoice(isSelected: Boolean, index: Int, count: Int) {
    root.isSelected = isSelected
    choiceCheck.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
    root.showAsCardRow(index, count)
}

/** The corners of a row at [index] of [count]: the rows together look like one card. */
fun View.showAsCardRow(index: Int, count: Int) {
    setBackgroundResource(
        when {
            count == 1 -> R.drawable.shape_row_single
            index == 0 -> R.drawable.shape_row_top
            index == count - 1 -> R.drawable.shape_row_bottom
            else -> R.drawable.shape_row_middle
        }
    )
    // The line between two rows is the screen showing through.
    updateLayoutParams<ViewGroup.MarginLayoutParams> {
        bottomMargin = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._1sdp)
    }
}
