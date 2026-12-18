package com.jhw.noorquran.presentation.prayer

import android.Manifest
import android.view.LayoutInflater
import android.view.View
import androidx.core.widget.doAfterTextChanged
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityCityPickerBinding
import com.jhw.noorquran.domain.view_models.PlaceUiEvent
import com.jhw.noorquran.domain.view_models.PlaceUiState
import com.jhw.noorquran.domain.view_models.PlaceViewModel
import com.jhw.noorquran.presentation.adapters.CityAdapter
import com.jhw.noorquran.presentation.adapters.CityRow
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.PermissionRequester
import com.jhw.noorquran.presentation.components.placeErrorText
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.hideKeyboard
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.visibleIf
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** GPS or a bundled city. Either one saves the place and closes the screen. */
class CityPickerActivity : BaseActivity<ActivityCityPickerBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCityPickerBinding = ActivityCityPickerBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: PlaceViewModel by viewModel()
    private val sharedPref: SharedPref by inject()
    private val adapter = CityAdapter(onUseLocation = { location.request() }, onCity = { viewModel.pick(it) })

    private val location by lazy(LazyThreadSafetyMode.NONE) {
        PermissionRequester(
            activity = this,
            permission = Manifest.permission.ACCESS_COARSE_LOCATION,
            refused = sharedPref::isLocationRefused,
            settingsTitle = R.string.permission_location_title,
            settingsMessage = R.string.permission_location_message,
            onGranted = viewModel::useLocation,
        )
    }

    override fun setupViews(): Unit = with(binding) {
        location // registers its launchers before the activity starts
        header.setUp(R.string.city_title, onBack = ::finish)
        cities.applyNavigationBarBottomPadding()
        cities.itemAnimator = null
        cities.adapter = adapter
        with(nothingFound) {
            stateIcon.setImageResource(R.drawable.ic_search)
            stateTitle.setText(R.string.city_not_found_title)
            stateMessage.setText(R.string.city_not_found_message)
            stateButton.setText(R.string.city_use_location)
            stateButton.onClick {
                searchField.search.hideKeyboard()
                location.request()
            }
        }
        searchField.search.setHint(R.string.city_search_hint)
        searchField.search.doAfterTextChanged { text ->
            searchField.searchClear.visibility = if (text.isNullOrEmpty()) View.INVISIBLE else View.VISIBLE
            viewModel.search(text.toString())
        }
        searchField.searchClear.onClick(0) { searchField.search.text?.clear() }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.events.collectEvents { event ->
            when (event) {
                PlaceUiEvent.Saved -> finish()
                is PlaceUiEvent.Failed -> toast(getString(placeErrorText(event.code)), long = true)
            }
        }
        if (viewModel.state.value.cities == null) viewModel.search("")
    }

    private fun show(state: PlaceUiState): Unit = with(binding) {
        val found = state.cities ?: return
        nothingFound.root.visibleIf(found.isEmpty())
        nothingFound.stateButton.isEnabled = !state.isFinding
        cities.visibleIf(found.isNotEmpty())
        adapter.submitList(
            buildList {
                // While somebody is searching, the results come first.
                if (searchField.search.text.isNullOrEmpty()) {
                    add(CityRow.UseLocation(state.isFinding))
                    add(CityRow.Title)
                }
                found.forEachIndexed { index, city ->
                    val isSelected = state.place?.name == city.name && state.place.country == city.country
                    add(CityRow.Of(city, isSelected, index, found.size))
                }
            }
        )
    }

    override fun onDestroy() {
        location.dismiss()
        super.onDestroy()
    }
}
