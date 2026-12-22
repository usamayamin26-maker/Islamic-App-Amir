package com.jhw.noorquran.presentation.components

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.FontRes
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.updatePaddingRelative
import androidx.core.widget.doAfterTextChanged
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ViewInnerHeaderBinding
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.sitCloseUnder
import com.jhw.noorquran.utils.visibleIf

/** The shared header under the status bar. Without [onBack] it has no arrow and its title starts at the gutter. */
fun ViewInnerHeaderBinding.setUp(@StringRes title: Int, onBack: (() -> Unit)?) {
    root.applyStatusBarTopMargin()
    headerTitle.setText(title)
    listOf(headerTitle, headerSubtitle).forEach { text ->
        text.doAfterTextChanged { headerSubtitle.sitCloseUnder(headerTitle) }
    }
    backButton.root.visibleIf(onBack != null)
    if (onBack != null) {
        backButton.root.expandTouchTarget()
        backButton.root.onClick { onBack() }
    } else {
        // The title's own margin of 6sdp makes it the screen's 14sdp.
        root.updatePaddingRelative(start = root.resources.getDimensionPixelSize(SdpR.dimen._8sdp))
    }
}

/** [isEnglish]: a title from the API, in English whatever the app's language, so in the English font. */
fun ViewInnerHeaderBinding.showTitle(text: String, isEnglish: Boolean = false) {
    if (isEnglish) headerTitle.useEnglishFont(R.font.manrope_bold)
    if (headerTitle.text.toString() != text) headerTitle.text = text
}

/** The small line under the title: which surah or ayah this is. */
fun ViewInnerHeaderBinding.showSubtitle(text: String, isEnglish: Boolean = false) {
    if (isEnglish) headerSubtitle.useEnglishFont(R.font.manrope_regular)
    headerSubtitle.visibleIf(text.isNotEmpty())
    headerSubtitle.text = text
}

private fun TextView.useEnglishFont(@FontRes font: Int) {
    typeface = ResourcesCompat.getFont(context, font)
    textDirection = View.TEXT_DIRECTION_LTR
}

/** One of the two icon buttons at the header's end. */
fun ImageView.showHeaderIcon(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    setImageResource(icon)
    contentDescription = context.getString(label)
    visibleIf(true)
    expandTouchTarget()
    onClick(button = resources.getResourceEntryName(label)) { onClick() }
}
