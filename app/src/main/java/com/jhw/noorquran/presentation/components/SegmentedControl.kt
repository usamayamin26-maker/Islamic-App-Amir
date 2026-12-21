package com.jhw.noorquran.presentation.components

import android.content.Context
import android.util.AttributeSet
import android.view.ContextThemeWrapper
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.fitTogether
import com.jhw.noorquran.utils.onClick

/** Two or three choices side by side, the chosen one on white. */
class SegmentedControl @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val cells = mutableListOf<TextView>()
    private var onSelected: (Int) -> Unit = {}
    private var isOnBrand = false

    var selected: Int = -1
        set(value) {
            if (field == value) return
            field = value
            cells.forEachIndexed { index, cell -> cell.isSelected = index == value }
        }

    init {
        context.withStyledAttributes(attrs, R.styleable.SegmentedControl) {
            isOnBrand = getBoolean(R.styleable.SegmentedControl_segmentOnBrand, false)
        }
        orientation = HORIZONTAL
        isBaselineAligned = false
        setBackgroundResource(if (isOnBrand) R.drawable.shape_segment_track_brand else R.drawable.shape_segment_track)
        val room = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._3sdp)
        setPadding(room, room, room, room)
        // Each choice is a touch target of 48 dp at least, also where sdp makes the design smaller (narrow phones).
        minimumHeight = (MIN_TOUCH_DP * resources.displayMetrics.density).toInt() + 2 * room
    }

    fun setUp(@StringRes vararg labels: Int, onSelected: (Int) -> Unit) =
        setUp(labels.map(context::getString), onSelected)

    fun setUp(labels: List<String>, onSelected: (Int) -> Unit) {
        this.onSelected = onSelected
        removeAllViews()
        cells.clear()
        labels.forEachIndexed { index, label ->
            val cell = TextView(ContextThemeWrapper(context, R.style.Widget_NoorQuran_Segment), null, 0, R.style.Widget_NoorQuran_Segment)
            cell.text = label
            if (isOnBrand) cell.setTextColor(ContextCompat.getColorStateList(context, R.color.selector_segment_text_brand))
            cell.isSelected = index == selected
            cell.onClick(0) {
                if (index != selected) {
                    selected = index
                    this.onSelected(index)
                }
            }
            cells += cell
            addView(cell, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        cells.fitTogether()
    }

    private companion object {
        const val MIN_TOUCH_DP = 48
    }
}
