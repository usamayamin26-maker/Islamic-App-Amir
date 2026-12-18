package com.jhw.noorquran.presentation.components

import android.view.View
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ViewEmptyStateBinding
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visible

/** No internet, or a failure, with "Try again". [offlineMessage] says what the internet is needed for here. */
fun ViewEmptyStateBinding.showError(error: String, offlineMessage: Int, onTryAgain: () -> Unit) {
    val isOffline = error == ApiError.NO_INTERNET
    root.visible()
    stateIcon.setImageResource(if (isOffline) R.drawable.ic_wifi else R.drawable.ic_close)
    stateTitle.setText(if (isOffline) R.string.offline_title else R.string.error_title)
    stateMessage.setText(if (isOffline) offlineMessage else R.string.error_message)
    stateButton.visible()
    stateButton.onClick { onTryAgain() }
}

fun ViewEmptyStateBinding.showEmpty(icon: Int, title: Int, message: Int) {
    root.visible()
    stateIcon.setImageResource(icon)
    stateTitle.setText(title)
    stateMessage.setText(message)
    stateButton.gone()
}

/** A wait shorter than this is not worth a spinner: Room answers within it. */
private const val SPINNER_PAUSE_MS = 250L

/** Shows a spinner only when the wait is long enough to be noticed. */
fun View.showSpinner(isLoading: Boolean) {
    val pending = getTag(R.id.loading) as? Runnable
    if (isLoading) {
        if (pending != null) return
        val show = Runnable { visibility = View.VISIBLE }
        setTag(R.id.loading, show)
        postDelayed(show, SPINNER_PAUSE_MS)
    } else {
        pending?.let(::removeCallbacks)
        setTag(R.id.loading, null)
        visibility = View.GONE
    }
}
