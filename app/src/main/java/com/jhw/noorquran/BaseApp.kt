package com.jhw.noorquran

import android.app.Application
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import android.os.StrictMode
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.ads.AdsSetup
import com.jhw.noorquran.ads.AppAds
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.di.SharedModule
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.withFixedFontScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class BaseApp : Application() {

    /** As long as the process: the prayer alerts follow every setting. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * The app's text never follows the phone's "Font size" setting: the scale is pinned to 1.0
     * here, for everything inflated from the application context, and again in
     * [com.jhw.noorquran.presentation.base.BaseActivity] for the screens.
     */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base.withFixedFontScale())
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) watchMainThread()
        AppAnalytics.init(this)

        startKoin {
            androidContext(this@BaseApp)
            modules(SharedModule)
        }

        applyStoredLanguage()
        setUpAds()
        scope.launch { get<PrayerAlarmScheduler>().planOnEveryChange() }
    }

    /** Registers the ads. Consent, the SDK and Remote Config start from the splash (consent needs an activity). */
    private fun setUpAds() = AdsController.init(
        this,
        AdsSetup(
            remoteConfigKey = if (BuildConfig.DEBUG) AppAds.REMOTE_CONFIG_KEY_DEBUG else AppAds.REMOTE_CONFIG_KEY,
            defaultJson = AppAds.DEFAULT_JSON,
            isDebug = BuildConfig.DEBUG,
            // Names of this run, so the check also holds where R8 has renamed them.
            noResumeAdOver = ScreenAds.NO_ADS_OVER.map { it.simpleName }.toSet(),
            allowResumeAd = { get<ScreenAds>().mayShowOnReturn() },
            adsDisabled = { !AppAds.ADS_ENABLED || AdsController.config().allAdsOn == 0 },
        ),
    )

    /** Debug builds only: disk or network work on the main thread is written to the log as "StrictMode". */
    private fun watchMainThread() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().penaltyLog().build(),
        )
    }

    /**
     * Applies the language the user picked, here in the application, before the first activity
     * exists.
     *
     * Below API (Application Programming Interface) level 33 a locale change can only reach a live
     * activity by recreating it. With no activity alive yet the locale is simply part of the
     * configuration every activity is then created with, so nothing has to be recreated.
     *
     * From API level 33 the locale lives in the framework's [LocaleManager]. It is addressed
     * directly rather than through `AppCompatDelegate`, because AppCompat reaches LocaleManager
     * through a live activity and silently does nothing when there is none.
     */
    private fun applyStoredLanguage() {
        val tag = get<SharedPref>().languageTag
        val current = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags()
        } else {
            AppCompatDelegate.getApplicationLocales().toLanguageTags()
        }
        if (current == tag) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Locale already in effect: $tag")
            return
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Applying stored locale: $tag (was \"$current\")")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    private companion object {
        const val TAG = "BaseApp"
    }
}
