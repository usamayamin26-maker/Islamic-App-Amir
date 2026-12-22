package com.jhw.noorquran.utils

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Outline
import android.graphics.Rect
import android.icu.text.MeasureFormat
import android.icu.util.Calendar
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.format.DateFormat
import android.util.Log
import android.util.TypedValue
import android.view.TouchDelegate
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.getSystemService
import androidx.core.content.res.ResourcesCompat
import androidx.core.os.ConfigurationCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.TextViewCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AppEvents
import com.jhw.noorquran.presentation.components.CompositeTouchDelegate
import java.text.BreakIterator
import java.text.DateFormatSymbols
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private const val TAG = "Extensions"

// ---- String ----

/**
 * Joins a value and its unit with no-break spaces ("12 %", "3 MB"), so a line that wraps breaks
 * between words of the sentence and never between a number and its unit.
 */
fun String.keepTogether(): String = replace(' ', ' ')

// ---- View ----

fun View.visible() {
    visibility = View.VISIBLE
}

fun View.invisible() {
    visibility = View.INVISIBLE
}

fun View.gone() {
    visibility = View.GONE
}

fun View.visibleIf(condition: Boolean) {
    visibility = if (condition) View.VISIBLE else View.GONE
}

/** Debounced click listener - stops a double tap from opening a screen twice. */
fun View.onClick(intervalMs: Long = 500L, button: String? = null, report: Boolean = true, action: (View) -> Unit) {
    var lastClick = 0L
    setOnClickListener {
        val now = System.currentTimeMillis()
        if (now - lastClick >= intervalMs) {
            lastClick = now
            if (report) reportTap(button)
            action(it)
        }
    }
}

/**
 * `button_click` for every tap, as in the other JH apps: [button], else the view's id name (`month_button`), never its
 * text. Inside a dialog or sheet ([asPopup]) the tap belongs to the popup, else to the current screen.
 */
fun View.reportTap(button: String? = null, vararg params: Pair<String, Any?>) {
    val name = button ?: idName() ?: return
    val popup = rootView?.getTag(R.id.tag_popup) as? String
    if (popup != null) AppEvents.click(popup, name, *params) else AppEvents.tap(name, *params)
}

private fun View.idName(): String? =
    if (id == View.NO_ID) null else runCatching { resources.getResourceEntryName(id) }.getOrNull()

/** Names the dialog for the analytics: `popup_shown` when it shows, and its taps go to it. */
fun <T : Dialog> T.asPopup(name: String, report: Boolean = true): T = apply {
    window?.decorView?.setTag(R.id.tag_popup, name)
    if (report) setOnShowListener { AppEvents.popup(name) }
}

/** Pads a root view by the system bars so edge-to-edge content is not drawn under them. */
fun View.applySystemBarInsets() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        view.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
}

/**
 * Moves the view below the status bar, keeping the top margin its layout already declares as the
 * gap the design draws underneath the bar. For screens whose header background bleeds behind the
 * status bar, which therefore cannot pad their root with [applySystemBarInsets].
 *
 * Call this once per inflated view, never from a rebind: the declared margin is read when the
 * listener is attached and would otherwise be re-read from an already shifted view.
 */
fun View.applyStatusBarTopMargin() {
    val designGap = (layoutParams as ViewGroup.MarginLayoutParams).topMargin
    fun apply(insets: WindowInsetsCompat) {
        val margin = designGap + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
        // Only a real change may ask for a layout. Android 8 sends the same insets again when the status
        // bar icons change colour, in a pass that lays nothing out: the request would stay open and
        // swallow the next one (a tab shown then stayed empty).
        if ((layoutParams as ViewGroup.MarginLayoutParams).topMargin == margin) return
        updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = margin }
    }
    // Apply the window's current insets right away when they are known (a fragment swapped into an
    // activity that is already on screen), so the first frame is not drawn under the status bar.
    knownWindowInsets()?.let(::apply)
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
        apply(insets)
        insets
    }
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}

/**
 * What a bottom-anchored view clears: the navigation bar, or the keyboard while it is open. The
 * app is edge-to-edge, so adjustResize no longer lifts content above the keyboard by itself.
 */
private val BOTTOM_INSETS = WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()

/**
 * The bottom counterpart of [applyStatusBarTopMargin], for a call to action above the gesture bar
 * and, with [aboveKeyboard], above the open keyboard (a message bar, Save).
 */
fun View.applyNavigationBarBottomMargin(aboveKeyboard: Boolean = true) {
    val types = if (aboveKeyboard) BOTTOM_INSETS else WindowInsetsCompat.Type.navigationBars()
    val designGap = (layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
    fun apply(insets: WindowInsetsCompat) {
        val margin = designGap + insets.getInsets(types).bottom
        // Only a real change, as in applyStatusBarTopMargin.
        if ((layoutParams as ViewGroup.MarginLayoutParams).bottomMargin == margin) return
        updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = margin
            // A ConstraintLayout child whose bottom points at a GONE view uses goneBottomMargin
            // instead of bottomMargin, so the clearance has to be set on both.
            (this as? ConstraintLayout.LayoutParams)?.goneBottomMargin = margin
        }
    }
    knownWindowInsets()?.let(::apply)
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
        apply(insets)
        insets
    }
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}

/**
 * Pads a scrolling view's bottom by the padding its layout declares plus the navigation bar, for
 * content that scrolls behind the bottom navigation or the gesture bar. Call once per view.
 */
fun View.applyNavigationBarBottomPadding() {
    val designPadding = paddingBottom
    knownWindowInsets()?.let { insets ->
        updatePadding(bottom = designPadding + insets.getInsets(BOTTOM_INSETS).bottom)
    }
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        view.updatePadding(bottom = designPadding + insets.getInsets(BOTTOM_INSETS).bottom)
        insets
    }
    doOnAttach { ViewCompat.requestApplyInsets(it) }
}

/**
 * Tells the height of the keyboard, 0 while it is closed, so a screen can make room for what is typed for.
 */
fun View.onKeyboardChanged(action: (height: Int) -> Unit) {
    var last = 0
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
        val ime = WindowInsetsCompat.Type.ime()
        val height = if (insets.isVisible(ime)) insets.getInsets(ime).bottom else 0
        if (height != last) {
            last = height
            action(height)
        }
        insets
    }
}

/**
 * Grows a control's touch area to the platform's 48dp minimum without moving it, for controls the
 * design draws smaller than that. Several small controls under one parent each keep their own
 * enlarged area through [CompositeTouchDelegate].
 */
fun View.expandTouchTarget(minimumDp: Int = 48) {
    val host = parent as? View ?: return
    if (visibility != View.VISIBLE) return
    host.doOnLayout {
        val minimum = (minimumDp * resources.displayMetrics.density).toInt()
        val hit = Rect().also(::getHitRect)
        val growX = ((minimum - hit.width()).coerceAtLeast(0)) / 2
        val growY = ((minimum - hit.height()).coerceAtLeast(0)) / 2
        if (growX == 0 && growY == 0) return@doOnLayout
        hit.inset(-growX, -growY)

        val composite = host.touchDelegate as? CompositeTouchDelegate
            ?: CompositeTouchDelegate(hit, host).also { host.touchDelegate = it }
        composite.put(this, TouchDelegate(hit, this))
    }
}

/** Clips the view to a rounded rectangle - an image or a card with the design's radius. */
fun View.clipToRoundRect(radiusPx: Float) {
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
        }
    }
    clipToOutline = true
}

/** Hides the soft keyboard this view (or the focused view in its window) opened. */
fun View.hideKeyboard() {
    context.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(windowToken, 0)
}

/** Focuses the view and opens the soft keyboard for it, once it is attached to a window. */
fun View.showKeyboard() {
    requestFocus()
    doOnAttach {
        it.context.getSystemService<InputMethodManager>()
            ?.showSoftInput(it, InputMethodManager.SHOW_IMPLICIT)
    }
}

/**
 * The largest text size, no larger than the current one, at which the text fits [width] without
 * breaking inside a word and, laid out at that width, is no taller than [maxHeight]. A word is a
 * run between two line-break opportunities, so a Japanese or Chinese label, which may break
 * between characters, is not shrunk for having no spaces. Used where a label sits in a box the
 * design fixes, so a large font size or a long word cannot break a word in two.
 */
fun TextView.fittingTextSize(width: Int, maxHeight: Int = Int.MAX_VALUE): Float {
    if (width <= 0 || text.isEmpty()) return textSize
    val probe = TextPaint(paint)
    val lineHeightPerSize = lineHeight / textSize
    val smallest = textSize / 4
    var size = textSize
    while (size > smallest) {
        probe.textSize = size
        val lines = StaticLayout.Builder.obtain(text, 0, text.length, probe, width)
            .setBreakStrategy(breakStrategy)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
            .lineCount
        val fits = probe.widestWord(text) <= width && lines * size * lineHeightPerSize <= maxHeight
        if (fits) break
        size *= 0.95f
    }
    return size
}

/**
 * Shrinks these labels together, after layout, to the largest size at which none of them breaks
 * inside a word in its own text width (padding excluded) - so a large font size never gives
 * "Diction-ary". A label's width is its own when it is laid out at a fixed or match_parent width.
 */
fun List<TextView>.fitTogether() {
    val first = firstOrNull() ?: return
    // Posted after a layout: a layout request made during layout would be dropped.
    first.doOnLayout {
        first.post {
            // The text's own width: a chip's padding is not room for the word.
            val size = minOf { it.fittingTextSize(it.width - it.totalPaddingLeft - it.totalPaddingRight) } * FIT_MARGIN
            forEach { label ->
                label.hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
                label.applyFittingTextSize(size)
                label.forceLayout()
            }
            (first.rootView ?: first).requestLayout()
        }
    }
}

/** A little under the fitted size, so rounding never pushes a word onto a second line. */
private const val FIT_MARGIN = 0.97f

/** Sets a size from [fittingTextSize], shrinking the line height in step. */
fun TextView.applyFittingTextSize(sizePx: Float) {
    if (sizePx >= textSize) return
    val lineHeightPx = lineHeight * sizePx / textSize
    setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
    TextViewCompat.setLineHeight(this, lineHeightPx.roundToInt())
}

private fun TextPaint.widestWord(text: CharSequence): Float {
    val string = text.toString()
    val breaks = BreakIterator.getLineInstance(textLocale).apply { setText(string) }
    var widest = 0f
    var start = breaks.first()
    var end = breaks.next()
    while (end != BreakIterator.DONE) {
        widest = maxOf(widest, measureText(string.substring(start, end).trimEnd()))
        start = end
        end = breaks.next()
    }
    return widest
}

/**
 * The window insets as they are now, before this view is attached: from the view itself if it is
 * attached, otherwise from its activity's window. Null on an activity's first layout, where the
 * listener's first dispatch arrives before anything is drawn anyway.
 */
private fun View.knownWindowInsets(): WindowInsetsCompat? {
    ViewCompat.getRootWindowInsets(this)?.let { return it }
    var c: Context? = context
    while (c is ContextWrapper) {
        if (c is Activity) {
            return ViewCompat.getRootWindowInsets(c.window.decorView)
        }
        c = c.baseContext
    }
    return null
}

// ---- Texts with their own language ----

/** A text in its own language's direction and font, whatever language the app is in. */
fun TextView.setLanguage(languageTag: String) {
    val isRtl = languageTag == "ur" || languageTag == "ar"
    textDirection = if (isRtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
    typeface = ResourcesCompat.getFont(
        context,
        when (languageTag) {
            "ur" -> R.font.noto_nastaliq_regular
            "ar" -> R.font.amiri_regular
            else -> R.font.manrope_regular
        },
    )
    textAlignment = View.TEXT_ALIGNMENT_TEXT_START
}

/**
 * The reader's Arabic size in pixels. [size] (22 to 44) is in the prototype's units, whose screen is 368
 * wide: it grows with the screen as every ssp text does.
 */
fun Context.ayahTextSize(size: Int): Float =
    size * 300f / 368f * resources.getDimension(com.intuit.ssp.R.dimen._20ssp) / 20f

/**
 * Amiri Quran's marks reach further down than the font says (0.95 of the size, where a line ends at
 * 0.83), so every ayah text gets this room above and below: without it the first or last line is cut.
 */
fun TextView.setAyahSize(sizePx: Float, extraTop: Int = 0, extraBottom: Int = 0) {
    setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
    val room = (sizePx * AYAH_MARK_ROOM).roundToInt()
    updatePadding(top = room + extraTop, bottom = room + extraBottom)
}

private const val AYAH_MARK_ROOM = 0.2f

// ---- Context ----

/** The language the app is shown in, which is what numbers are written in. */
val Context.appLocale: Locale
    get() = ConfigurationCompat.getLocales(resources.configuration)[0] ?: Locale.getDefault()

/** A service has no activity's language below Android 13: this context has the app's. */
fun Context.withLanguage(tag: String): Context = createConfigurationContext(
    Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
)

/** A number in the app's language and digits: "4.07", "٤٫٠٧". "3,309" only if [isGrouped]: a year has no comma. */
fun Context.formatNumber(
    value: Number,
    maxFractionDigits: Int = 0,
    minFractionDigits: Int = 0,
    isGrouped: Boolean = false,
): String =
    NumberFormat.getInstance(appLocale).apply {
        isGroupingUsed = isGrouped
        maximumFractionDigits = maxFractionDigits
        minimumFractionDigits = minFractionDigits
    }.format(value)

/**
 * "17:17", or "5:17 PM" on a phone set to 12 hours, in the app's digits. [time] is the API's own HH:mm.
 * Without [withMarker] it is only "5:17".
 */
fun Context.formatTime(time: String, withMarker: Boolean = true): String {
    val (hour, minute) = time.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return time
    if (is24Hour()) return String.format(appLocale, "%02d:%02d", hour, minute)
    val text = String.format(appLocale, "%d:%02d", (hour + 11) % 12 + 1, minute)
    if (!withMarker) return text
    val marker = DateFormatSymbols.getInstance(appLocale).amPmStrings[if (hour < 12) 0 else 1]
    // A Latin marker stays after the digits in a right-to-left line too.
    val direction = if (marker.first() in 'A'..'z') "\u200E" else ""
    return "$direction$text $marker"
}

fun Context.formatTime(at: Instant, zone: ZoneId): String =
    at.atZone(zone).let { formatTime("${it.hour}:${it.minute}") }

/** The phone's own setting. Where it follows the region, that is the phone's region, not the app's language. */
private fun Context.is24Hour(): Boolean =
    when (Settings.System.getString(contentResolver, Settings.System.TIME_12_24)) {
        "24" -> true
        "12" -> false
        else -> {
            val locale = ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0] ?: Locale.getDefault()
            'H' in DateFormat.getBestDateTimePattern(locale, "jm")
        }
    }

/** A date in the app's language. [skeleton] names the parts, the language their order: "EEEdMMM" is "Thu, 17 Dec". */
fun Context.formatDate(date: LocalDate, skeleton: String): String {
    val format = SimpleDateFormat(DateFormat.getBestDateTimePattern(appLocale, skeleton), appLocale)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(Date(date.toEpochDay() * 86_400_000L))
}

/** As the phone's own language and region have it, not the app's. */
fun firstDayOfWeek(): DayOfWeek {
    val locale = ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0] ?: Locale.getDefault()
    // Android counts from Sunday, java.time from Monday.
    return DayOfWeek.of((Calendar.getInstance(locale).firstDayOfWeek + 5) % 7 + 1)
}

/** "53 days", with the right form of "day" in each language. */
fun Context.formatDays(count: Int): String =
    MeasureFormat.getInstance(appLocale, MeasureFormat.FormatWidth.WIDE).formatMeasures(Measure(count, MeasureUnit.DAY))

/** "1:10:56" in the app's digits. */
fun Context.formatCountdown(seconds: Long): String =
    String.format(appLocale, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

/** Nothing happens on a phone without a motor. */
fun Context.vibrate(milliseconds: Long) {
    val vibrator = getSystemService<Vibrator>() ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(milliseconds)
    }
}

fun Context.toast(message: String, long: Boolean = false) {
    Toast.makeText(this, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
}

/**
 * Puts [text] on the clipboard. Android 13+ shows its own "Copied" confirmation, so the caller
 * shows a toast only below that.
 */
fun Context.copyToClipboard(text: String, label: String = "text"): Boolean = try {
    getSystemService<ClipboardManager>()?.setPrimaryClip(ClipData.newPlainText(label, text))
    true
} catch (e: Exception) {
    Log.w(TAG, "Copy to clipboard failed", e)
    false
}

/** Copies [text] and says so where the system does not (below Android 13). */
fun Context.copyWithConfirmation(text: String, confirmation: String) {
    if (copyToClipboard(text) && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        toast(confirmation)
    }
}

/** The system share sheet with [text]. */
fun Context.shareText(text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    try {
        startActivity(Intent.createChooser(send, chooserTitle))
    } catch (e: Exception) {
        Log.w(TAG, "Share failed", e)
    }
}

/**
 * True when the active network has validated internet access. NetworkClient asks
 * it after a failed request, to tell "no internet" from "the server does not answer".
 */
fun Context.isInternetAvailable(): Boolean {
    val connectivity = getSystemService<ConnectivityManager>() ?: return false
    return try {
        val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
            ?: return false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (e: Exception) {
        Log.w(TAG, "Reading the network state failed", e)
        false
    }
}

/**
 * The same context with the text scale pinned to 1.0, so the app's text keeps the size its layouts
 * declare whatever the phone's "Font size" setting says (owner's rule, in every JointHashWorks app).
 *
 * `ssp` text and `app:lineHeight` follow `fontScale`, so without this a phone at font size 2.0
 * redraws every screen at double the text size. Pinning it here - in `attachBaseContext`, before
 * anything is inflated - means no layout, style or `ssp` value has to change: the whole app simply
 * never sees a scale other than 1.0.
 *
 * Call it from `Application.attachBaseContext` and from `BaseActivity.attachBaseContext`: the
 * application context is what a service, a dialog or a notification inflates with, the activity's
 * own base context what its screens inflate with. An activity is recreated when the setting
 * changes, so the override is applied again on the way back in.
 */
fun Context.withFixedFontScale(): Context {
    val current = resources.configuration
    if (current.fontScale == FIXED_FONT_SCALE) return this
    val configuration = Configuration(current).apply { fontScale = FIXED_FONT_SCALE }
    return createConfigurationContext(configuration)
}

/** The one text scale the app is drawn at (see [withFixedFontScale]). */
const val FIXED_FONT_SCALE = 1.0f

/**
 * Nastaliq keeps room above and below for its tallest letters, and two lines one under the other stand far
 * apart. This closes the gap to what the two texts really leave empty; no letter is cut, because the views only
 * overlap where nothing is drawn. Call it again when either text changes.
 */
fun TextView.sitCloseUnder(above: TextView) {
    val gap = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._1sdp)
    val empty = above.emptyRoom().second + emptyRoom().first
    val margin = if (appLocaleIsTall()) (gap - empty).coerceAtMost(0) else 0
    val params = layoutParams as ViewGroup.MarginLayoutParams
    if (params.topMargin != margin) updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = margin }
}

private fun View.appLocaleIsTall(): Boolean = context.appLocale.language in setOf("ur", "ar")

/** Pixels above and below the ink of a text in one line, between the edges of its view. */
private fun TextView.emptyRoom(): Pair<Int, Int> {
    if (text.isNullOrEmpty()) return 0 to 0
    val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, Int.MAX_VALUE / 2).setIncludePad(includeFontPadding)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) builder.setUseLineSpacingFromFallbacks(true)
    val line = builder.build()
    val ink = Rect()
    paint.getTextBounds(text.toString(), 0, text.length, ink)
    val baseline = line.getLineBaseline(0)
    return (baseline + ink.top).coerceAtLeast(0) to (line.height - baseline - ink.bottom).coerceAtLeast(0)
}

/** The same text again would only be laid out and read aloud again. */
fun TextView.setTextIfNew(value: String) {
    if (text.toString() != value) text = value
}
