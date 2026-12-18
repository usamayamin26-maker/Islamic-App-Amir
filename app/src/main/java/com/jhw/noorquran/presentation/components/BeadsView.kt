package com.jhw.noorquran.presentation.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.util.AttributeSet
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.formatNumber
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The ring of beads with the count in the middle, in the prototype's units: 270 wide. Up to [MOST_BEADS] each
 * count is a bead of its own; a longer target is shared out over [SHARED_BEADS].
 *
 * Every finger counts for itself when it is lifted: two thumbs that overlap are two counts, where a click
 * listener would see one. A finger that has moved away was scrolling.
 */
class BeadsView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var onCounted: () -> Unit = {}

    private val numberFont = ResourcesCompat.getFont(context, R.font.manrope_bold)
    private val wordFont = ResourcesCompat.getFont(context, R.font.ui_regular)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
    private val fingers = SparseArray<PointF>()
    private var count = 0
    private var target = 33
    private var number = ""
    private var ofTarget = ""

    init {
        isClickable = true
        isFocusable = true
    }

    fun show(count: Int, target: Int) {
        this.count = count
        this.target = target
        number = context.formatNumber(count)
        ofTarget = context.getString(R.string.tasbeeh_of, context.formatNumber(target))
        contentDescription = context.getString(R.string.tasbeeh_count, number, context.formatNumber(target))
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        super.onMeasure(widthMeasureSpec, widthMeasureSpec)

    override fun onDraw(canvas: Canvas) {
        val scale = width / SIZE
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(scale, scale)
        val beads = if (target <= MOST_BEADS) target else SHARED_BEADS
        val counted = if (beads == target) count else (count.toLong() * beads / target).toInt()
        val radius = min(9.5f, (PI * BEADS_AT / beads * 0.85).toFloat())
        repeat(beads) { index ->
            val angle = index * 2 * PI / beads - PI / 2
            fill(if (index < counted) R.color.accent else R.color.bead)
            canvas.drawCircle((cos(angle) * BEADS_AT).toFloat(), (sin(angle) * BEADS_AT).toFloat(), radius, paint)
        }
        fill(if (isPressed) R.color.brand_pressed else R.color.brand)
        canvas.drawCircle(0f, 0f, 94f, paint)
        fill(R.color.on_brand)
        paint.typeface = numberFont
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 58f
        val room = min(1f, 150f / paint.measureText(number))
        paint.textSize = 58f * room
        canvas.drawText(number, 0f, 12f, paint)
        fill(R.color.on_brand_caption)
        paint.typeface = wordFont
        paint.textSize = 15f
        canvas.drawText(ofTarget, 0f, 44f, paint)
    }

    private fun fill(@ColorRes color: Int) {
        paint.color = ContextCompat.getColor(context, color)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is what each finger calls
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index = event.actionIndex
        val id = event.getPointerId(index)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) fingers.clear()
                if (isOnRing(event.getX(index), event.getY(index))) {
                    fingers.put(id, PointF(event.getX(index), event.getY(index)))
                } else if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    return false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val start = fingers.get(id)
                fingers.remove(id)
                if (start != null && abs(start.x - event.getX(index)) <= slop && abs(start.y - event.getY(index)) <= slop) {
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> fingers.clear()
        }
        isPressed = fingers.size() > 0
        return true
    }

    /** The corners of the square around it are not the ring. */
    private fun isOnRing(x: Float, y: Float): Boolean {
        val fromMiddle = width / 2f
        return (x - fromMiddle) * (x - fromMiddle) + (y - fromMiddle) * (y - fromMiddle) <= fromMiddle * fromMiddle
    }

    override fun performClick(): Boolean {
        super.performClick()
        onCounted()
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Button::class.java.name
    }

    private companion object {
        const val SIZE = 270f
        const val BEADS_AT = 118f
        const val MOST_BEADS = 40
        const val SHARED_BEADS = 33
    }
}
