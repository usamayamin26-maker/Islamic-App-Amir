package com.jhw.noorquran.domain.entities

/**
 * Where prayer times are for. [timezone] is the city's own zone when it was picked from the list and the
 * phone's when it came from GPS.
 */
data class Place(
    val name: String,
    val nameUrdu: String?,
    val country: String, // ISO 3166: PK
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val isFromGps: Boolean = false,
) {
    fun nameIn(languageTag: String): String = nameUrdu?.takeIf { languageTag.startsWith("ur") } ?: name
}

/** What [com.jhw.noorquran.domain.repository.PlaceRepository.findPlace] fails with, beside ApiError. */
object PlaceError {
    const val LOCATION_OFF = "LOCATION_OFF"
}
