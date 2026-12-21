package com.jhw.noorquran.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.ColorUtils
import com.intuit.sdp.R as SdpR
import com.jhw.noorquran.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * A frame with a quiet lattice of eight-pointed stars between its background and its children. The stars
 * touch at their tips, so crosses appear between them. The lattice fades out towards the start, where the
 * text is.
 */
class PatternFrame @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lattice = Path()
    private var lineColor = ContextCompat.getColor(context, R.color.pattern_on_brand)
    private var cell = resources.getDimension(SdpR.dimen._32sdp)

    init {
        context.withStyledAttributes(attrs, R.styleable.PatternFrame) {
            lineColor = getColor(R.styleable.PatternFrame_patternColor, lineColor)
            cell = getDimension(R.styleable.PatternFrame_patternCell, cell)
        }
        paint.strokeWidth = resources.displayMetrics.density
        setWillNotDraw(false)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        prepare()
    }

    override fun onRtlPropertiesChanged(layoutDirection: Int) {
        super.onRtlPropertiesChanged(layoutDirection)
        prepare()
        invalidate()
    }

    private fun prepare() {
        lattice.reset()
        if (width == 0 || height == 0) return
        val isRtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        val clear = ColorUtils.setAlphaComponent(lineColor, Color.alpha(lineColor) / START_PART)
        val startX = if (isRtl) width.toFloat() else 0f
        paint.shader = LinearGradient(startX, 0f, width - startX, 0f, clear, lineColor, Shader.TileMode.CLAMP)
        // Whole stars from the end's edge inwards.
        var y = 0f
        while (y < height + cell) {
            var x = 0f
            while (x < width + cell) {
                val centerX = if (isRtl) x else width - x
                addStar(centerX, y, cell / 2)
                addStar(centerX, y, cell / 4)
                x += cell
            }
            y += cell
        }
    }

    private fun addStar(centerX: Float, centerY: Float, radius: Float) {
        for (corner in 0 until CORNERS) {
            val reach = if (corner % 2 == 0) radius else radius * INNER_PART
            val x = centerX + reach * cos(corner * STEP).toFloat()
            val y = centerY + reach * sin(corner * STEP).toFloat()
            if (corner == 0) lattice.moveTo(x, y) else lattice.lineTo(x, y)
        }
        lattice.close()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(lattice, paint)
    }

    private companion object {
        const val CORNERS = 16
        const val STEP = 2 * Math.PI / CORNERS

        /** Two squares, one turned by 45 degrees: cos 45 / cos 22.5. */
        const val INNER_PART = 0.765f

        /** At the start the lines have a fifth of their strength. */
        const val START_PART = 5
    }
}
