package com.jhw.noorquran.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.room.Room
import com.jhw.noorquran.data.local.AppDatabase
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.repository.AudioDownloadRepositoryImp
import com.jhw.noorquran.data.repository.AudioRepositoryImp
import com.jhw.noorquran.data.repository.BookmarkRepositoryImp
import com.jhw.noorquran.data.repository.CalendarRepositoryImp
import com.jhw.noorquran.data.repository.CityRepositoryImp
import com.jhw.noorquran.data.repository.DailyContentRepositoryImp
import com.jhw.noorquran.data.repository.DuaRepositoryImp
import com.jhw.noorquran.data.repository.GoalRepositoryImp
import com.jhw.noorquran.data.repository.HadithRepositoryImp
import com.jhw.noorquran.data.repository.NamesRepositoryImp
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.data.repository.PrayerRepositoryImp
import com.jhw.noorquran.data.repository.QuranDownloadRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.data.repository.SearchRepositoryImp
import com.jhw.noorquran.data.repository.TafsirRepositoryImp
import com.jhw.noorquran.data.repository.TasbeehRepositoryImp
import com.jhw.noorquran.data.repository.ZakatRepositoryImp
import com.jhw.noorquran.data.worker.AudioDownloadWorker
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.BookmarkRepository
import com.jhw.noorquran.domain.repository.CalendarRepository
import com.jhw.noorquran.domain.repository.CityRepository
import com.jhw.noorquran.domain.repository.DailyContentRepository
import com.jhw.noorquran.domain.repository.DuaRepository
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.domain.repository.HadithRepository
import com.jhw.noorquran.domain.repository.NamesRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.domain.repository.QuranDownloadRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.domain.repository.SearchRepository
import com.jhw.noorquran.domain.repository.TafsirRepository
import com.jhw.noorquran.domain.repository.TasbeehRepository
import com.jhw.noorquran.domain.repository.ZakatRepository
import com.jhw.noorquran.domain.view_models.CalendarViewModel
import com.jhw.noorquran.domain.view_models.DownloadsViewModel
import com.jhw.noorquran.domain.view_models.GoalViewModel
import com.jhw.noorquran.domain.view_models.HomeViewModel
import com.jhw.noorquran.domain.view_models.LanguageViewModel
import com.jhw.noorquran.domain.view_models.ListenViewModel
import com.jhw.noorquran.domain.view_models.MonthTimesViewModel
import com.jhw.noorquran.domain.view_models.MoreViewModel
import com.jhw.noorquran.domain.view_models.PlaceViewModel
import com.jhw.noorquran.domain.view_models.PrayerSettingsViewModel
import com.jhw.noorquran.domain.view_models.PrayerViewModel
import com.jhw.noorquran.domain.view_models.QiblaViewModel
import com.jhw.noorquran.domain.view_models.QuranViewModel
import com.jhw.noorquran.domain.view_models.RamadanViewModel
import com.jhw.noorquran.domain.view_models.ReaderViewModel
import com.jhw.noorquran.domain.view_models.ReciterViewModel
import com.jhw.noorquran.domain.view_models.SearchViewModel
import com.jhw.noorquran.domain.view_models.DuasViewModel
import com.jhw.noorquran.domain.view_models.DuaListViewModel
import com.jhw.noorquran.domain.view_models.DuaDetailViewModel
import com.jhw.noorquran.domain.view_models.HadithViewModel
import com.jhw.noorquran.domain.view_models.HadithListViewModel
import com.jhw.noorquran.domain.view_models.HadithDetailViewModel
import com.jhw.noorquran.domain.view_models.NamesViewModel
import com.jhw.noorquran.domain.view_models.SavedViewModel
import com.jhw.noorquran.domain.view_models.ShareCardViewModel
import com.jhw.noorquran.domain.view_models.ZakatViewModel
import com.jhw.noorquran.domain.view_models.TafsirViewModel
import com.jhw.noorquran.domain.view_models.TasbeehViewModel
import com.jhw.noorquran.domain.view_models.TranslationViewModel
import com.jhw.noorquran.domain.view_models.WordByWordViewModel
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.presentation.service.PlayerSession
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.presentation.service.TrackItems
import com.jhw.noorquran.presentation.service.TrackLinks
import com.jhw.noorquran.utils.Constants
import com.jhw.noorquran.utils.NetworkMonitor
import com.jhw.noorquran.utils.RateUs
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.isInternetAvailable
import com.jhw.noorquran.data.repository.StorageRepositoryImp
import com.jhw.noorquran.domain.repository.StorageRepository
import com.jhw.noorquran.domain.view_models.SettingsViewModel
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The app's only Koin module. Repositories are `single<Interface> { Imp() }`; DAOs are for them alone. */
@OptIn(UnstableApi::class)
val SharedModule = module {

    single { SharedPref(androidContext()) }
    single { NetworkMonitor(androidContext()) }

    // ---- network ----
    single {
        val context = androidContext()
        NetworkClient(isOnline = { context.isInternetAvailable() })
    }

    // ---- local database: migrations only, never destructive ----
    single {
        Room.databaseBuilder(androidContext(), AppDatabase::class.java, Constants.DB_NAME).build()
    }
    single { get<AppDatabase>().quranDao() }
    single { get<AppDatabase>().audioDao() }
    single { get<AppDatabase>().downloadDao() }
    single { get<AppDatabase>().tafsirDao() }
    single { get<AppDatabase>().prayerDao() }
    single { get<AppDatabase>().duaDao() }
    single { get<AppDatabase>().hadithDao() }
    single { get<AppDatabase>().nameDao() }
    single { get<AppDatabase>().bookmarkDao() }
    single { get<AppDatabase>().goalDao() }
    single { get<AppDatabase>().dailyContentDao() }
    single { get<AppDatabase>().tasbeehDao() }
    single { get<AppDatabase>().recentSearchDao() }
    single { get<AppDatabase>().storageDao() }
    single { CityCatalog(androidContext()) }

    // ---- repositories ----
    single<QuranRepository> { QuranRepositoryImp(get(), get()) }
    single<QuranDownloadRepository> { QuranDownloadRepositoryImp(androidContext()) }
    single<AudioRepository> { AudioRepositoryImp(get(), get()) }
    single<TafsirRepository> { TafsirRepositoryImp(get(), get()) }
    single<SearchRepository> { SearchRepositoryImp(get(), get(), get()) }
    single<PrayerRepository> { PrayerRepositoryImp(get(), get()) }
    single<CalendarRepository> { CalendarRepositoryImp(get()) }
    single<DuaRepository> { DuaRepositoryImp(get(), get()) }
    single<HadithRepository> { HadithRepositoryImp(get(), get()) }
    single<NamesRepository> { NamesRepositoryImp(get(), get()) }
    single<ZakatRepository> { ZakatRepositoryImp(get(), get()) }
    single<BookmarkRepository> { BookmarkRepositoryImp(get()) }
    single<GoalRepository> { GoalRepositoryImp(get()) }
    single<DailyContentRepository> { DailyContentRepositoryImp(get(), get(), get(), get(), get(), get()) }
    single<TasbeehRepository> { TasbeehRepositoryImp(get()) }
    single<CityRepository> { CityRepositoryImp(get()) }
    single<PlaceRepository> { PlaceRepositoryImp(androidContext(), get(), get()) }

    // ---- prayer alerts ----
    single { PrayerAlarmScheduler(androidContext(), get(), get(), get()) }

    // ---- audio ----
    single<AudioDownloadRepository> {
        val context = androidContext()
        val sharedPref = get<SharedPref>()
        AudioDownloadRepositoryImp(
            root = File(context.filesDir, "audio"),
            networkClient = get(),
            audioRepository = get(),
            downloadDao = get(),
            sharedPref = sharedPref,
            schedule = { AudioDownloadWorker.schedule(context, sharedPref.isWifiOnly, it) },
        )
    }
    single<Cache> { streamCache(androidContext()) }
    single<StorageRepository> { StorageRepositoryImp(File(androidContext().filesDir, "audio"), get(), get()) }
    single { PlayerSession(get()) }
    single { TrackLinks(get(), get()) }
    single { TrackItems(androidContext(), get(), get(), get()) }
    single { PlayerConnection(androidContext(), get(), get(), get(), get(), get()) } bind AudioPlayer::class
    single { ScreenAds(get()) }
    single { RateUs(get()) }

    // ---- view models ----
    viewModel { LanguageViewModel(get()) }
    viewModel { PlaceViewModel(get(), get()) }
    viewModel { MoreViewModel(get(), get()) }
    viewModel {
        HomeViewModel(
            placeRepository = get(),
            prayerRepository = get(),
            calendarRepository = get(),
            quranRepository = get(),
            goalRepository = get(),
            dailyContentRepository = get(),
            bookmarkRepository = get(),
            sharedPref = get(),
            online = get<NetworkMonitor>().isOnline,
        )
    }
    viewModel { PrayerViewModel(get(), get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel { PrayerSettingsViewModel(get(), get(), get()) }
    viewModel { MonthTimesViewModel(get(), get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel { RamadanViewModel(get(), get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel { QiblaViewModel(get()) }
    viewModel { TasbeehViewModel(get(), get(), get()) }
    viewModel { CalendarViewModel(get(), get(), get()) }
    viewModel { GoalViewModel(get(), get()) }
    viewModel { QuranViewModel(get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel {
        ReaderViewModel(
            savedState = get(),
            quranRepository = get(),
            goalRepository = get(),
            bookmarkRepository = get(),
            downloadRepository = get(),
            placeRepository = get(),
            audioRepository = get(),
            sharedPref = get(),
            online = get<NetworkMonitor>().isOnline,
            onGoalReached = { get<RateUs>().onSuccess() },
        )
    }
    viewModel { TranslationViewModel(get()) }
    viewModel { WordByWordViewModel(get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel { TafsirViewModel(get(), get(), get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel { SearchViewModel(get(), get(), get(), get()) }
    viewModel { DuasViewModel(get()) }
    viewModel { DuaListViewModel(get(), get()) }
    viewModel { DuaDetailViewModel(get(), get(), get(), get()) }
    viewModel { HadithViewModel(get()) }
    viewModel { HadithListViewModel(get(), get(), get()) }
    viewModel { HadithDetailViewModel(get(), get(), get(), get()) }
    viewModel { NamesViewModel(get(), get()) }
    viewModel { SavedViewModel(get(), get()) }
    viewModel { ShareCardViewModel(get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get()) }
    viewModel { ZakatViewModel(get(), get()) }
    viewModel {
        ListenViewModel(
            quranRepository = get(),
            audioRepository = get(),
            downloadRepository = get(),
            player = get(),
            sharedPref = get(),
            online = get<NetworkMonitor>().isOnline,
            unmetered = get<NetworkMonitor>().isUnmetered,
        )
    }
    viewModel { ReciterViewModel(get(), get(), get(), get(), get<NetworkMonitor>().isOnline) }
    viewModel {
        DownloadsViewModel(
            downloadRepository = get(),
            quranRepository = get(),
            audioRepository = get(),
            sharedPref = get(),
            online = get<NetworkMonitor>().isOnline,
            unmetered = get<NetworkMonitor>().isUnmetered,
        )
    }
}

/** What was streamed lately, up to [Constants.STREAM_CACHE_BYTES]; one per process. */
@OptIn(UnstableApi::class)
private fun streamCache(context: Context): Cache = SimpleCache(
    File(context.cacheDir, "audio"),
    LeastRecentlyUsedCacheEvictor(Constants.STREAM_CACHE_BYTES),
    StandaloneDatabaseProvider(context),
)
