package com.jhw.noorquran.presentation.components

import android.content.Context
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.ads.AdSlotView
import com.jhw.noorquran.databinding.DialogExitBottomSheetBinding
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.onClick

/**
 * The sheet that Back on Home opens. [onExit] runs only for Close; Stay, the scrim, a swipe down and a
 * second Back leave the app where it was. Material pads the content clear of the gesture bar.
 */
fun exitBottomSheet(
    context: Context,
    onSlot: (BottomSheetDialog, AdSlotView) -> Unit,
    onExit: () -> Unit,
): BottomSheetDialog {
    val binding = DialogExitBottomSheetBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet)
    dialog.setContentView(binding.root)
    dialog.asPopup("exit")
    binding.buttonExitStay.onClick(button = "stay") { dialog.dismiss() }
    binding.buttonExitConfirm.onClick(button = "exit_app") {
        dialog.dismiss()
        onExit()
    }
    onSlot(dialog, binding.adSlotBottom)
    return dialog
}
