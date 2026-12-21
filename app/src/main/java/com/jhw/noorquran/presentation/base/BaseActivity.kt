package com.jhw.noorquran.presentation.base

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.jhw.noorquran.R
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.jhw.noorquran.ads.AdsController
import com.jhw.noorquran.analytics.AnalyticsScreen
import com.jhw.noorquran.analytics.AnalyticsTool
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.utils.applySystemBarInsets
import com.jhw.noorquran.utils.toast
import com.jhw.noorquran.utils.withFixedFontScale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Every activity in the app extends this: it inflates the ViewBinding, goes edge-to-edge and
 * exposes the two collectors the ViewModel pattern needs.
 */
abstract class BaseActivity<VB : ViewBinding> : AppCompatActivity() {

    private var _binding: VB? = null
    protected val binding: VB get() = requireNotNull(_binding) { "Binding accessed after onDestroy" }

    /** Pass the generated binding's `inflate` reference, e.g. `ActivityMainBinding::inflate`. */
    abstract val bindingInflater: (LayoutInflater) -> VB

    /** Set false on screens that draw their own insets (a header that bleeds behind the bars). */
    protected open val applyDefaultInsets: Boolean = true

    /**
     * True on a screen whose top is dark, so the status bar icons are drawn light. The app is
     * light only, so this never follows the phone's dark mode.
     */
    protected open val darkStatusBarContent: Boolean = false

    /**
     * The app's text keeps the size its layouts declare: the phone's "Font size" setting never
     * reaches it (`withFixedFontScale`, applied in `BaseApp` as well). An activity is recreated
     * when the setting changes, so this runs again on the way back in.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withFixedFontScale())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The bar styles are fixed: the default follows the phone's dark mode, which would draw
        // white status icons over this light-only app's light screens. Only Android 7 uses the scrim: its
        // navigation buttons are always white.
        enableEdgeToEdge(
            statusBarStyle = if (darkStatusBarContent) {
                SystemBarStyle.dark(Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            },
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, ContextCompat.getColor(this, R.color.navigation_scrim)),
        )
        super.onCreate(savedInstanceState)
        _binding = bindingInflater(layoutInflater)
        setContentView(binding.root)
        if (applyDefaultInsets) binding.root.applySystemBarInsets()
        setupViews()
        observeState()
        if (savedInstanceState == null) AnalyticsTool.of(javaClass)?.let(AppAnalytics::toolOpened)
    }

    /** The name this screen is counted under (`screen_view`) and shown with in a crash report. */
    protected open val analyticsScreen: AnalyticsScreen? get() = AnalyticsScreen.of(javaClass)

    override fun onResume() {
        super.onResume()
        analyticsScreen?.let(AppAnalytics::screen)
    }

    /** Sent to another app (share, rate, the phone's settings): the way back shows no app open ad. */
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        val target = intent.component?.packageName ?: intent.`package`
        if (target != packageName) AdsController.skipNextResume()
        super.startActivityForResult(intent, requestCode, options)
    }

    /** Wire listeners, adapters and static text here. */
    protected open fun setupViews() = Unit

    /** Start [collectState] / [collectEvents] collectors here. */
    protected open fun observeState() = Unit

    /** Collects a [StateFlow] of UI (User Interface) state while the activity is at least STARTED. */
    protected fun <T> StateFlow<T>.collectState(block: (T) -> Unit) {
        collectWhileStarted(block)
    }

    /** Collects one-shot [SharedFlow] effects - toasts, navigation, dialogs. */
    protected fun <T> SharedFlow<T>.collectEvents(block: (T) -> Unit) {
        collectWhileStarted(block)
    }

    private fun <T> Flow<T>.collectWhileStarted(block: (T) -> Unit) {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                collect { block(it) }
            }
        }
    }

    /**
     * For a screen whose list scrolls behind the navigation bar: three buttons get [color] under them, so
     * no text shows between them. With gestures the bar stays clear. (Android 7 keeps its dark scrim.)
     */
    @Suppress("DEPRECATION") // the colour is for Android 8 and 9, where it is the only way
    protected fun setNavigationBarGround(@ColorInt color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = true
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.navigationBarColor = ColorUtils.setAlphaComponent(color, NAVIGATION_GROUND_ALPHA)
        }
    }

    protected fun showToast(message: String) = toast(message)

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    private companion object {
        const val NAVIGATION_GROUND_ALPHA = 0xF2
    }
}
