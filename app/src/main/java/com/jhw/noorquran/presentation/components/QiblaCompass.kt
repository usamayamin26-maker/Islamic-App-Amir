package com.jhw.noorquran.presentation.components

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.utils.CompassMath
import com.jhw.noorquran.utils.HeadingFilter
import com.jhw.noorquran.utils.SteadySignal
import kotlin.math.sqrt

/** [heading] is where the top of the screen points, from true north. */
data class CompassReading(val heading: Double, val isUpright: Boolean, val isDisturbed: Boolean)

/**
 * The phone's compass, from the rotation vector, which Android makes of the gyroscope, the accelerometer and
 * the magnetic field. A phone without a gyroscope has the geomagnetic one or only the two raw sensors.
 */
class QiblaCompass(private val context: Context, private val onReading: (CompassReading) -> Unit) : SensorEventListener {

    private val manager = context.getSystemService<SensorManager>()
    private val magnetic = manager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val vector = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: manager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    private val gravity = if (vector == null) manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

    /** Without a magnetic sensor no other one can tell where north is. */
    val isAvailable: Boolean = magnetic != null && (vector != null || gravity != null)

    private val filter = HeadingFilter(if (vector != null) 0.08 else 0.25)
    private val upright = SteadySignal(UPRIGHT_NANOS)
    private val disturbed = SteadySignal()
    private val matrix = FloatArray(9)
    private var declination = 0f
    private var field: FloatArray? = null
    private var isUnsure = false

    /** The difference between the compass's north and the map's at [place], from the world magnetic model. */
    fun setPlace(place: Place) {
        declination = GeomagneticField(
            place.latitude.toFloat(), place.longitude.toFloat(), 0f, System.currentTimeMillis(),
        ).declination
    }

    fun start() {
        if (!isAvailable) return
        filter.reset()
        listOfNotNull(vector, gravity).forEach { manager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        manager?.registerListener(this, magnetic, if (vector == null) SensorManager.SENSOR_DELAY_GAME else SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        manager?.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) isUnsure = accuracy in UNSURE
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_MAGNETIC_FIELD -> {
                val (x, y, z) = event.values
                val strength = sqrt(x * x + y * y + z * z)
                field = event.values.clone()
                isUnsure = event.accuracy in UNSURE
                disturbed.update(isUnsure || !CompassMath.isEarthField(strength), event.timestamp)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val field = field ?: return
                if (SensorManager.getRotationMatrix(matrix, null, event.values, field)) read(event.timestamp)
            }
            else -> {
                // Some phones send a fifth value, which older versions of Android refuse.
                SensorManager.getRotationMatrixFromVector(matrix, event.values.copyOf(minOf(event.values.size, 4)))
                read(event.timestamp)
            }
        }
    }

    private fun read(nanos: Long) {
        val display = ContextCompat.getDisplayOrDefault(context)
        val magneticHeading = CompassMath.heading(matrix, display?.rotation ?: Surface.ROTATION_0)
        val tilt = CompassMath.tilt(matrix)
        val isUpright = upright.update(tilt > if (upright.isOn) FLAT_AGAIN else UPRIGHT, nanos)
        onReading(
            CompassReading(
                heading = filter.next((magneticHeading + declination + 360) % 360, nanos),
                isUpright = isUpright,
                isDisturbed = disturbed.isOn,
            )
        )
    }

    private companion object {
        val UNSURE = setOf(SensorManager.SENSOR_STATUS_UNRELIABLE, SensorManager.SENSOR_STATUS_ACCURACY_LOW)
        const val UPRIGHT = 60.0
        const val FLAT_AGAIN = 50.0
        const val UPRIGHT_NANOS = 300_000_000L
    }
}
