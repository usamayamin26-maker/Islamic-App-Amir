package com.jhw.noorquran.presentation.listen

import android.content.Context
import android.os.SystemClock
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogSleepBinding
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.presentation.adapters.showChoice
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick

/** When the player stops: the timer, and whether it goes on after a surah. */
fun sleepSheet(context: Context, player: AudioPlayer): BottomSheetDialog {
    val inflater = LayoutInflater.from(context)
    val binding = DialogSleepBinding.inflate(inflater)
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet).asPopup("sleep_timer")
    dialog.setContentView(binding.root)
    dialog.behavior.skipCollapsed = true
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED

    val current = player.sleep.value
    val choices: List<Int?> = listOf(null) + MINUTES + END
    choices.forEachIndexed { index, choice ->
        val row = ItemChoiceBinding.inflate(inflater, binding.sleepChoices, true)
        row.choiceSubtitle.gone()
        row.choiceTitle.text = when (choice) {
            null -> context.getString(R.string.sleep_off)
            END -> context.getString(R.string.sleep_end)
            else -> context.getString(R.string.sleep_minutes, context.formatNumber(choice))
        }
        val isSelected = when (current) {
            Sleep.Off -> choice == null
            Sleep.EndOfSurah -> choice == END
            is Sleep.After -> choice == current.minutes
        }
        row.showChoice(isSelected, index, choices.size)
        row.root.onClick(button = "sleep_item") {
            player.setSleep(
                when (choice) {
                    null -> Sleep.Off
                    END -> Sleep.EndOfSurah
                    else -> Sleep.After(choice, SystemClock.elapsedRealtime() + choice * 60_000L)
                }
            )
            dialog.dismiss()
        }
    }
    binding.continueSwitch.isChecked = player.continuesNextSurah.value
    binding.continueRow.onClick(0) {
        binding.continueSwitch.isChecked = !binding.continueSwitch.isChecked
        player.setContinuesNextSurah(binding.continueSwitch.isChecked)
    }
    return dialog
}

private val MINUTES = listOf(15, 30, 45, 60)
private const val END = 0
