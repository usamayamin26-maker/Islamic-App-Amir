package com.jhw.noorquran.data.local

import android.content.Context
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.utils.Constants
import com.jhw.noorquran.utils.GeoMath
import com.jhw.noorquran.utils.SerializingHelper

/** The bundled cities, read once. Coordinates and time zones are checked against GeoNames. */
class CityCatalog(private val context: Context) {
    val cities: List<City> by lazy {
        val text = context.assets.open(Constants.CITIES_ASSET).bufferedReader().use { it.readText() }
        SerializingHelper.getJson().decodeFromString(text)
    }

    /** The bundled city closest to a position. */
    fun nearest(latitude: Double, longitude: Double): City =
        cities.minBy { GeoMath.distanceKm(latitude, longitude, it.latitude, it.longitude) }
}
