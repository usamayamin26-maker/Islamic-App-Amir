package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.view.LayoutInflater
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogAyahSheetBinding
import com.jhw.noorquran.databinding.ViewSheetActionBinding
import com.jhw.noorquran.presentation.adapters.showAsCardRow
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

enum class AyahAction { PLAY, WORDS, TAFSIR, SAVE, COPY, SHARE }

/** What can be done with one ayah. A long ayah is not repeated here: it is right behind the sheet. */
fun ayahSheet(
    context: Context,
    reference: String,
    arabic: String,
    isSaved: Boolean,
    onAction: (AyahAction) -> Unit,
): BottomSheetDialog {
    val binding = DialogAyahSheetBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet).asPopup("ayah_actions")
    dialog.setContentView(binding.root)
    dialog.behavior.skipCollapsed = true
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED

    fun ViewSheetActionBinding.setUp(action: AyahAction, icon: Int, text: Int) {
        root.showAsCardRow(action.ordinal, AyahAction.entries.size)
        actionIcon.setImageResource(icon)
        actionText.setText(text)
        root.onClick(button = action.name.lowercase(java.util.Locale.ROOT)) {
            dialog.dismiss()
            onAction(action)
        }
    }
    with(binding) {
        sheetTitle.text = reference
        sheetArabic.visibleIf(arabic.length <= SHORT_AYAH)
        sheetArabic.text = arabic
        actionPlay.setUp(AyahAction.PLAY, R.drawable.ic_play, R.string.ayah_play)
        actionWords.setUp(AyahAction.WORDS, R.drawable.ic_words, R.string.words_title)
        actionTafsir.setUp(AyahAction.TAFSIR, R.drawable.ic_book, R.string.tafsir_title)
        actionSave.setUp(
            AyahAction.SAVE,
            if (isSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
            if (isSaved) R.string.action_unsave else R.string.action_save,
        )
        actionCopy.setUp(AyahAction.COPY, R.drawable.ic_copy, R.string.ayah_copy)
        actionShare.setUp(AyahAction.SHARE, R.drawable.ic_share, R.string.ayah_share)
    }
    return dialog
}

private const val SHORT_AYAH = 160
