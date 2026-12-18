package com.jhw.noorquran.presentation.quran

import android.view.ViewTreeObserver
import androidx.core.view.children
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.presentation.adapters.ReaderAdapter
import kotlin.math.roundToInt

/**
 * Which ayahs are where on the reader's screen, in both views: an ayah is a row of its own, or some lines
 * of a page's text.
 */
class ReaderPlaces(private val list: RecyclerView, private val adapter: ReaderAdapter) {

    /** [top] and [bottom] in the list's own pixels: above its upper edge is negative. */
    data class OnScreen(val id: AyahId, val top: Int, val bottom: Int)

    /** A place to come back to after everything got another size: pixels below the edge, or the part above it. */
    data class Anchor(val id: AyahId, val top: Int, val hiddenPart: Float)

    private val layoutManager get() = list.layoutManager as LinearLayoutManager

    /** True while the list is being put somewhere: what passes by then was not read. */
    var isMoving = false
        private set

    fun onScreen(): List<OnScreen> = list.children
        .map { list.getChildViewHolder(it) }
        .filterIsInstance<ReaderAdapter.TextHolder>()
        .sortedBy { it.itemView.top }
        .flatMap { holder -> ayahsOf(holder) }
        .filter { it.bottom > 0 && it.top < list.height }
        .toList()

    private fun ayahsOf(holder: ReaderAdapter.TextHolder): List<OnScreen> {
        val item = adapter.items.getOrNull(holder.bindingAdapterPosition) as? ReaderItem.Text ?: return emptyList()
        val row = holder.itemView
        if (!item.isPage) return listOf(OnScreen(item.ayahs.single().id, row.top, row.bottom))
        val layout = holder.arabic.layout ?: return emptyList()
        val textTop = row.top + holder.arabic.totalPaddingTop
        return item.flow.spans.map { span ->
            OnScreen(
                id = span.id,
                top = textTop + layout.getLineTop(layout.getLineForOffset(span.start)),
                bottom = textTop + layout.getLineBottom(layout.getLineForOffset(span.end - 1)),
            )
        }
    }

    /** The ayah being read: the first one that is more than a sliver at the top, or the last one at the very end. */
    fun reading(): AyahId? {
        val ayahs = onScreen()
        if (!list.canScrollVertically(1)) return ayahs.lastOrNull()?.id
        return (ayahs.firstOrNull { it.bottom > list.height * SLIVER } ?: ayahs.lastOrNull())?.id
    }

    /** Whole, or filling half of the screen if it is longer than that. */
    fun readable(): Set<AyahId> = onScreen().filter { ayah ->
        val visible = ayah.bottom.coerceAtMost(list.height) - ayah.top.coerceAtLeast(0)
        visible >= minOf(ayah.bottom - ayah.top, list.height / 2)
    }.map { it.id }.toSet()

    fun anchor(): Anchor? = onScreen().firstOrNull()?.let { first ->
        Anchor(first.id, first.top, (-first.top).coerceAtLeast(0) / (first.bottom - first.top).coerceAtLeast(1).toFloat())
    }

    /** With what stands above a surah's first ayah. */
    fun open(id: AyahId) {
        val position = adapter.positionOf(id).coerceAtLeast(0)
        val item = adapter.items.getOrNull(position) as? ReaderItem.Text
        val hasHeader = item?.flow?.spans?.first()?.id == id && adapter.items.getOrNull(position - 1) is ReaderItem.Header
        if (hasHeader) layoutManager.scrollToPositionWithOffset(position - 1, 0) else moveTo(Anchor(id, 0, 0f))
    }

    /** Before the next frame is drawn, so nothing is seen jumping. */
    fun moveTo(anchor: Anchor) {
        val position = adapter.positionOf(anchor.id)
        if (position < 0) return
        isMoving = true
        layoutManager.scrollToPositionWithOffset(position, anchor.top.coerceAtLeast(0))
        list.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (list.isLayoutRequested) return true // not laid out in this pass
                list.viewTreeObserver.removeOnPreDrawListener(this)
                // Only now are the new heights known.
                val ayah = list.children.map { list.getChildViewHolder(it) }
                    .filterIsInstance<ReaderAdapter.TextHolder>().flatMap { ayahsOf(it) }.find { it.id == anchor.id }
                val wanted = if (anchor.top >= 0) anchor.top else {
                    -(anchor.hiddenPart * ((ayah?.bottom ?: 0) - (ayah?.top ?: 0))).roundToInt()
                }
                val distance = if (ayah == null) 0 else ayah.top - wanted
                if (distance != 0) list.scrollBy(0, distance)
                isMoving = false
                return distance == 0
            }
        })
        list.invalidate()
    }

    /** Brings the ayah that is being recited near the top, unless it can already be read as it stands. */
    fun follow(id: AyahId) {
        val room = list.height - list.paddingBottom
        val lead = (room * LEAD).roundToInt()
        val ayah = onScreen().find { it.id == id } ?: return moveTo(Anchor(id, lead, 0f))
        val isInView = ayah.top >= 0 && (ayah.bottom <= room || ayah.top <= lead)
        if (!isInView) list.smoothScrollBy(0, ayah.top - lead)
    }

    private companion object {
        const val SLIVER = 0.12f
        const val LEAD = 0.15f
    }
}
