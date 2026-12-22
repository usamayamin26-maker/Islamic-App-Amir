package com.jhw.noorquran.presentation.tasbeeh

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogDhikrBinding
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.presentation.components.name
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/** The target of [dhikr], and the text too if it is the person's own. Null: a new one. */
fun dhikrSheet(
    context: Context,
    dhikr: Dhikr?,
    onSave: (text: String, target: Int) -> Unit,
    onDelete: () -> Unit,
): BottomSheetDialog {
    val binding = DialogDhikrBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet).asPopup("dhikr")
    dialog.setContentView(binding.root)
    dialog.behavior.skipCollapsed = true
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    val isOwn = dhikr?.isOwn ?: true
    with(binding) {
        dhikrTitle.text = if (isOwn) context.getString(R.string.dhikr_own) else dhikr?.name(context)
        dhikrField.visibleIf(isOwn)
        dhikrDelete.visibleIf(dhikr?.isOwn == true)
        dhikrField.setText(dhikr?.text)

        // Typed digits are Latin ones or the keyboard's own: toInt reads both.
        fun target() = targetField.text.toString().toIntOrNull()?.takeIf { it in Dhikr.TARGETS }
        val chips = USUAL_TARGETS.map { usual ->
            val style = ContextThemeWrapper(context, R.style.Widget_NoorQuran_Chip)
            TextView(style, null, 0, R.style.Widget_NoorQuran_Chip).apply {
                text = context.formatNumber(usual)
                val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, resources.getDimensionPixelSize(SdpR.dimen._38sdp))
                params.marginEnd = resources.getDimensionPixelSize(SdpR.dimen._6sdp)
                targetChips.addView(this, params)
                onClick(0, button = "usual_target") { targetField.setText(usual.toString()) }
            } to usual
        }
        fun check() {
            chips.forEach { (chip, usual) -> chip.isSelected = usual == target() }
            dhikrSave.isEnabled = target() != null && (!isOwn || dhikrField.text.isNotBlank())
            dhikrSave.alpha = if (dhikrSave.isEnabled) 1f else 0.5f
        }
        targetField.setText((dhikr?.target ?: USUAL_TARGETS.first()).toString())
        targetField.doAfterTextChanged { check() }
        dhikrField.doAfterTextChanged { check() }
        check()
        dhikrSave.onClick {
            onSave(dhikrField.text.toString(), target() ?: return@onClick)
            dialog.dismiss()
        }
        targetField.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE && dhikrSave.isEnabled) dhikrSave.performClick()
            false
        }
        dhikrDelete.onClick {
            dialog.dismiss()
            onDelete()
        }
    }
    return dialog
}

private val USUAL_TARGETS = listOf(33, 34, 100)
