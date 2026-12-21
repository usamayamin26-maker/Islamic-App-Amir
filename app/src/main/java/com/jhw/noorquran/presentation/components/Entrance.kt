package com.jhw.noorquran.presentation.components

import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.intuit.sdp.R as SdpR

private const val ENTER_MS = 320L
private const val STEP_MS = 45L
private const val NAV_MS = 260L

/**
 * Small entrances. All of them are ViewPropertyAnimators, so with "Remove animations" on (duration scale 0)
 * the views are in their place at once.
 */
fun View.enter(order: Int = 0) {
    animate().cancel()
    alpha = 0f
    translationY = resources.getDimension(SdpR.dimen._14sdp)
    animate().alpha(1f).translationY(0f)
        .setStartDelay(order * STEP_MS).setDuration(ENTER_MS).setInterpolator(DecelerateInterpolator()).start()
}

/** The icon of the tab that was just chosen. */
fun View.pop() {
    animate().cancel()
    scaleX = 0.8f
    scaleY = 0.8f
    animate().scaleX(1f).scaleY(1f).setDuration(NAV_MS).setInterpolator(OvershootInterpolator()).start()
}
