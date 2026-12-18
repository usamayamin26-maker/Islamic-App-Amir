package com.jhw.noorquran.domain.view_models

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.presentation.components.QiblaCompass
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensor

/** Which sensors are enough for a compass. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QiblaCompassTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun isAvailable(vararg types: Int): Boolean {
        val manager = shadowOf(context.getSystemService<SensorManager>())
        types.forEach { manager.addSensor(ShadowSensor.newInstance(it)) }
        return QiblaCompass(context) {}.isAvailable
    }

    @Test
    fun `no sensors, no compass`() = assertFalse(isAvailable())

    @Test
    fun `a rotation without a magnetic field does not know north`() =
        assertFalse(isAvailable(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_ROTATION_VECTOR))

    @Test
    fun `a phone without a gyroscope still has one`() =
        assertTrue(isAvailable(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_MAGNETIC_FIELD))

    @Test
    fun `the usual phone has one`() = assertTrue(isAvailable(Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_ROTATION_VECTOR))
}
