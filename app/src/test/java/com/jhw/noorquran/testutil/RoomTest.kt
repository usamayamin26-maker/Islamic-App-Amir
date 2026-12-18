package com.jhw.noorquran.testutil

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.AppDatabase
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The real DAOs on an in-memory database. A plain Application: BaseApp would start Koin. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
abstract class RoomTest {
    protected val db: AppDatabase = Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After
    fun closeDb() = db.close()
}
