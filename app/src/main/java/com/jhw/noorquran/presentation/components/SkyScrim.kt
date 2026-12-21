package com.jhw.noorquran.presentation.components

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import androidx.core.widget.NestedScrollView

/**
 * The status bar of a screen that begins with a sky and scrolls. While the sky is behind the bar its icons
 * are light; once it has scrolled away, [scrim] gives the bar the screen's ground and its icons are dark.
 * [skyBottom] is where the sky's free part ends, in the scrolling content.
 */
class SkyScrim(
    private val scrim: View,
    private val scroll: NestedScrollView,
    private val skyBottom: () -> Int,
    private val onChanged: (isSkyGone: Boolean) -> Unit,
) {
    /** True: the bar's icons have to be dark. */
    var isSkyGone = false
        private set

    init {
        ViewCompat.setOnApplyWindowInsetsListener(scrim) { view, insets ->
            val height = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            if (view.layoutParams.height != height) view.updateLayoutParams { this.height = height }
            insets
        }
        scrim.doOnAttach { ViewCompat.requestApplyInsets(it) }
        scroll.setOnScrollChangeListener { _: View, _: Int, _: Int, _: Int, _: Int -> update() }
        scroll.doOnLayout { update() }
    }

    fun update() {
        val bottom = skyBottom()
        isSkyGone = bottom > 0 && scroll.scrollY > bottom - scrim.height
        scrim.alpha = if (isSkyGone) 1f else 0f
        onChanged(isSkyGone)
    }
}

/** A tab that begins with a sky or a brand header. MainActivity asks it, because all tabs share one status bar. */
interface SkyTab {
    /** The sky has scrolled away from behind the status bar. */
    val isSkyGone: Boolean
}
