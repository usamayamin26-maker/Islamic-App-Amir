package com.jhw.noorquran.presentation.adapters

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.databinding.ItemAyahBinding
import com.jhw.noorquran.databinding.ItemAyahFlowBinding
import com.jhw.noorquran.databinding.ItemReaderFooterBinding
import com.jhw.noorquran.databinding.ItemReaderHeaderBinding
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.presentation.components.ayahCount
import com.jhw.noorquran.presentation.components.isArabicScript
import com.jhw.noorquran.presentation.components.surahName
import com.jhw.noorquran.presentation.quran.ReaderItem
import com.jhw.noorquran.presentation.quran.ReaderStyle
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setAyahSize
import com.jhw.noorquran.utils.setLanguage
import com.jhw.noorquran.utils.visibleIf

/** The buttons after the last ayah; null: there is nothing on that side. */
class ReaderFooter(val previous: String?, val next: String?, val onPrevious: () -> Unit, val onNext: () -> Unit)

/**
 * A surah or a juz. Every ayah is given to its TextView as [com.jhw.noorquran.utils.AyahText] makes it;
 * only the colour and size of the number behind it are set here.
 */
class ReaderAdapter(
    private val onAyahClick: (Ayah, Surah) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    var items: List<ReaderItem> = emptyList()
        private set
    private var style: ReaderStyle? = null
    private var translations: List<QuranTranslation> = emptyList()
    private var footer = ReaderFooter(null, null, {}, {})
    private var savedKeys: Set<String> = emptySet()
    private var playing: AyahId? = null

    /** Everything at once: the screen then puts itself back where it was. */
    @SuppressLint("NotifyDataSetChanged")
    fun show(items: List<ReaderItem>, style: ReaderStyle, translations: List<QuranTranslation>, footer: ReaderFooter) {
        this.items = items
        this.style = style
        this.translations = translations
        this.footer = footer
        notifyDataSetChanged()
    }

    fun showSaved(keys: Set<String>) {
        val changed = (keys - savedKeys) + (savedKeys - keys)
        savedKeys = keys
        changed.mapNotNull(AyahId::of).map(::positionOf).filter { it >= 0 }.distinct()
            .forEach { notifyItemChanged(it, SAVED_CHANGED) }
    }

    /** The ayah that is being recited gets a ground of its own. */
    fun showPlaying(id: AyahId?) {
        if (id == playing) return
        val changed = listOfNotNull(playing, id)
        playing = id
        changed.map(::positionOf).filter { it >= 0 }.distinct().forEach { notifyItemChanged(it, PLAYING_CHANGED) }
    }

    fun positionOf(id: AyahId): Int = items.indexOfFirst { it is ReaderItem.Text && it.contains(id) }

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int = when (val item = items[position]) {
        is ReaderItem.Header -> HEADER
        is ReaderItem.Text -> if (item.isPage) PAGE else AYAH
        ReaderItem.Footer -> FOOTER
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            HEADER -> HeaderHolder(ItemReaderHeaderBinding.inflate(inflater, parent, false))
            AYAH -> AyahHolder(ItemAyahBinding.inflate(inflater, parent, false))
            PAGE -> PageHolder(ItemAyahFlowBinding.inflate(inflater, parent, false))
            else -> FooterHolder(ItemReaderFooterBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val style = style ?: return
        when (holder) {
            is HeaderHolder -> holder.bind(items[position] as ReaderItem.Header, style)
            is AyahHolder -> holder.bind(items[position] as ReaderItem.Text, style)
            is PageHolder -> holder.bind(items[position] as ReaderItem.Text, style)
            is FooterHolder -> holder.bind()
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: List<Any>) {
        val item = items[position]
        when {
            payloads.isEmpty() || item !is ReaderItem.Text -> onBindViewHolder(holder, position)
            holder is AyahHolder -> {
                holder.bindSaved(item.ayahs.single())
                holder.bindPlaying(item)
            }
            holder is PageHolder -> holder.bindPlaying(item)
        }
    }

    private fun TextView.showAyahs(item: ReaderItem.Text, style: ReaderStyle) {
        val text = SpannableString(item.flow.text)
        item.flow.spans.forEach { span ->
            text.setSpan(ForegroundColorSpan(style.mark), span.markStart, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(RelativeSizeSpan(MARK_SIZE), span.markStart, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        setText(text, TextView.BufferType.SPANNABLE)
    }

    /** Holds the TextView in which the ayahs stand, for [com.jhw.noorquran.presentation.quran.ReaderPlaces]. */
    abstract class TextHolder(root: android.view.View, val arabic: TextView) : RecyclerView.ViewHolder(root)

    inner class AyahHolder(private val binding: ItemAyahBinding) : TextHolder(binding.root, binding.ayahArabic) {
        private var shown: ReaderStyle? = null
        private var languages: List<String> = emptyList()

        fun bind(item: ReaderItem.Text, style: ReaderStyle) = with(binding) {
            if (shown != style) applyStyle(style)
            val ayah = item.ayahs.single()
            ayahArabic.showAyahs(item, style)
            val texts = listOf(ayahFirst, ayahSecond)
            if (languages != translations.map { it.languageTag }) {
                languages = translations.map { it.languageTag }
                texts.zip(languages).forEach { (view, language) -> view.setLanguage(language) }
            }
            texts.forEachIndexed { index, view ->
                val text = translations.getOrNull(index)?.let { ayah.translations[it.key] }
                view.visibleIf(text != null)
                view.text = text
            }
            bindSaved(ayah)
            bindPlaying(item)
            root.onClick(button = "ayah_item") { onAyahClick(ayah, item.surah) }
        }

        fun bindSaved(ayah: Ayah) = binding.ayahSaved.visibleIf(ayah.verseKey in savedKeys)

        fun bindPlaying(item: ReaderItem.Text) {
            val isPlaying = playing?.let(item::contains) == true
            binding.root.setBackgroundColor(if (isPlaying) style?.playing ?: Color.TRANSPARENT else Color.TRANSPARENT)
        }

        private fun applyStyle(style: ReaderStyle) = with(binding) {
            shown = style
            val above = root.resources.getDimensionPixelSize(SdpR.dimen._8sdp)
            ayahArabic.setAyahSize(style.arabicSizePx, extraTop = above)
            ayahArabic.setTextColor(style.text)
            ayahFirst.setTextColor(style.quiet)
            ayahSecond.setTextColor(style.quiet)
            ayahSavedText.setTextColor(style.quiet)
            ayahSavedIcon.imageTintList = ColorStateList.valueOf(style.quiet)
            ayahLine.setBackgroundColor(style.line)
        }
    }

    inner class PageHolder(private val binding: ItemAyahFlowBinding) : TextHolder(binding.root, binding.root) {
        private var touched: Int? = null
        private var ground: BackgroundColorSpan? = null

        @SuppressLint("ClickableViewAccessibility") // the touch only says where; the click does the work
        fun bind(item: ReaderItem.Text, style: ReaderStyle) = with(binding.root) {
            setAyahSize(style.arabicSizePx)
            setTextColor(style.text)
            showAyahs(item, style)
            bindPlaying(item)
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_UP) touched = (view as TextView).getOffsetForPosition(event.x, event.y)
                false
            }
            onClick(button = "ayah_item") {
                val at = item.flow.spans.indexOfFirst { span -> (touched ?: 0) <= span.end }.coerceAtLeast(0)
                touched = null
                onAyahClick(item.ayahs[at], item.surah)
            }
        }

        /** The ground lies behind the ayah's own words, inside the text. */
        fun bindPlaying(item: ReaderItem.Text) {
            val text = binding.root.text as? Spannable ?: return
            ground?.let(text::removeSpan)
            ground = null
            val span = item.flow.spans.find { it.id == playing } ?: return
            ground = BackgroundColorSpan(style?.playing ?: return).also {
                text.setSpan(it, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    inner class HeaderHolder(private val binding: ItemReaderHeaderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: ReaderItem.Header, style: ReaderStyle) = with(binding) {
            val context = root.context
            readerSurahArabic.visibleIf(item.showsName)
            readerSurahArabic.text = item.surah.nameArabic
            readerSurahArabic.setTextColor(style.text)
            readerSurahName.visibleIf(item.showsName)
            val count = context.ayahCount(item.surah.versesCount)
            readerSurahName.text = if (context.isArabicScript()) count else {
                context.getString(com.jhw.noorquran.R.string.details_two, context.surahName(item.surah), count)
            }
            readerSurahName.setTextColor(style.quiet)
            readerBismillah.visibleIf(item.bismillah != null)
            readerBismillah.text = item.bismillah
            readerBismillah.setAyahSize(style.arabicSizePx)
            readerBismillah.setTextColor(style.text)
        }
    }

    inner class FooterHolder(private val binding: ItemReaderFooterBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind() = with(binding) {
            buttonPrevious.visibility = if (footer.previous == null) android.view.View.INVISIBLE else android.view.View.VISIBLE
            buttonPrevious.text = footer.previous
            buttonPrevious.onClick { footer.onPrevious() }
            buttonNext.visibility = if (footer.next == null) android.view.View.INVISIBLE else android.view.View.VISIBLE
            buttonNext.text = footer.next
            buttonNext.onClick { footer.onNext() }
        }
    }

    private companion object {
        const val HEADER = 0
        const val AYAH = 1
        const val PAGE = 2
        const val FOOTER = 3
        const val MARK_SIZE = 0.8f
        const val SAVED_CHANGED = "saved"
        const val PLAYING_CHANGED = "playing"
    }
}
