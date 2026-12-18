package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.PrayerQuery
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** The one place of the app. There is none until the person gives it; no default is ever used. */
interface PlaceRepository {
    fun getPlace(): Place?

    /** What the prayer times of the saved place depend on, with today's method and Asr rule. */
    fun getPrayerQuery(): PrayerQuery?

    /** A GPS place whose time zone is no longer the phone's: the times shown are another place's. */
    fun hasPhoneMoved(): Boolean

    /**
     * The phone's position with a name: Android's Geocoder, or else the nearest bundled city. Needs
     * ACCESS_COARSE_LOCATION. Fails with LOCATION_OFF or NOT_FOUND. Saves nothing.
     */
    suspend fun findPlace(): ApiResult<Place>

    /** Also sets the country's method and Asr rule, unless the person has chosen their own. */
    fun savePlace(place: Place)
    fun saveCity(city: City)
}

/** The local date where the app is: the place's own, or the phone's while there is none. */
fun PlaceRepository.today(clock: Clock): LocalDate =
    LocalDate.now(clock.withZone(getPlace()?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()))
