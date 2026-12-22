package com.jhw.noorquran.presentation.zakat

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.updateLayoutParams
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.DialogCurrencyBinding
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.domain.entities.ZAKAT_CURRENCIES
import com.jhw.noorquran.presentation.adapters.RowAdapter
import com.jhw.noorquran.presentation.adapters.showChoice
import com.jhw.noorquran.utils.SearchText
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.asPopup
import com.jhw.noorquran.utils.onClick
import java.util.Currency

/** "PKR · Pakistani Rupee", in the app's language where the phone knows the name. */
fun Context.currencyName(code: String): String {
    val name = runCatching { Currency.getInstance(code).getDisplayName(appLocale) }.getOrNull()
    return if (name == null || name == code) code else getString(R.string.dot_join, code, name)
}

/** The currencies the API has gold and silver prices in. */
fun currencySheet(context: Context, selected: String, onChoose: (String) -> Unit): BottomSheetDialog {
    val binding = DialogCurrencyBinding.inflate(LayoutInflater.from(context))
    val dialog = BottomSheetDialog(context, R.style.Theme_NoorQuran_BottomSheet).asPopup("currency")
    dialog.setContentView(binding.root)
    dialog.behavior.skipCollapsed = true
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    // The list fills the sheet: its height is the screen's, less the room above it.
    binding.root.updateLayoutParams { height = (context.resources.displayMetrics.heightPixels * SHEET_HEIGHT).toInt() }
    val all = ZAKAT_CURRENCIES.map { it to context.currencyName(it) }.sortedBy { (code, _) -> if (code == selected) "" else code }
    val adapter = object : RowAdapter<Pair<String, String>, ItemChoiceBinding>(ItemChoiceBinding::inflate) {
        override fun ItemChoiceBinding.bind(item: Pair<String, String>, index: Int) {
            choiceTitle.text = item.second
            choiceSubtitle.visibility = View.GONE
            showChoice(item.first == selected, index, itemCount)
            root.onClick(button = "currency_item") {
                dialog.dismiss()
                onChoose(item.first)
            }
        }
    }
    adapter.items = all
    binding.currencies.adapter = adapter
    binding.searchField.search.setHint(R.string.zakat_currency_search)
    binding.searchField.search.doAfterTextChanged { text ->
        binding.searchField.searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
        adapter.items = SearchText.filter(all, text.toString()) { listOf(it.first, it.second) }
    }
    binding.searchField.searchClear.onClick(0) { binding.searchField.search.text?.clear() }
    return dialog
}

private const val SHEET_HEIGHT = 0.8f
