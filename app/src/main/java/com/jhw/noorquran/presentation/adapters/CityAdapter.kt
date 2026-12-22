package com.jhw.noorquran.presentation.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ItemChoiceBinding
import com.jhw.noorquran.databinding.ItemSectionTitleBinding
import com.jhw.noorquran.databinding.ItemUseLocationBinding
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import java.util.Locale

sealed interface CityRow {
    data class UseLocation(val isFinding: Boolean) : CityRow
    data object Title : CityRow
    data class Of(val city: City, val isSelected: Boolean, val index: Int, val count: Int) : CityRow
}

/** "Use my location", then the cities as one card. Each city names its country: there are two Hyderabads. */
class CityAdapter(
    private val onUseLocation: () -> Unit,
    private val onCity: (City) -> Unit,
) : ListAdapter<CityRow, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is CityRow.UseLocation -> USE_LOCATION
        CityRow.Title -> TITLE
        is CityRow.Of -> CITY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            USE_LOCATION -> UseLocationHolder(ItemUseLocationBinding.inflate(inflater, parent, false))
            TITLE -> TitleHolder(ItemSectionTitleBinding.inflate(inflater, parent, false))
            else -> CityHolder(ItemChoiceBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is CityRow.UseLocation -> (holder as UseLocationHolder).bind(row)
            CityRow.Title -> Unit
            is CityRow.Of -> (holder as CityHolder).bind(row)
        }
    }

    private inner class UseLocationHolder(private val binding: ItemUseLocationBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(row: CityRow.UseLocation) {
            binding.useLocationLoading.root.visibleIf(row.isFinding)
            binding.root.onClick(button = "use_location") { onUseLocation() }
        }
    }

    private class TitleHolder(binding: ItemSectionTitleBinding) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.sectionTitle.setText(R.string.city_list_title)
        }
    }

    private inner class CityHolder(private val binding: ItemChoiceBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: CityRow.Of) = with(binding) {
            val locale = root.context.appLocale
            choiceTitle.text = if (locale.language == "ur") row.city.nameUrdu else row.city.name
            choiceSubtitle.text = Locale.Builder().setRegion(row.city.country).build().getDisplayCountry(locale)
            showChoice(row.isSelected, row.index, row.count)
            root.onClick(button = "city_item") { onCity(row.city) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<CityRow>() {
        override fun areItemsTheSame(oldItem: CityRow, newItem: CityRow): Boolean =
            if (oldItem is CityRow.Of && newItem is CityRow.Of) {
                oldItem.city == newItem.city
            } else {
                oldItem::class == newItem::class
            }

        override fun areContentsTheSame(oldItem: CityRow, newItem: CityRow): Boolean = oldItem == newItem
    }

    private companion object {
        const val USE_LOCATION = 0
        const val TITLE = 1
        const val CITY = 2
    }
}
