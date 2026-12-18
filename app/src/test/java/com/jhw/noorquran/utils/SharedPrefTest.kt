package com.jhw.noorquran.utils

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.domain.entities.ReaderPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SharedPrefTest {

    private fun open() = SharedPref(ApplicationProvider.getApplicationContext())

    @Test
    fun `there is no place and no time zone until one is given`() = with(open()) {
        assertNull(cityName)
        assertNull(latitude)
        assertNull(longitude)
        assertNull(timezone)
        assertFalse(onboardingSeen)
        assertEquals("en", languageTag)
    }

    @Test
    fun `what is written is read back by a new instance`() {
        open().apply {
            latitude = 29.3956
            longitude = -71.6836
            timezone = "Asia/Karachi"
            alertFajr = false
            readerPage = ReaderPage.SEPIA
            secondTranslation = "urdu"
            reciterId = 12
            hijriAdjustment = 5
        }
        with(open()) {
            assertEquals(29.3956, latitude!!, 0.0)
            assertEquals(-71.6836, longitude!!, 0.0)
            assertEquals("Asia/Karachi", timezone)
            assertFalse(alertFajr)
            assertTrue(alertIsha)
            assertEquals(ReaderPage.SEPIA, readerPage)
            assertEquals("urdu", secondTranslation)
            assertEquals(12, reciterId)
            assertEquals("the ayah reciter is its own choice", 1, ayahReciterId)
            assertEquals("never beyond two days", 2, hijriAdjustment)
            secondTranslation = null
            assertNull(open().secondTranslation)
        }
    }
}
