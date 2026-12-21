package com.jhw.noorquran.presentation.components

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.jhw.noorquran.R
import com.jhw.noorquran.ads.AdSlotView

/**
 * A screen with its fixed ad slots: the first child is the top slot (above the app bar), the last one the bottom
 * slot, and what is between them scrolls on its own.
 *
 * The top slot lies over the screen: the sky or the header's ground goes on behind the ad, up to the screen's edge.
 * The screen is told of a status bar as high as the ad, so whatever keeps clear of the bar begins under the ad. The
 * bottom slot takes its own place and the navigation bar.
 */
class AdFrame @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    /** False in the tabs: the bottom bar is below them. */
    private var isAboveNavigationBar = true
    private var insets: WindowInsetsCompat? = null
    private val topSlot get() = getChildAt(0) as? AdSlotView
    private val bottomSlot get() = getChildAt(childCount - 1) as? AdSlotView
    private var topPadding = 0
    private var bottomPadding = 0

    /** The top slot with the status bar, 0 without an ad. */
    private var topHeight = 0
    private var isBottomShown = false

    init {
        orientation = VERTICAL
        context.withStyledAttributes(attrs, R.styleable.AdFrame) {
            isAboveNavigationBar = getBoolean(R.styleable.AdFrame_aboveNavigationBar, true)
        }
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        topPadding = topSlot?.paddingTop ?: 0
        bottomPadding = bottomSlot?.paddingBottom ?: 0
        // In front of the screen, which comes after it.
        topSlot?.translationZ = 1f
    }

    override fun dispatchApplyWindowInsets(platformInsets: WindowInsets): WindowInsets {
        val all = WindowInsetsCompat.toWindowInsetsCompat(platformInsets, this)
        insets = all
        topSlot?.updatePadding(top = topPadding + all.getInsets(WindowInsetsCompat.Type.statusBars()).top)
        share()
        return platformInsets
    }

    /** The ads package shows, hides and resizes the slots: seen here before the screen is measured, so nothing jumps. */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val top = topSlot?.takeIf { it.isVisible }?.let { slot ->
            measureChildWithMargins(slot, widthMeasureSpec, 0, heightMeasureSpec, 0)
            // Takes no room from the screen under it.
            (slot.layoutParams as LayoutParams).bottomMargin = -slot.measuredHeight
            slot.measuredHeight
        } ?: 0
        val isBottom = bottomSlot?.isVisible == true
        if (top != topHeight || isBottom != isBottomShown) {
            topHeight = top
            isBottomShown = isBottom
            share()
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun share() {
        val all = insets ?: return
        val status = all.getInsets(WindowInsetsCompat.Type.statusBars())
        val bottom = if (isBottomShown && isAboveNavigationBar) all.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom else 0
        bottomSlot?.updatePadding(bottom = bottomPadding + bottom)
        var rest = if (bottom == 0) all else all.inset(0, 0, 0, bottom)
        if (topHeight > 0) {
            rest = WindowInsetsCompat.Builder(rest)
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(status.left, topHeight, status.right, 0))
                .build()
        }
        for (i in 0 until childCount) {
            val child: View = getChildAt(i)
            if (child !is AdSlotView) ViewCompat.dispatchApplyWindowInsets(child, rest)
        }
    }
}
