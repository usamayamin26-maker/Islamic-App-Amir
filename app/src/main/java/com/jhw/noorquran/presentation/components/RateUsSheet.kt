package com.jhw.noorquran.presentation.components

import android.content.Context
import android.view.LayoutInflater
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogRateUsBinding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick

private const val FIRST_STARS = 3

/**
 * Five stars, three of them set at first, and Rate. Exactly one of the two runs, once the sheet is closed:
 * [onRated] with the stars after Rate, [onDeclined] after "Maybe later", Back, the scrim or a swipe down.
 */
fun rateUsSheet(context: Context, onDeclined: () -> Unit, onRated: (stars: Int) -> Unit): BottomSheetDialog {
    val binding = DialogRateUsBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet)
    dialog.setContentView(binding.root)
    dialog.behavior.skipCollapsed = true
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED

    val stars = with(binding) { listOf(star1, star2, star3, star4, star5) }
    var chosen = FIRST_STARS
    var isRated = false

    fun show(count: Int) {
        chosen = count
        stars.forEachIndexed { index, star ->
            val color = if (index < count) R.color.accent else R.color.star_off
            ImageViewCompat.setImageTintList(star, ContextCompat.getColorStateList(context, color))
            star.isSelected = index + 1 == count
        }
    }

    stars.forEachIndexed { index, star ->
        star.contentDescription = context.getString(
            R.string.rate_stars, context.formatNumber(index + 1), context.formatNumber(stars.size),
        )
        star.onClick(0, report = false) {
            show(index + 1)
            star.pop()
        }
    }
    show(FIRST_STARS)
    binding.buttonRate.onClick(report = false) {
        isRated = true
        dialog.dismiss()
    }
    binding.buttonRateLater.onClick(report = false) { dialog.dismiss() }
    dialog.setOnDismissListener { if (isRated) onRated(chosen) else onDeclined() }
    return dialog
}
