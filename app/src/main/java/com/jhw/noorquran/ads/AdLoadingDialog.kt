package com.jhw.noorquran.ads

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.jhw.noorquran.databinding.DialogAdLoadingBinding
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup

/**
 * Non-cancelable "Ad Loading...." card (Lottie + message) shown while a button-triggered
 * full-screen ad loads. The card draws its own rounded background, so the window is transparent.
 */
object AdLoadingDialog {

    /** Card width: this share of the screen, capped at [MAX_WIDTH_DP]. */
    private const val WIDTH_FRACTION = 0.72
    private const val MAX_WIDTH_DP = 180

    fun show(activity: Activity): AlertDialog {
        val dialogBinding = DialogAdLoadingBinding.inflate(activity.layoutInflater)
        val dialog = AlertDialog.Builder(activity)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        val metrics = activity.resources.displayMetrics
        val width = (metrics.widthPixels * WIDTH_FRACTION).toInt()
            .coerceAtMost((MAX_WIDTH_DP * metrics.density).toInt())
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        return dialog
    }
}

/**
 * Dismisses an ad loading dialog without crashing when its activity's window is already gone
 * (activity finished / recreated while the ad was loading or showing). A plain dismiss() then
 * throws "View ... not attached to window manager" (Crashlytics, LanguageActivity).
 */
fun android.app.Dialog.dismissSafely() {
    try {
        val owner = ownerActivity ?: (context as? android.content.ContextWrapper)?.let { unwrapActivity(it) }
        if (owner != null && owner.isDestroyed) return
        if (!isShowing) return
        if (window?.decorView?.isAttachedToWindow != true) return
        dismiss()
    } catch (_: IllegalArgumentException) {
        // Window already detached - nothing left to dismiss.
    } catch (_: IllegalStateException) {
    }
}

private fun unwrapActivity(context: android.content.Context): Activity? {
    var c: android.content.Context? = context
    while (c is android.content.ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
