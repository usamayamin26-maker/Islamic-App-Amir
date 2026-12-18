package com.jhw.noorquran.presentation.prayer

import android.os.SystemClock
import android.view.LayoutInflater
import androidx.annotation.DrawableRes
import androidx.core.view.ViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityQiblaBinding
import com.jhw.noorquran.databinding.ViewPrayerNoticeBinding
import com.jhw.noorquran.domain.view_models.QiblaUiState
import com.jhw.noorquran.domain.view_models.QiblaViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.CompassReading
import com.jhw.noorquran.presentation.components.QiblaCompass
import com.jhw.noorquran.presentation.components.bearingText
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.CompassMath
import com.jhw.noorquran.utils.QiblaArrival
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setTextIfNew
import com.jhw.noorquran.utils.vibrate
import com.jhw.noorquran.utils.visibleIf
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

/** Turn the phone until the Kaaba is at the top. Without a compass: the angle, and the sun to find it by. */
class QiblaActivity : BaseActivity<ActivityQiblaBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityQiblaBinding = ActivityQiblaBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: QiblaViewModel by viewModel()
    private val compass by lazy(LazyThreadSafetyMode.NONE) { QiblaCompass(this, ::show) }
    private val arrival = QiblaArrival()

    /** What TalkBack is told, and when it was told last. */
    private var spokenAt = 0L

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_qibla, ::finish)
        scroll.applyNavigationBarBottomPadding()
        ViewCompat.setAccessibilityLiveRegion(dial, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)
        listOf(notice, sun, close).forEach { it.root.isClickable = false }
        notice.set(R.drawable.ic_repeat, getString(R.string.qibla_calibrate), getString(R.string.qibla_calibrate_hint))
        close.set(R.drawable.ic_pin, getString(R.string.qibla_close), getString(R.string.qibla_close_hint))
        with(state) {
            stateIcon.setImageResource(R.drawable.ic_pin)
            stateTitle.setText(R.string.qibla_needs_city)
            stateMessage.setText(R.string.setup_intro)
            stateButton.setText(R.string.home_choose_city)
            stateButton.onClick { Screens.open(this@QiblaActivity, Screens.city(this@QiblaActivity)) }
        }
    }

    private fun ViewPrayerNoticeBinding.set(@DrawableRes icon: Int, title: String, hint: String?) {
        noticeIcon.setImageResource(icon)
        noticeTitle.setTextIfNew(title)
        noticeHint.visibleIf(hint != null)
        noticeHint.text = hint
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    viewModel.refresh()
                    delay(SUN_MOVES_ON_MS)
                }
            }
        }
    }

    /** The sensors run only while the screen is visible. */
    override fun onStart() {
        super.onStart()
        viewModel.refresh()
        if (viewModel.state.value.place != null) compass.start()
    }

    override fun onStop() {
        compass.stop()
        super.onStop()
    }

    private fun show(state: QiblaUiState): Unit = with(binding) {
        val hasPlace = state.place != null
        content.visibleIf(hasPlace)
        this.state.root.visibleIf(!hasPlace)
        if (state.place == null) return
        compass.setPlace(state.place)
        close.root.visibleIf(state.isTooClose)
        details.setTextIfNew(
            getString(
                R.string.qibla_details,
                getString(R.string.degrees, formatNumber(state.bearing.roundToInt() % 360)),
                formatNumber(state.distanceKm.roundToInt(), isGrouped = true),
            )
        )
        if (!compass.isAvailable) showWithoutCompass(state)
    }

    private fun showWithoutCompass(state: QiblaUiState) = with(binding) {
        val angle = bearingText(state.bearing)
        dial.showStill(state.bearing, state.sunAzimuth)
        dial.contentDescription = angle
        direction.setTextIfNew(angle)
        notice.set(R.drawable.ic_qibla, getString(R.string.qibla_no_compass), getString(R.string.qibla_no_compass_hint, angle))
        notice.root.visibleIf(true)
        val fromQibla = state.sunFromQibla
        sun.root.visibleIf(fromQibla != null)
        if (fromQibla == null) return@with
        val degrees = getString(R.string.degrees, formatNumber(abs(fromQibla).roundToInt()))
        val text = when {
            abs(fromQibla) < SAME_DIRECTION -> getString(R.string.qibla_sun_there)
            fromQibla < 0 -> getString(R.string.qibla_sun_left, degrees)
            else -> getString(R.string.qibla_sun_right, degrees)
        }
        sun.set(R.drawable.ic_sun, text, null)
    }

    /** Up to fifty times a second. */
    private fun show(reading: CompassReading): Unit = with(binding) {
        val state = viewModel.state.value
        if (state.place == null) return
        val off = CompassMath.turn(reading.heading, state.bearing)
        val isFacing = !reading.isUpright && QiblaArrival.isFacing(off)
        dial.show(state.bearing, reading.heading, isFacing)
        dial.alpha = if (reading.isUpright) UPRIGHT_ALPHA else 1f
        notice.root.visibleIf(reading.isDisturbed)
        val degrees = getString(R.string.degrees, formatNumber(abs(off).roundToInt()))
        val text = when {
            reading.isUpright -> getString(R.string.qibla_lay_flat)
            isFacing -> getString(R.string.qibla_facing)
            off > 0 -> getString(R.string.qibla_turn_right, degrees)
            else -> getString(R.string.qibla_turn_left, degrees)
        }
        direction.setTextIfNew(text)
        speak(text)
        if (!reading.isUpright && arrival.hasJustArrived(off)) vibrate(ARRIVED_MS)
    }

    private fun speak(text: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - spokenAt < SPEAK_EVERY_MS || binding.dial.contentDescription == text) return
        spokenAt = now
        binding.dial.contentDescription = text
    }

    private companion object {
        const val SUN_MOVES_ON_MS = 30_000L
        const val SPEAK_EVERY_MS = 2_000L
        const val ARRIVED_MS = 120L
        const val SAME_DIRECTION = 3.0
        const val UPRIGHT_ALPHA = 0.35f
    }
}
