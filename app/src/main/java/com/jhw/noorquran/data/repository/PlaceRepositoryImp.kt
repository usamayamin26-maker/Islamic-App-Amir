package com.jhw.noorquran.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.PlaceError
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.utils.PrayerDefaults
import com.jhw.noorquran.utils.SharedPref
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Nothing here logs a position or a name. */
class PlaceRepositoryImp(
    private val context: Context,
    private val sharedPref: SharedPref,
    private val cityCatalog: CityCatalog,
) : PlaceRepository {

    override fun getPlace(): Place? {
        return Place(
            name = sharedPref.cityName ?: return null,
            nameUrdu = sharedPref.cityNameUrdu,
            country = sharedPref.countryCode.orEmpty(),
            latitude = sharedPref.latitude ?: return null,
            longitude = sharedPref.longitude ?: return null,
            timezone = sharedPref.timezone ?: return null,
            isFromGps = sharedPref.isPlaceFromGps,
        )
    }

    override fun getPrayerQuery(): PrayerQuery? = getPlace()?.let {
        PrayerQuery(it.latitude, it.longitude, it.timezone, sharedPref.prayerMethod, sharedPref.asrMadhab, ruleAt(it.latitude))
    }

    /** Elsewhere another rule would move times that need none. */
    private fun ruleAt(latitude: Double): String =
        if (HighLatitudeRule.isNeededAt(latitude)) sharedPref.highLatitudeRule else HighLatitudeRule.RECOMMENDED.key

    override fun hasPhoneMoved(): Boolean {
        val place = getPlace() ?: return false
        return place.isFromGps && place.timezone != ZoneId.systemDefault().id
    }

    override fun savePlace(place: Place) {
        sharedPref.cityName = place.name
        sharedPref.cityNameUrdu = place.nameUrdu
        sharedPref.countryCode = place.country
        // Two decimals, about 1 km: all that is sent, so all that is kept.
        sharedPref.latitude = place.latitude.toTwoDecimals()
        sharedPref.longitude = place.longitude.toTwoDecimals()
        sharedPref.timezone = place.timezone
        sharedPref.isPlaceFromGps = place.isFromGps
        if (!sharedPref.isPrayerMethodByHand) {
            val rule = PrayerDefaults.of(place.country)
            sharedPref.prayerMethod = rule.method
            sharedPref.asrMadhab = rule.madhab
        }
    }

    override fun saveCity(city: City) =
        savePlace(Place(city.name, city.nameUrdu, city.country, city.latitude, city.longitude, city.timezone))

    override suspend fun findPlace(): ApiResult<Place> = withContext(Dispatchers.IO) {
        val manager = context.getSystemService<LocationManager>()
        if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
            return@withContext ApiResult.Failure(PlaceError.LOCATION_OFF)
        }
        val position = position() ?: return@withContext ApiResult.Failure(ApiError.NOT_FOUND)
        ApiResult.Success(placeAt(position.latitude, position.longitude, address(position)))
    }

    /** [address] is the Geocoder's answer, null without internet or on a phone that has none. */
    fun placeAt(latitude: Double, longitude: Double, address: Address?): Place {
        val nearest = cityCatalog.nearest(latitude, longitude)
        val found = address?.locality ?: address?.subAdminArea
        val name = found ?: nearest.name
        return Place(
            name = name,
            nameUrdu = cityCatalog.cities
                .find { it.name.equals(name, ignoreCase = true) && it.country == nearest.country }?.nameUrdu,
            country = address?.countryCode ?: nearest.country,
            latitude = latitude,
            longitude = longitude,
            timezone = ZoneId.systemDefault().id,
            isFromGps = true,
        )
    }

    @SuppressLint("MissingPermission") // checked first
    private suspend fun position(): Location? {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (granted != PackageManager.PERMISSION_GRANTED) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        // Wi-Fi and cells answer at once. A phone without Google's location accuracy has only its GPS;
        // with the coarse permission that answer is blurred to a few km as well.
        return withTimeoutOrNull(NETWORK_TIMEOUT_MS) { client.current(Priority.PRIORITY_BALANCED_POWER_ACCURACY) }
            ?: withTimeoutOrNull(GPS_TIMEOUT_MS) { client.current(Priority.PRIORITY_HIGH_ACCURACY) }
            ?: withTimeoutOrNull(LAST_POSITION_TIMEOUT_MS) { client.lastLocation.await() }
    }

    @SuppressLint("MissingPermission")
    private suspend fun FusedLocationProviderClient.current(priority: Int): Location? {
        val cancellation = CancellationTokenSource()
        return try {
            getCurrentLocation(priority, cancellation.token).await()
        } finally {
            cancellation.cancel()
        }
    }

    /** Null when the task fails: also on a phone without Play services. */
    private suspend fun <T> Task<T>.await(): T? = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            if (!task.isSuccessful) Log.w(TAG, "No position: ${task.exception?.javaClass?.simpleName}")
            if (continuation.isActive) continuation.resume(if (task.isSuccessful) task.result else null)
        }
    }

    /** English names, as in the bundled list, whatever the app's language is. */
    private suspend fun address(position: Location): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        return try {
            withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocoder.firstAddress(position)
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(position.latitude, position.longitude, 1)?.firstOrNull()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No address: ${e.javaClass.simpleName}")
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun Geocoder.firstAddress(position: Location): Address? =
        suspendCancellableCoroutine { continuation ->
            getFromLocation(position.latitude, position.longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    if (continuation.isActive) continuation.resume(null)
                }
            })
        }

    private fun Double.toTwoDecimals(): Double = (this * 100).roundToLong() / 100.0

    private companion object {
        const val TAG = "PlaceRepository"
        const val NETWORK_TIMEOUT_MS = 6_000L
        const val GPS_TIMEOUT_MS = 15_000L
        const val LAST_POSITION_TIMEOUT_MS = 3_000L
        const val GEOCODER_TIMEOUT_MS = 6_000L
    }
}
