package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.utils.CompassMath
import com.jhw.noorquran.utils.QiblaMath
import com.jhw.noorquran.utils.SunMath
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class QiblaUiState(
    /** Null: a city has to be chosen first. */
    val place: Place?,
    /** Degrees clockwise from true north. */
    val bearing: Double = 0.0,
    val distanceKm: Double = 0.0,
    /** The sun from true north; null while it is below the horizon. */
    val sunAzimuth: Double? = null,
) {
    /** The way from the Qibla to the sun, positive to the right. */
    val sunFromQibla: Double? get() = sunAzimuth?.let { CompassMath.turn(bearing, it) }

    /** Around the Kaaba the saved position is less exact than the direction needs. */
    val isTooClose: Boolean get() = distanceKm < TOO_CLOSE_KM

    private companion object {
        const val TOO_CLOSE_KM = 3.0
    }
}

/** The place and the angles that belong to it. The compass itself is QiblaCompass. Needs no internet. */
class QiblaViewModel(
    private val placeRepository: PlaceRepository,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(read())
    val state: StateFlow<QiblaUiState> = _state.asStateFlow()

    /** Another city, or the sun has moved on. */
    fun refresh() {
        _state.value = read()
    }

    private fun read(): QiblaUiState {
        val place = placeRepository.getPlace() ?: return QiblaUiState(null)
        return QiblaUiState(
            place = place,
            bearing = QiblaMath.bearing(place.latitude, place.longitude),
            distanceKm = QiblaMath.distanceKm(place.latitude, place.longitude),
            sunAzimuth = SunMath.at(clock.instant(), place.latitude, place.longitude).takeIf { it.isUp }?.azimuth,
        )
    }
}
