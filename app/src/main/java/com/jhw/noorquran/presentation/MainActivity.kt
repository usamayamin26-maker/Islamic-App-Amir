package com.jhw.noorquran.presentation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.addCallback
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.analytics.AnalyticsScreen
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.analytics.AppEvents
import com.jhw.noorquran.databinding.ActivityMainBinding
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.InAppUpdateManager
import com.jhw.noorquran.presentation.components.MiniPlayer
import com.jhw.noorquran.presentation.components.RateUsHost
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.presentation.components.exitBottomSheet
import com.jhw.noorquran.presentation.components.pop
import com.jhw.noorquran.presentation.home.HomeFragment
import com.jhw.noorquran.presentation.listen.ListenFragment
import com.jhw.noorquran.presentation.more.MoreFragment
import com.jhw.noorquran.presentation.prayer.PrayerFragment
import com.jhw.noorquran.presentation.quran.QuranFragment
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.utils.RateUs
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.fitTogether
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.onKeyboardChanged
import com.jhw.noorquran.utils.visibleIf
import java.util.Locale
import org.koin.android.ext.android.inject

enum class MainTab(val tag: String) {
    HOME("home"), QURAN("quran"), PRAYER("prayer"), LISTEN("listen"), MORE("more")
}

/**
 * Hosts the five tabs: each fragment is added once and switched with show() / hide(), so it keeps its
 * scroll position and ViewModel. Only the visible one is RESUMED, which is how Home's countdown knows
 * that nobody is looking.
 */
class MainActivity : BaseActivity<ActivityMainBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityMainBinding = ActivityMainBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val sharedPref: SharedPref by inject()
    private val player: PlayerConnection by inject()
    private val miniPlayer by lazy { MiniPlayer(binding.mini, player) }
    private val screenAds: ScreenAds by inject()
    private val rateUs: RateUs by inject()
    private var rateUsHost: RateUsHost? = null
    private var currentTab = MainTab.HOME
    private var shownTab: MainTab? = null
    private var exitSheet: BottomSheetDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only over Home, never over a recitation or on the way from a prayer alert.
        rateUsHost = RateUsHost(this, rateUs) { currentTab == MainTab.HOME && screenAds.mayShowOnReturn() }
        InAppUpdateManager(this) { binding.bottomNav.root.takeIf { it.isVisible } }.checkForUpdate()
        // From now on every start goes from the splash straight to Home.
        if (!sharedPref.onboardingSeen) AppAnalytics.onboardingDone()
        sharedPref.onboardingSeen = true
        val tab = savedInstanceState?.getString(KEY_TAB)
            ?.let { saved -> MainTab.entries.find { it.name == saved } } ?: intent.tab() ?: MainTab.HOME
        addTabsOnce()
        showTab(tab)
    }

    /** An alert was tapped while this is open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.tab()?.let(::selectTab)
    }

    private fun Intent.tab(): MainTab? = getStringExtra(KEY_TAB)?.let { name -> MainTab.entries.find { it.name == name } }

    override fun setupViews(): Unit = with(binding) {
        lifecycle.addObserver(player)
        bottomNav.root.applyNavigationBarBottomPadding()
        // The results of a search get the room above the keyboard.
        root.onKeyboardChanged { height ->
            root.updatePadding(bottom = height)
            bottomNav.root.visibleIf(height == 0)
            miniPlayer.isHidden = height > 0
        }
        with(bottomNav) {
            listOf(navHomeLabel, navQuranLabel, navPrayerLabel, navListenLabel, navMoreLabel).fitTogether()
            navHome.onClick(0, report = false) { onTabClicked(MainTab.HOME) }
            navQuran.onClick(0, report = false) { onTabClicked(MainTab.QURAN) }
            navPrayer.onClick(0, report = false) { onTabClicked(MainTab.PRAYER) }
            navListen.onClick(0, report = false) { onTabClicked(MainTab.LISTEN) }
            navMore.onClick(0, report = false) { onTabClicked(MainTab.MORE) }
        }
        onBackPressedDispatcher.addCallback(this@MainActivity) {
            if (currentTab != MainTab.HOME) selectTab(MainTab.HOME) else rateUsHost?.beforeExit(::showExitSheet)
        }
    }

    override fun observeState() = player.state.collectState(miniPlayer::show)

    /** The tab interstitial (counter_bottom_nav), but never on the way to the Quran or to a recitation. */
    private fun onTabClicked(tab: MainTab) {
        AppEvents.click("bottom_nav", tab.name.lowercase(Locale.ROOT))
        if (tab == currentTab) return
        if (tab == MainTab.QURAN || tab == MainTab.LISTEN) return selectTab(tab)
        screenAds.forward(this, AdPlace.HOME, AdsController.Counter.BOTTOM_NAV) {
            if (!supportFragmentManager.isStateSaved) selectTab(tab)
        }
    }

    /** Also used by Home: its prayers open Prayer, "All tools" opens More. */
    fun selectTab(tab: MainTab) {
        if (tab != currentTab) showTab(tab)
    }

    /** Dark icons over a light screen, light ones over a sky: always asked of the tab that is visible now. */
    fun updateStatusBarIcons() {
        val tab = supportFragmentManager.findFragmentByTag(currentTab.tag)
        val isDark = (tab as? SkyTab)?.isSkyGone ?: true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = isDark
    }

    /** Also after a dialog, the notification shade and an alert that was tapped: whatever came in between. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        updateStatusBarIcons()
        rateUsHost?.check()
    }

    /** One sheet at a time: Back is easily pressed twice. */
    private fun showExitSheet() {
        if (exitSheet?.isShowing == true) return
        exitSheet = exitBottomSheet(
            this,
            // The sheet is its own lifecycle owner: its ad goes with it.
            onSlot = { sheet, slot -> screenAds.slots(this, sheet, AdPlace.EXIT, bottom = slot) },
            onExit = ::finish,
        ).also { it.show() }
    }

    /** Fragments that came back with the saved state are used again; only missing ones are added. */
    private fun addTabsOnce() {
        val missing = MainTab.entries.filter { supportFragmentManager.findFragmentByTag(it.tag) == null }
        if (missing.isEmpty()) return
        supportFragmentManager.commitNow {
            missing.forEach { tab ->
                val fragment = newFragment(tab)
                add(R.id.tab_container, fragment, tab.tag)
                hide(fragment)
                setMaxLifecycle(fragment, Lifecycle.State.STARTED)
            }
        }
    }

    /** The tab in front, not the activity. */
    override val screenName: String
        get() = when (currentTab) {
            MainTab.HOME -> AnalyticsScreen.HOME
            MainTab.QURAN -> AnalyticsScreen.QURAN
            MainTab.PRAYER -> AnalyticsScreen.PRAYER
            MainTab.LISTEN -> AnalyticsScreen.LISTEN
            MainTab.MORE -> AnalyticsScreen.MORE
        }.id

    private fun showTab(tab: MainTab) {
        currentTab = tab
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) AppEvents.screen(screenName)
        supportFragmentManager.commitNow {
            MainTab.entries.forEach { each ->
                val fragment = supportFragmentManager.findFragmentByTag(each.tag) ?: return@forEach
                if (each == tab) show(fragment) else hide(fragment)
                setMaxLifecycle(fragment, if (each == tab) Lifecycle.State.RESUMED else Lifecycle.State.STARTED)
            }
        }
        updateStatusBarIcons()
        val isChange = shownTab != null && shownTab != tab
        shownTab = tab
        rateUsHost?.check()
        with(binding.bottomNav) {
            navHome.isSelected = tab == MainTab.HOME
            navQuran.isSelected = tab == MainTab.QURAN
            navPrayer.isSelected = tab == MainTab.PRAYER
            navListen.isSelected = tab == MainTab.LISTEN
            navMore.isSelected = tab == MainTab.MORE
            if (isChange) listOf(navHome, navQuran, navPrayer, navListen, navMore)[tab.ordinal].getChildAt(0).pop()
        }
    }

    private fun newFragment(tab: MainTab): Fragment = when (tab) {
        MainTab.HOME -> HomeFragment()
        MainTab.QURAN -> QuranFragment()
        MainTab.PRAYER -> PrayerFragment()
        MainTab.LISTEN -> ListenFragment()
        MainTab.MORE -> MoreFragment()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAB, currentTab.name)
    }

    override fun onDestroy() {
        exitSheet?.dismiss()
        exitSheet = null
        super.onDestroy()
    }

    companion object {
        private const val KEY_TAB = "tab"

        /** Closes the screens above the tabs. */
        fun intent(context: Context, tab: MainTab): Intent = Intent(context, MainActivity::class.java)
            .putExtra(KEY_TAB, tab.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
