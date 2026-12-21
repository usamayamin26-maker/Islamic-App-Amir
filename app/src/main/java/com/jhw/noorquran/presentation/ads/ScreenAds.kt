package com.jhw.noorquran.presentation.ads

import android.app.Activity
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jhw.noorquran.ads.AdSlotView
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.presentation.duas.DuaDetailActivity
import com.jhw.noorquran.presentation.duas.DuaListActivity
import com.jhw.noorquran.presentation.duas.DuasActivity
import com.jhw.noorquran.presentation.hadith.HadithActivity
import com.jhw.noorquran.presentation.hadith.HadithDetailActivity
import com.jhw.noorquran.presentation.hadith.HadithListActivity
import com.jhw.noorquran.presentation.home.ShareCardActivity
import com.jhw.noorquran.presentation.listen.PlayerActivity
import com.jhw.noorquran.presentation.listen.ReciterActivity
import com.jhw.noorquran.presentation.names.NameDetailActivity
import com.jhw.noorquran.presentation.names.NamesActivity
import com.jhw.noorquran.presentation.onboarding.SplashActivity
import com.jhw.noorquran.presentation.prayer.QiblaActivity
import com.jhw.noorquran.presentation.quran.ReaderActivity
import com.jhw.noorquran.presentation.quran.SearchActivity
import com.jhw.noorquran.presentation.quran.TafsirActivity
import com.jhw.noorquran.presentation.quran.TranslationActivity
import com.jhw.noorquran.presentation.quran.WordByWordActivity
import com.jhw.noorquran.presentation.tasbeeh.TasbeehActivity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The only screens that may carry an ad. [key] is the `<screen>` of the console's keys. As in the other JH apps only
 * the launch screens have ad units of their own ([units]); every other screen shares `admob_app_*_id`.
 */
enum class AdPlace(val key: String, val units: String? = null) {
    LANGUAGE("language", units = "language"),
    SETTINGS_LANGUAGE("settings_language"),
    HOME("home"),
    MORE("more"),
    SETTINGS("settings"),
    CALENDAR("calendar"),
    ZAKAT("zakat"),
    SAVED("saved"),
    DOWNLOADS("downloads"),
    MONTH_TIMES("month_times"),
    EXIT("exit"),
}

/**
 * The app's rules around [AdsController]: no ad of any kind while a recitation plays, none over a screen of
 * worship ([NO_ADS_OVER]) and none over a prayer alert.
 */
class ScreenAds(private val player: AudioPlayer) {

    private val isReciting: Boolean get() = player.state.value.isPlaying

    /** The veto on the app open ad of a return to the app, and on the Rate Us sheet. */
    fun mayShowOnReturn(): Boolean = !isReciting && !isPrayerAlertFresh()

    /**
     * Fills the screen's slots each time [owner] is in front: [top] above the app bar and [bottom] at the screen's
     * end, both fixed (AdFrame), [mid] in the scrolling content. From `<screen>_<top|mid|bottom>_banner` / `_native`.
     * A recitation empties them; they come back when it has stopped.
     */
    fun slots(
        activity: Activity,
        owner: LifecycleOwner,
        place: AdPlace,
        top: AdSlotView? = null,
        mid: AdSlotView? = null,
        bottom: AdSlotView? = null,
    ) {
        val slots = listOfNotNull(top?.let { "top" to it }, mid?.let { "mid" to it }, bottom?.let { "bottom" to it })
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                player.state.map { it.isPlaying }.distinctUntilChanged().collect { isPlaying ->
                    if (isPlaying) {
                        AdsController.forgetSlots(place.key)
                        slots.forEach { (_, slot) -> slot.hide() }
                    } else {
                        slots.forEach { (position, slot) ->
                            AdsController.slot(
                                activity, slot, "${place.key}_$position", units = place.units, isCurrent = { !isReciting },
                            )
                        }
                    }
                }
            }
        }
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = AdsController.forgetSlots(place.key)
        })
    }

    /** `is_show_<screen>_btn_inter`, then [action]. Never call it before a screen of the Quran. */
    fun forward(activity: Activity, place: AdPlace, counter: String = AdsController.Counter.SCREEN_BUTTONS, action: () -> Unit) {
        if (isReciting) return action()
        AdsController.interstitial(activity, "is_show_${place.key}_btn_inter", counter) {
            if (!activity.isFinishing && !activity.isDestroyed) action()
        }
    }

    /**
     * Back out of [activity]: `is_show_<screen>_back_inter`, then it closes. Covers the system's Back as well;
     * the answer is for the header's arrow.
     */
    fun back(activity: ComponentActivity, place: AdPlace): () -> Unit {
        var isLeaving = false
        val leave = {
            if (!isLeaving) {
                isLeaving = true
                if (isReciting) activity.finish() else {
                    AdsController.back(activity, "is_show_${place.key}_back_inter") { activity.finish() }
                }
            }
        }
        activity.onBackPressedDispatcher.addCallback(activity) { leave() }
        return leave
    }

    companion object {
        /** An alert is shown up to an hour late; whoever comes back within the hour came for the prayer. */
        private const val ALERT_IS_FRESH_MS = 60 * 60_000L

        @Volatile
        private var alertShownAt = 0L

        /** Told by the alert itself, so that no ad stands between it and the app. */
        fun onPrayerAlert() {
            alertShownAt = SystemClock.elapsedRealtime()
        }

        private fun isPrayerAlertFresh(): Boolean =
            alertShownAt > 0 && SystemClock.elapsedRealtime() - alertShownAt < ALERT_IS_FRESH_MS

        /** No app open ad over these, and no slot in them (AdPlacesTest). */
        val NO_ADS_OVER: List<Class<out Activity>> = listOf(
            ReaderActivity::class.java,
            TafsirActivity::class.java,
            WordByWordActivity::class.java,
            TranslationActivity::class.java,
            SearchActivity::class.java,
            DuasActivity::class.java,
            DuaListActivity::class.java,
            DuaDetailActivity::class.java,
            HadithActivity::class.java,
            HadithListActivity::class.java,
            HadithDetailActivity::class.java,
            NamesActivity::class.java,
            NameDetailActivity::class.java,
            TasbeehActivity::class.java,
            QiblaActivity::class.java,
            PlayerActivity::class.java,
            ReciterActivity::class.java,
            ShareCardActivity::class.java,
            // It shows its own.
            SplashActivity::class.java,
        )
    }
}
