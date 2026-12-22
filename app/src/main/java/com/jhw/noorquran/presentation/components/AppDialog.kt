package com.jhw.noorquran.presentation.components

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import androidx.core.graphics.drawable.toDrawable
import com.jhw.noorquran.databinding.ViewAppDialogBinding
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/** The app's one dialog: permissions, "go to Settings" and every confirmation go through it. */
object AppDialog {

    private const val DIM_AMOUNT = 0.5f

    /**
     * Each button closes the dialog and runs its own callback; [onCancel] runs when it is dismissed
     * without a button. A null [secondaryLabel] leaves one button.
     */
    fun show(
        context: Context,
        popup: String,
        title: CharSequence,
        message: CharSequence,
        primaryLabel: CharSequence,
        secondaryLabel: CharSequence?,
        onPrimary: () -> Unit,
        onSecondary: () -> Unit = {},
        onCancel: () -> Unit = {},
    ): Dialog {
        val binding = ViewAppDialogBinding.inflate(LayoutInflater.from(context))
        val dialog = Dialog(context).asPopup(popup)
        dialog.setContentView(binding.root)
        with(binding) {
            dialogTitle.text = title
            dialogMessage.text = message
            dialogPrimary.text = primaryLabel
            dialogSecondary.text = secondaryLabel
            dialogSecondary.visibleIf(secondaryLabel != null)
            dialogPrimary.onClick(button = "confirm") {
                dialog.dismiss()
                onPrimary()
            }
            dialogSecondary.onClick(button = "cancel") {
                dialog.dismiss()
                onSecondary()
            }
        }
        dialog.setOnCancelListener { onCancel() }
        dialog.window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(DIM_AMOUNT)
        }
        dialog.show()
        return dialog
    }
}
