package com.jhw.noorquran.di

import com.jhw.noorquran.BaseApp
import com.jhw.noorquran.domain.repository.*
import com.jhw.noorquran.utils.SharedPref
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The real BaseApp starts, and Koin can build everything. API 26 takes the older language path. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 35], application = BaseApp::class)
class SharedModuleTest {

    @After
    fun tearDown() = stopKoin()

    @Test
    fun `every repository is there`() {
        val koin = GlobalContext.get()
        val repositories = listOf(
            koin.get<QuranRepository>(), koin.get<AudioRepository>(), koin.get<TafsirRepository>(),
            koin.get<SearchRepository>(), koin.get<PrayerRepository>(), koin.get<CalendarRepository>(),
            koin.get<DuaRepository>(), koin.get<HadithRepository>(), koin.get<NamesRepository>(),
            koin.get<ZakatRepository>(), koin.get<BookmarkRepository>(), koin.get<GoalRepository>(),
            koin.get<DailyContentRepository>(), koin.get<TasbeehRepository>(), koin.get<CityRepository>(), koin.get<AudioDownloadRepository>(), koin.get<AudioPlayer>(),
        )
        assertEquals(17, repositories.toSet().size)
        assertNotNull(koin.get<SharedPref>())
    }
}
