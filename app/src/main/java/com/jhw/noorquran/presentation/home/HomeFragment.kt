package com.jhw.noorquran.presentation.home

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DimenRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.intuit.ssp.R as SspR
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.FragmentHomeBinding
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.domain.view_models.DailyTexts
import com.jhw.noorquran.domain.view_models.HomeUiState
import com.jhw.noorquran.domain.view_models.HomeViewModel
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.MainTab
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseFragment
import com.jhw.noorquran.presentation.components.SkyScrim
import com.jhw.noorquran.presentation.components.SkyTab
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.enter
import com.jhw.noorquran.presentation.components.hadithReference
import com.jhw.noorquran.presentation.components.isArabicScript
import com.jhw.noorquran.presentation.components.label
import com.jhw.noorquran.presentation.components.prayerTime
import com.jhw.noorquran.presentation.components.shareTextOf
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.utils.HomeMoment
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyStatusBarTopMargin
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.fitTogether
import com.jhw.noorquran.utils.formatCountdown
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.formatTime
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setLanguage
import com.jhw.noorquran.utils.setTextIfNew
import com.jhw.noorquran.utils.visibleIf
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * The sky of the current prayer and, under it, the day. The first frame waits for what Room has
 * ([HomeUiState.isReady], at most [FIRST_FRAME_LIMIT_MS]), so nothing jumps into place afterwards.
 */
class HomeFragment : BaseFragment<FragmentHomeBinding>(), SkyTab {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentHomeBinding =
        FragmentHomeBinding::inflate

    private val viewModel: HomeViewModel by viewModel()
    private val player: AudioPlayer by inject()
    private val screenAds: ScreenAds by inject()
    private var skyScrim: SkyScrim? = null
    override val isSkyGone: Boolean get() = skyScrim?.isSkyGone == true
    private val mainActivity: MainActivity get() = requireActivity() as MainActivity

    private val prayerCells: Map<Prayer, LinearLayout>
        get() = with(binding) {
            mapOf(
                Prayer.FAJR to prayerFajr,
                Prayer.DHUHR to prayerDhuhr,
                Prayer.ASR to prayerAsr,
                Prayer.MAGHRIB to prayerMaghrib,
                Prayer.ISHA to prayerIsha,
            )
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        holdFirstFrame(view)
    }

    override fun onStart() {
        super.onStart()
        viewModel.refresh()
    }

    override fun onResume() {
        super.onResume()
        skyScrim?.update()
    }

    override fun setupViews(): Unit = with(binding) {
        sky.keepClearOf(hero)
        setupSky()
        setupClicks()
        screenAds.slot(requireActivity(), viewLifecycleOwner, adSlotMid, AdPlace.HOME, ScreenAds.MID)
        screenAds.slot(requireActivity(), viewLifecycleOwner, adSlotBottom, AdPlace.HOME)
        prayerCells.values.map { it.getChildAt(1) as TextView }.fitTogether()
        listOf(search, settings, ayahPlay, ayahShare, ayahSave, duaShare, hadithShare).forEach { it.expandTouchTarget() }
    }

    private fun setupSky() = with(binding) {
        heroBar.applyStatusBarTopMargin()
        heroBar.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, _ -> sky.setArcTop(bottom.toFloat()) }
        skyScrim = SkyScrim(statusScrim, scroll, { prayersCard.top }) { mainActivity.updateStatusBarIcons() }
    }

    private fun setupClicks() = with(binding) {
        cityButton.opens { Screens.city(requireContext()) }
        search.opens { Screens.search(requireContext()) }
        settings.opensAfterAd { Screens.settings(requireContext()) }
        dates.opensAfterAd { Screens.calendar(requireContext()) }
        continueCard.onClick {
            viewModel.state.value.continueReading?.let {
                Screens.open(requireContext(), Screens.reader(requireContext(), AyahId(it.surah.number, it.ayah)))
            }
        }
        toolQibla.opens { Screens.qibla(requireContext()) }
        toolDuas.opens { Screens.duas(requireContext()) }
        toolTasbeeh.opens { Screens.tasbeeh(requireContext()) }
        toolHadith.opens { Screens.hadithCollections(requireContext()) }
        ayahPlay.onClick(0) { playAyah() }
        ayahShare.opens {
            viewModel.state.value.daily?.let { daily ->
                daily.ayah?.let {
                    Screens.shareCard(requireContext(), requireContext().shareTextOf(it, daily.translation, daily.translationLanguage))
                }
            }
        }
        goalCard.opensAfterAd { Screens.goal(requireContext()) }
        duaMore.opens { Screens.duas(requireContext()) }
        duaCard.opens { viewModel.state.value.daily?.dua?.let { Screens.dua(requireContext(), it.id) } }
        duaShare.opens { viewModel.state.value.daily?.dua?.let { Screens.shareCard(requireContext(), requireContext().shareTextOf(it)) } }
        hadithMore.opens { Screens.hadithCollections(requireContext()) }
        hadithCard.opens {
            viewModel.state.value.daily?.hadith?.let { Screens.hadith(requireContext(), it.collection, it.number) }
        }
        hadithShare.opens {
            viewModel.state.value.daily?.hadith?.let { Screens.shareCard(requireContext(), requireContext().shareTextOf(it)) }
        }
        ayahSave.onClick(0) { viewModel.onSaveAyahClicked() }
        allTools.onClick { mainActivity.selectTab(MainTab.MORE) }
        prayersCard.onClick { mainActivity.selectTab(MainTab.PRAYER) }
        dailyError.stateButton.onClick { viewModel.refresh() }
    }

    /** Null while what it opens has not loaded yet: the tap then does nothing. */
    private fun View.opens(screen: () -> Intent?) =
        onClick { screen()?.let { Screens.open(requireContext(), it) } }

    /** Only for screens that are not of the Quran, a dua, a hadith or the Qibla. */
    private fun View.opensAfterAd(screen: () -> Intent) = onClick {
        screenAds.forward(requireActivity(), AdPlace.HOME) { if (isAdded) Screens.open(requireContext(), screen()) }
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        player.state.collectState { showAyahPlaying(it) }
        viewLifecycleOwner.lifecycleScope.launch {
            // RESUMED is "this tab is visible" (MainActivity): nothing ticks for nobody.
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { tick() }
        }
    }

    /** Once a second, on the second. The state changes only when the moment it describes is over. */
    private suspend fun tick() {
        var last = Instant.MIN
        while (true) {
            val now = viewModel.now()
            val moment = viewModel.state.value.moment
            val wentBack = now < last
            if (moment != null && (now >= moment.validUntil || wentBack)) viewModel.onTimePassed()
            last = now
            showCountdown(viewModel.state.value.moment, now)
            delay(1000L - now.toEpochMilli() % 1000)
        }
    }

    private fun showCountdown(moment: HomeMoment?, now: Instant) {
        val left = moment?.nextAt?.let { (Duration.between(now, it).toMillis() + 999) / 1000 }
        val text = if (left == null) getString(R.string.countdown_missing) else {
            requireContext().formatCountdown(left.coerceAtLeast(0))
        }
        with(binding.countdown) {
            if (this.text.toString() == text) return
            val isSameLength = this.text.length == text.length
            this.text = text
            if (!isSameLength) shrinkToOneLine(SspR.dimen._36ssp)
        }
    }

    // ---- state ----

    private fun show(state: HomeUiState) {
        val moment = state.moment ?: return
        binding.sky.show(moment.sky, moment.sunProgress)
        showTop(state, moment)
        showDates(state)
        showPrayers(state, moment)
        showReading(state)
        state.goal?.let(::showGoal)
        showDaily(state)
        binding.offlineBanner.root.visibleIf(!state.isOnline && (state.times != null || state.daily != null))
    }

    /** The countdown, or in its place what is missing for it. It keeps its room either way. */
    private fun showTop(state: HomeUiState, moment: HomeMoment) = with(binding) {
        cityName.text = state.place?.nameIn(requireContext().appLocale.language) ?: getString(R.string.home_no_city)
        val needsCity = state.place == null
        val failed = !needsCity && state.timesError != null && (state.times == null || moment.nextAt == null)
        heroMessage.visibleIf(needsCity || failed)
        countdown.visibility = if (needsCity || failed) View.INVISIBLE else View.VISIBLE
        nextLabel.visibility = countdown.visibility
        if (needsCity) {
            heroMessageText.setText(R.string.home_needs_city)
            heroMessageButton.setText(R.string.home_choose_city)
            heroMessageButton.opens { Screens.city(requireContext()) }
        } else if (failed) {
            heroMessageText.setText(
                if (state.timesError == ApiError.NO_INTERNET) R.string.home_times_offline else R.string.home_times_failed
            )
            heroMessageButton.setText(R.string.action_try_again)
            heroMessageButton.onClick { viewModel.refresh() }
        }
        val nextAt = moment.nextAt
        nextLabel.text = if (nextAt == null || state.place == null) "" else {
            val time = nextAt.atZone(ZoneId.of(state.place.timezone)).toLocalTime()
            getString(
                R.string.home_next_at,
                getString(moment.fast?.label ?: moment.next?.label ?: R.string.prayer_sunrise),
                requireContext().formatTime("${time.hour}:${time.minute}"),
            )
        }
        nextLabel.shrinkToOneLine(SspR.dimen._12ssp)
        showCountdown(moment, viewModel.now())
    }

    /** "8 Rajab 1448 · 4 Poh 2083" in one line, or each date on its own line where that is too long. */
    private fun showDates(state: HomeUiState): Unit = with(binding.dates) {
        val hijri = state.hijri ?: return
        val desi = state.desi ?: return
        val context = requireContext()
        val first = getString(
            R.string.date_format,
            context.formatNumber(hijri.day),
            resources.getStringArray(R.array.hijri_months)[hijri.month - 1],
            context.formatNumber(hijri.year),
        )
        val second = getString(
            R.string.date_format,
            context.formatNumber(desi.day),
            resources.getStringArray(R.array.desi_months)[desi.month.ordinal],
            context.formatNumber(desi.year),
        )
        val oneLine = getString(R.string.dates_format, first, second)
        val room = resources.displayMetrics.widthPixels * TEXT_HALF - binding.nextLabel.marginStartPx() -
            paddingStart - paddingEnd
        text = if (paint.measureText(oneLine) <= room) oneLine else "$first\n$second"
    }

    private fun showPrayers(state: HomeUiState, moment: HomeMoment) {
        val context = requireContext()
        prayerCells.forEach { (prayer, cell) ->
            val isCurrent = prayer == moment.current
            val icon = cell.getChildAt(0) as ImageView
            val name = cell.getChildAt(1) as TextView
            val time = cell.getChildAt(2) as TextView
            time.text = context.prayerTime(state.times, prayer)
            cell.isSelected = isCurrent
            cell.setBackgroundResource(if (isCurrent) R.drawable.shape_prayer_on else 0)
            icon.imageTintList = ContextCompat.getColorStateList(context, if (isCurrent) R.color.icon_gold else R.color.ayah_mark)
            name.setTextColor(ContextCompat.getColor(context, if (isCurrent) R.color.on_brand else R.color.text_secondary))
            time.setTextColor(ContextCompat.getColor(context, if (isCurrent) R.color.on_brand else R.color.text_primary))
        }
    }

    private fun showReading(state: HomeUiState): Unit = with(binding) {
        val reading = state.continueReading
        continueCard.visibleIf(reading != null)
        if (reading == null) return
        continueTitle.text =
            getString(R.string.home_last_read, requireContext().surahName(reading.surah), requireContext().formatNumber(reading.ayah))
        continueArabic.text = reading.surah.nameArabic
        // In Urdu and Arabic the title already has the Arabic name.
        continueArabic.visibleIf(!requireContext().isArabicScript())
    }

    private fun showGoal(goal: DailyGoal) = with(binding) {
        val context = requireContext()
        goalRing.max = goal.target
        goalRing.setProgressCompat(goal.read.coerceAtMost(goal.target), false)
        goalCount.text = context.formatNumber(goal.read)
        goalTitle.text =
            getString(R.string.goal_progress, context.formatNumber(goal.read), context.formatNumber(goal.target))
        goalHint.text = if (goal.isReached) getString(R.string.goal_reached) else {
            getString(R.string.goal_left, context.formatNumber(goal.target - goal.read))
        }
    }

    private fun showDaily(state: HomeUiState) = with(binding) {
        val daily = state.daily
        val failed = daily == null && state.dailyError != null
        dailyError.root.visibleIf(failed)
        if (failed) {
            val isOffline = state.dailyError == ApiError.NO_INTERNET
            dailyError.stateIcon.setImageResource(if (isOffline) R.drawable.ic_wifi else R.drawable.ic_close)
            dailyError.stateTitle.setText(if (isOffline) R.string.offline_title else R.string.error_title)
            dailyError.stateMessage.setText(if (isOffline) R.string.offline_home_message else R.string.error_message)
        }
        // One that did not come while the others did leaves no empty card behind.
        ayahCard.visibleIf(!failed && (daily == null || daily.ayah != null))
        dailyTexts.visibleIf(!failed)
        ayahSkeleton.visibleIf(daily == null)
        duaSkeleton.visibleIf(daily == null)
        hadithSkeleton.visibleIf(daily == null)
        if (daily != null) showTexts(daily)
        ayahSave.setImageResource(if (state.isAyahSaved) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark)
        ayahSave.contentDescription = getString(if (state.isAyahSaved) R.string.action_unsave else R.string.action_save)
    }

    private fun showTexts(daily: DailyTexts) = with(binding) {
        val context = requireContext()
        ayahContent.visibleIf(daily.ayah != null)
        daily.ayah?.let { ayah ->
            ayahArabic.setTextIfNew(ayah.verse.arabic)
            ayahTranslation.setTranslation(daily.translation.orEmpty(), daily.translationLanguage)
            ayahReference.text = context.ayahReference(ayah.surah, ayah.verse.ayah)
        }
        duaCard.visibleIf(daily.dua != null)
        duaContent.visibleIf(daily.dua != null)
        daily.dua?.let { dua ->
            duaArabic.setTextIfNew(dua.arabic)
            duaText.setTranslation(dua.translation, "en")
        }
        hadithCard.visibleIf(daily.hadith != null)
        hadithContent.visibleIf(daily.hadith != null)
        daily.hadith?.let { hadith ->
            hadithText.setTranslation(hadith.english, "en")
            hadithSource.setTranslation(
                context.hadithReference(hadith), "en"
            )
        }
    }

    /** That one ayah, or a pause if it is being heard. */
    private fun playAyah() {
        val id = viewModel.state.value.daily?.ayah?.verse?.id ?: return
        if (player.state.value.track?.ayahId == id) player.toggle() else player.playAyah(viewModel.ayahReciterId, id)
    }

    private fun showAyahPlaying(state: PlayerState) = with(binding.ayahPlay) {
        val id = viewModel.state.value.daily?.ayah?.verse?.id
        val isPlaying = id != null && state.isPlaying && state.track?.ayahId == id
        setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        contentDescription = getString(if (isPlaying) R.string.audio_pause else R.string.action_play)
    }

    // ---- helpers ----

    private fun View.marginStartPx(): Int = (layoutParams as ViewGroup.MarginLayoutParams).marginStart

    private fun TextView.setTranslation(value: String, language: String) {
        setLanguage(language)
        setTextIfNew(value)
    }

    /** A long line, or a countdown of ten hours, gets smaller instead of reaching for the sun. */
    private fun TextView.shrinkToOneLine(@DimenRes fullSize: Int) {
        val full = resources.getDimension(fullSize)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, full)
        val room = resources.displayMetrics.widthPixels * TEXT_HALF - binding.nextLabel.marginStartPx()
        val needed = paint.measureText(text.toString())
        if (needed > room) setTextSize(TypedValue.COMPLEX_UNIT_PX, full * room / needed * 0.97f)
    }

    /** Once per screen: what is under the sky comes in from below. */
    private fun enterOnce() {
        val content = binding.prayersCard.parent as ViewGroup
        for (index in 1 until content.childCount) content.getChildAt(index).enter(index - 1)
    }

    private fun holdFirstFrame(view: View) {
        if (viewModel.state.value.isReady) return
        val deadline = SystemClock.uptimeMillis() + FIRST_FRAME_LIMIT_MS
        view.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val canDraw = viewModel.state.value.isReady || SystemClock.uptimeMillis() >= deadline
                if (canDraw) {
                    view.viewTreeObserver.removeOnPreDrawListener(this)
                    enterOnce()
                } else {
                    view.postInvalidateOnAnimation()
                }
                return canDraw
            }
        })
    }

    private companion object {
        const val FIRST_FRAME_LIMIT_MS = 500L

        /** The guideline of fragment_home that ends the text's half of the sky. */
        const val TEXT_HALF = 0.545f
    }
}
