package com.jhw.noorquran.presentation.components

import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.analytics.AppEvents
import com.jhw.noorquran.utils.RateUs
import com.jhw.noorquran.utils.RateUsPrompt
import com.jhw.noorquran.utils.RateUsPrompt.Trigger
import java.util.Locale

/**
 * Shows the Rate Us sheet over MainActivity, only at a safe moment: the screen is resumed, no full-screen ad is
 * up and its window has the focus. Any dialog or sheet takes the focus, so none of them has to be known here. A
 * sheet that cannot show yet waits for the focus to return.
 *
 * Create it in `onCreate` and pass on `onWindowFocusChanged` ([check]).
 */
class RateUsHost(
    private val activity: AppCompatActivity,
    private val rateUs: RateUs,
    /** False where the sheet must not interrupt. */
    private val allowedHere: () -> Boolean,
) : DefaultLifecycleObserver {

    private val handler = Handler(Looper.getMainLooper())
    private val prompt get() = rateUs.prompt
    private var sheet: BottomSheetDialog? = null

    /** Work for the next safe moment; goes before the automatic sheet. */
    private var waiting: (() -> Unit)? = null

    init {
        activity.lifecycle.addObserver(this)
    }

    override fun onResume(owner: LifecycleOwner) {
        rateUs.onDue = ::check
        check()
    }

    override fun onPause(owner: LifecycleOwner) {
        rateUs.onDue = null
        handler.removeCallbacksAndMessages(null)
    }

    /** Closed with the activity: that is no answer of the person. */
    override fun onDestroy(owner: LifecycleOwner) {
        sheet?.setOnDismissListener(null)
        sheet?.dismiss()
        sheet = null
    }

    /** Something changed (focus, tab, count). Looks a moment later: a sheet that closes may open another screen. */
    fun check() {
        if (waiting == null && !prompt.isAutoDue()) return
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed(::runIfSafe, SETTLE_MS)
    }

    /**
     * Back on Home: the sheet once more when it is due, then [exit] (the exit sheet). Closing it goes on at once;
     * after a rating [exit] waits until the person is back in the app.
     */
    fun beforeExit(exit: () -> Unit) {
        waiting = null
        if (!prompt.isExitDue() || !allowedHere()) return exit()
        val ask = { show(Trigger.EXIT, onDeclined = exit, onRated = { waiting = exit }) }
        // Not safe only when an ad has just closed and the focus is not back yet.
        if (isSafe()) ask() else {
            waiting = ask
            check()
        }
    }

    private fun runIfSafe() {
        if (!isSafe()) return
        val next = waiting
        if (next != null) {
            waiting = null
            next()
        } else if (prompt.isAutoDue() && allowedHere()) {
            show(Trigger.AUTO)
        }
    }

    private fun show(trigger: Trigger, onDeclined: () -> Unit = {}, onRated: () -> Unit = {}) {
        if (sheet?.isShowing == true) return
        prompt.onShown(trigger)
        AppEvents.popup("rate_us", "trigger" to trigger.name.lowercase(Locale.ROOT))
        sheet = rateUsSheet(
            activity,
            onDeclined = {
                AppEvents.click("rate_us", "later")
                prompt.onDeclined(trigger)
                onDeclined()
            },
            onRated = { stars ->
                prompt.onRated()
                AppEvents.click("rate_us", "rate", "stars" to stars)
                onRated()
                if (stars >= RateUsPrompt.PLAY_STORE_MIN_STARS) activity.openPlayStore() else activity.sendFeedback()
            },
        ).also { it.show() }
    }

    private fun isSafe(): Boolean =
        activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            !activity.isFinishing &&
            activity.hasWindowFocus() &&
            !AdsController.isFullScreenAdShowing

    private companion object {
        const val SETTLE_MS = 500L
    }
}
