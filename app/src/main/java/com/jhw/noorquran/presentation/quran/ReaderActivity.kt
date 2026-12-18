package com.jhw.noorquran.presentation.quran

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityReaderBinding
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.domain.view_models.ReaderContent
import com.jhw.noorquran.domain.view_models.ReaderSettings
import com.jhw.noorquran.domain.view_models.ReaderTarget
import com.jhw.noorquran.domain.view_models.ReaderUiState
import com.jhw.noorquran.domain.view_models.ReaderViewModel
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.adapters.ReaderAdapter
import com.jhw.noorquran.presentation.adapters.ReaderFooter
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.MiniPlayer
import com.jhw.noorquran.presentation.components.ayahCount
import com.jhw.noorquran.presentation.components.ayahReference
import com.jhw.noorquran.presentation.components.shareTextOf
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.components.showError
import com.jhw.noorquran.presentation.components.showHeaderIcon
import com.jhw.noorquran.presentation.components.showSpinner
import com.jhw.noorquran.presentation.components.showSubtitle
import com.jhw.noorquran.presentation.components.surahDetails
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.utils.JuzMap
import com.jhw.noorquran.utils.ReadTimer
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.copyWithConfirmation
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.gone
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/** One surah, or one juz. The ViewModel knows the place; this screen finds it and reports where it has gone. */
class ReaderActivity : BaseActivity<ActivityReaderBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityReaderBinding = ActivityReaderBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: ReaderViewModel by viewModel()
    private val player: PlayerConnection by inject()
    private val miniPlayer by lazy { MiniPlayer(binding.mini, player) }
    private val adapter = ReaderAdapter(::showAyahSheet)
    private val places by lazy { ReaderPlaces(binding.ayahs, adapter) }
    private val readTimer = ReadTimer()

    private var shownContent: ReaderContent? = null
    private var shownSettings: ReaderSettings? = null
    private var settingsSheet: ReaderSettingsSheet? = null
    private var ayahSheet: BottomSheetDialog? = null

    /** What is recited ayah by ayah, in this surah or another. */
    private var playing: Track? = null

    /** The list goes along with the recitation, until the person scrolls. */
    private var isFollowing = false

    override fun setupViews(): Unit = with(binding) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        header.setUp(R.string.nav_quran, ::finish)
        lifecycle.addObserver(player)
        mini.root.applyNavigationBarBottomPadding()
        toPlaying.onClick(0) { follow() }
        header.headerIconFirst.showHeaderIcon(R.drawable.ic_headphones, R.string.ayah_play, ::onHeadphones)
        header.headerIconSecond.showHeaderIcon(R.drawable.ic_text_size, R.string.reader_settings, ::showSettings)
        ayahs.applyNavigationBarBottomPadding()
        ayahs.itemAnimator = null
        ayahs.adapter = adapter
        ayahs.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState != RecyclerView.SCROLL_STATE_DRAGGING || !isFollowing) return
                isFollowing = false
                showToPlaying()
            }

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0 && !places.isMoving) reportPlace()
            }
        })
        showPage(style(viewModel.state.value.settings))
    }

    override fun onStart() {
        super.onStart()
        viewModel.refreshSettings()
    }

    override fun observeState() {
        viewModel.state.collectState(::show)
        viewModel.download.collectState { settingsSheet?.show(it) }
        viewModel.reciter.collectState { settingsSheet?.show(it) }
        player.state.collectState(::showPlayer)
        lifecycleScope.launch {
            // RESUMED: the seconds count only with the app in front.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                readTimer.pause()
                while (true) {
                    if (!places.isMoving) viewModel.onAyahsRead(readTimer.onVisible(places.readable(), SystemClock.elapsedRealtime()))
                    delay(READ_CHECK_MS)
                }
            }
        }
    }

    private fun show(state: ReaderUiState) = with(binding) {
        val isOtherContent = state.content !== shownContent
        val isOtherLook = shownSettings?.copy(translations = state.settings.translations) != state.settings
        if (isOtherLook) showPage(style(state.settings))
        if (isOtherContent || isOtherLook) {
            val content = state.content
            val isSameText = content != null && content.target == shownContent?.target
            val anchor = if (isSameText) places.anchor() else null
            if (content != null) {
                adapter.show(
                    ReaderItem.list(content, state.settings.isPageView),
                    style(state.settings), content.translations, footer(content),
                )
                if (anchor != null) places.moveTo(anchor) else viewModel.place?.let(places::open)
            }
            shownContent = content
            shownSettings = state.settings
        }
        adapter.showSaved(state.savedKeys)
        showToPlaying()
        ayahs.visibleIf(state.content != null)
        loading.root.showSpinner(state.isLoading)
        notice.visibleIf(state.isTranslationMissing)
        if (state.error == null) this.state.root.gone() else {
            this.state.showError(state.error, R.string.quran_offline_message, viewModel::load)
        }
        showTitle(state)
        settingsSheet?.show(state.settings)
    }

    /** The colours of the page, also behind and on both system bars. */
    private fun showPage(style: ReaderStyle) = with(binding) {
        window.setBackgroundDrawable(ColorDrawable(style.page))
        setNavigationBarGround(style.page)
        root.setBackgroundColor(style.page)
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !style.isDark
            isAppearanceLightNavigationBars = !style.isDark
        }
        header.headerTitle.setTextColor(style.text)
        header.headerSubtitle.setTextColor(style.quiet)
        val tint = ColorStateList.valueOf(style.text)
        listOf(header.backButton.root, header.headerIconFirst, header.headerIconSecond).forEach { it.imageTintList = tint }
        state.stateTitle.setTextColor(style.text)
        state.stateMessage.setTextColor(style.quiet)
    }

    private fun style(settings: ReaderSettings) = ReaderStyle.of(this, settings.page, settings.arabicSize)

    private fun showTitle(state: ReaderUiState) = with(binding.header) {
        val juz = state.target.juz
        val surah = state.content?.sections?.find { it.surah.number == viewModel.place?.surah }?.surah
            ?: state.surah
        headerTitle.text = if (juz != null) getString(R.string.juz_title, formatNumber(juz)) else surah?.let(::surahName).orEmpty()
        showSubtitle(
            when {
                surah == null -> ""
                juz == null -> surahDetails(surah)
                else -> getString(R.string.details_two, surahName(surah), ayahCount(surah.versesCount))
            }
        )
    }

    // ---- listening ----

    private fun showPlayer(state: PlayerState) {
        miniPlayer.show(state)
        val track = state.track?.takeIf { !it.isWholeSurah }
        val isPlayingHere = track != null && isHere(track) && state.isPlaying
        binding.header.headerIconFirst.setImageResource(if (isPlayingHere) R.drawable.ic_pause else R.drawable.ic_headphones)
        binding.header.headerIconFirst.contentDescription =
            getString(if (isPlayingHere) R.string.audio_pause else R.string.ayah_play)
        if (track == playing) return
        val last = playing
        playing = track
        adapter.showPlaying(track?.ayahId)
        if (isFollowing && track != null) {
            val hasGoneOn = last != null && isHere(last) && !isHere(track) && viewModel.state.value.target.juz == null
            if (hasGoneOn) viewModel.open(ReaderTarget(track.surah)) else if (isHere(track)) track.ayahId?.let(places::follow)
        }
        showToPlaying()
    }

    private fun isHere(track: Track): Boolean {
        val content = viewModel.state.value.content ?: return false
        val id = track.ayahId ?: return content.sections.any { it.surah.number == track.surah && it.bismillah != null }
        return adapter.positionOf(id) >= 0
    }

    private fun showToPlaying() {
        val track = playing
        binding.toPlaying.visibleIf(!isFollowing && track?.ayahId != null && isHere(track))
    }

    private fun follow() {
        isFollowing = true
        playing?.ayahId?.let(places::follow)
        showToPlaying()
    }

    /** Pauses what is recited on this page and goes on with it, or begins with the ayah at the top. */
    private fun onHeadphones() {
        val track = playing
        if (track != null && isHere(track)) player.toggle() else viewModel.place?.let(::playFrom)
    }

    private fun playFrom(id: AyahId) {
        isFollowing = true
        player.playAyahs(viewModel.ayahReciterId, id)
        showToPlaying()
    }

    private fun reportPlace() {
        val id = places.reading() ?: return
        val isOtherSurah = id.surah != viewModel.place?.surah
        viewModel.onPlaceChanged(id)
        if (isOtherSurah) showTitle(viewModel.state.value)
    }

    private fun footer(content: ReaderContent): ReaderFooter {
        val juz = content.target.juz
        fun juzName(number: Int) = number.takeIf { it in 1..JuzMap.COUNT }?.let { getString(R.string.juz_title, formatNumber(it)) }
        val previous = if (juz != null) juzName(juz - 1) else content.previous?.let(::surahName)
        val next = if (juz != null) juzName(juz + 1) else content.next?.let(::surahName)
        fun open(step: Int) = viewModel.open(
            if (juz != null) ReaderTarget(content.target.surah, juz + step) else ReaderTarget(content.target.surah + step)
        )
        return ReaderFooter(
            previous = previous?.let { getString(R.string.reader_previous, it) },
            next = next?.let { getString(R.string.reader_next, it) },
            onPrevious = { open(-1) },
            onNext = { open(1) },
        )
    }

    // ---- sheets ----

    private fun showSettings() {
        if (settingsSheet?.dialog?.isShowing == true) return
        viewModel.loadReciter()
        settingsSheet = ReaderSettingsSheet(
            context = this,
            viewModel = viewModel,
            player = player,
            onReciters = { Screens.open(this, Screens.reciters(this, isForAyahs = true)) },
            onTranslations = { Screens.open(this, Screens.translations(this)) },
        ).also { sheet ->
            sheet.show(viewModel.reciter.value)
            sheet.show(viewModel.download.value)
            sheet.dialog.setOnDismissListener { settingsSheet = null }
            sheet.dialog.show()
        }
    }

    private fun showAyahSheet(ayah: Ayah, surah: Surah) {
        if (ayahSheet?.isShowing == true) return
        val isSaved = ayah.verseKey in viewModel.state.value.savedKeys
        ayahSheet = ayahSheet(this, ayahReference(surah, ayah.ayah), ayah.arabic, isSaved) { action ->
            when (action) {
                AyahAction.PLAY -> playFrom(ayah.id)
                AyahAction.WORDS -> Screens.open(this, Screens.words(this, ayah.id))
                AyahAction.TAFSIR -> Screens.open(this, Screens.tafsir(this, ayah.id))
                AyahAction.SAVE -> viewModel.onSaveClicked(ayah, surah)
                AyahAction.COPY -> copy(ayah, surah)
                AyahAction.SHARE -> {
                    val translation = shownContent?.translations.orEmpty().firstOrNull { ayah.translations[it.key] != null }
                    val text = shareTextOf(ayah, surah, translation?.let { ayah.translations[it.key] }, translation?.languageTag ?: "en")
                    Screens.open(this, Screens.shareCard(this, text))
                }
            }
        }.also { it.show() }
    }

    private fun copy(ayah: Ayah, surah: Surah) {
        val translations = shownContent?.translations.orEmpty().mapNotNull { ayah.translations[it.key] }
        val text = getString(
            R.string.ayah_copy_format, ayah.arabic, translations.joinToString("\n\n"), ayahReference(surah, ayah.ayah)
        )
        copyWithConfirmation(text, getString(R.string.ayah_copied))
    }

    override fun onDestroy() {
        ayahSheet?.dismiss()
        settingsSheet?.dialog?.dismiss()
        super.onDestroy()
    }

    companion object {
        private const val READ_CHECK_MS = 250L

        fun surah(context: Context, surah: Int, ayah: Int): Intent = Intent(context, ReaderActivity::class.java)
            .putExtra(ReaderViewModel.KEY_SURAH, surah)
            .putExtra(ReaderViewModel.KEY_AYAH, ayah)

        fun juz(context: Context, juz: Int): Intent = Intent(context, ReaderActivity::class.java)
            .putExtra(ReaderViewModel.KEY_JUZ, juz)
    }
}
