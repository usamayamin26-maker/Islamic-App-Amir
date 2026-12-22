package com.jhw.noorquran.presentation.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.res.ResourcesCompat
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.reportTap

/** The app's languages, each by its own name and its English one. */
class AppLanguageAdapter(private val onClick: (AppLanguage) -> Unit) :
    RecyclerView.Adapter<AppLanguageAdapter.Holder>() {

    private val languages = AppLanguage.entries

    var selected: AppLanguage? = null
        set(value) {
            if (field == value) return
            val before = field
            field = value
            listOfNotNull(before, value).forEach { notifyItemChanged(languages.indexOf(it)) }
        }

    override fun getItemCount(): Int = languages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemChoiceBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(languages[position], position)

    inner class Holder(private val binding: ItemChoiceBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(language: AppLanguage, position: Int) = with(binding) {
            choiceTitle.setText(language.nativeName)
            choiceTitle.typeface = ResourcesCompat.getFont(
                root.context,
                if (language == AppLanguage.URDU) R.font.noto_nastaliq_bold else R.font.manrope_bold,
            )
            choiceSubtitle.setText(language.englishName)
            choiceSubtitle.typeface = ResourcesCompat.getFont(root.context, R.font.manrope_regular)
            showChoice(language == selected, position, itemCount)
            root.onClick(0, report = false) {
                it.reportTap("language_item", "language" to language.tag)
                onClick(language)
            }
        }
    }
}
