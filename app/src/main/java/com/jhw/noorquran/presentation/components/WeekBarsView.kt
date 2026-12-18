package com.jhw.noorquran.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.intuit.sdp.R as SdpR
import com.intuit.ssp.R as SspR
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.formatDate
import com.jhw.noorquran.utils.formatNumber
import java.time.LocalDate

/** Seven days as bars, today last and in amber, each with its number above and its weekday below. */
class WeekBarsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val numberFont = ResourcesCompat.getFont(context, R.font.manrope_semi_bold)
    private val dayFont = ResourcesCompat.getFont(context, R.font.ui_semi_bold)
    private val numberSize = resources.getDimension(SspR.dimen._9ssp)
    private val room = resources.getDimension(SdpR.dimen._4sdp)
    private val radius = resources.getDimension(SdpR.dimen._6sdp)
    private val line = resources.getDimension(SdpR.dimen._1sdp)
    private val dashes = DashPathEffect(floatArrayOf(room, room * 0.75f), 0f)

    private var values: List<Int> = emptyList()
    private var targets: List<Int> = emptyList()
    private var days: List<String> = emptyList()

    private var today: LocalDate? = null

    /** [targets] draws the line each day had to reach; empty: none. */
    fun show(values: List<Int>, today: LocalDate, targets: List<Int> = emptyList()) {
        if (values == this.values && targets == this.targets && today == this.today) return
        this.today = today
        this.values = values
        this.targets = targets
        val dates = values.indices.map { today.minusDays((values.lastIndex - it).toLong()) }
        days = dates.map { context.formatDate(it, "EEE") }
        contentDescription = dates.mapIndexed { index, date ->
            context.getString(R.string.weekday_date, context.formatDate(date, "EEEE"), context.formatNumber(values[index]))
        }.joinToString(", ")
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (values.isEmpty()) return
        val column = width.toFloat() / values.size
        val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
        paint.textAlign = Paint.Align.CENTER

        // The days' names share one size, so that the longest still fits its column.
        paint.typeface = dayFont
        paint.textSize = numberSize
        val widest = days.maxOf(paint::measureText)
        val daySize = numberSize * minOf(1f, (column - room) / widest)
        paint.textSize = daySize
        val dayMetrics = paint.fontMetrics
        paint.typeface = numberFont
        paint.textSize = numberSize
        val top = -paint.fontMetrics.ascent + room
        val bottom = height - (dayMetrics.descent - dayMetrics.ascent) - room
        val most = (values + targets).max().coerceAtLeast(1)

        values.forEachIndexed { index, value ->
            val centre = column * (if (isRtl) values.lastIndex - index else index) + column / 2
            val barTop = bottom - (bottom - top) * value / most
            val targetY = targets.getOrNull(index)?.let { bottom - (bottom - top) * it / most }
            // A number the target's line would cross stands on the line instead.
            val isCrossed = targetY != null && targetY < barTop - line && targetY > barTop - room - numberSize
            val numberY = (if (isCrossed) targetY else barTop) - room
            val half = (column / 2 - room).coerceAtMost(radius * 3)
            paint.style = Paint.Style.FILL
            paint.color = ContextCompat.getColor(context, if (index == values.lastIndex) R.color.accent else R.color.brand)
            // A day without anything is a thin line, not a hole.
            val barHeight = (bottom - barTop).coerceAtLeast(line * 2)
            val corner = minOf(radius, barHeight / 2)
            canvas.drawRoundRect(centre - half, bottom - barHeight, centre + half, bottom, corner, corner, paint)
            paint.color = ContextCompat.getColor(context, R.color.text_secondary)
            paint.typeface = numberFont
            paint.textSize = numberSize
            canvas.drawText(context.formatNumber(value), centre, numberY, paint)
            paint.typeface = dayFont
            paint.textSize = daySize
            canvas.drawText(days[index], centre, height - dayMetrics.descent, paint)
            targetY?.let { y ->
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = line
                paint.pathEffect = dashes
                paint.color = ContextCompat.getColor(context, R.color.goal_line)
                canvas.drawLine(centre - column / 2, y, centre + column / 2, y, paint)
                paint.pathEffect = null
            }
        }
        paint.style = Paint.Style.FILL
    }
}
