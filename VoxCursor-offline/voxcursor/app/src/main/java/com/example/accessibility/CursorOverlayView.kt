package com.example.accessibility

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.animation.DecelerateInterpolator

class CursorOverlayView(context: Context) : View(context) {

    private var cursorX: Float = 540f
    private var cursorY: Float = 960f
    private var cursorRadiusPx: Float = 48f
    private var isListeningActive: Boolean = false

    private var tapPulseX: Float = 0f
    private var tapPulseY: Float = 0f
    private var tapPulseProgress: Float = 1f
    private var tapPulseColor: Int = Color.parseColor("#FBBF24")

    private var swipeStartX: Float = 0f
    private var swipeStartY: Float = 0f
    private var swipeEndX: Float = 0f
    private var swipeEndY: Float = 0f
    private var swipeProgress: Float = 1f

    private var tapAnimator: ValueAnimator? = null
    private var swipeAnimator: ValueAnimator? = null

    private val density = resources.displayMetrics.density

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val pointerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
    }

    private val swipePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#34D399")
    }

    private val pointerPath = Path()

    fun updateCursor(xPx: Float, yPx: Float, sizeDp: Float, isListening: Boolean) {
        cursorX = xPx
        cursorY = yPx
        cursorRadiusPx = (sizeDp * density) * 0.5f
        isListeningActive = isListening
        invalidate()
    }

    fun triggerTapPulse(xPx: Float, yPx: Float, isDouble: Boolean) {
        tapPulseX = xPx
        tapPulseY = yPx
        tapPulseColor = if (isDouble) {
            Color.parseColor("#34D399")
        } else {
            Color.parseColor("#FBBF24")
        }
        tapAnimator?.cancel()
        tapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                tapPulseProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun triggerSwipeTrail(startX: Float, startY: Float, endX: Float, endY: Float) {
        swipeStartX = startX
        swipeStartY = startY
        swipeEndX = endX
        swipeEndY = endY
        swipeAnimator?.cancel()
        swipeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 480L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                swipeProgress = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val primaryColor = if (isListeningActive) {
            Color.parseColor("#22D3EE")
        } else {
            Color.parseColor("#94A3B8")
        }

        // Draw active swipe trajectory
        if (swipeProgress < 1f) {
            val alpha = ((1f - swipeProgress) * 230).toInt().coerceIn(0, 255)
            swipePaint.alpha = alpha
            val curEndX = swipeStartX + (swipeEndX - swipeStartX) * swipeProgress.coerceAtMost(0.75f) / 0.75f
            val curEndY = swipeStartY + (swipeEndY - swipeStartY) * swipeProgress.coerceAtMost(0.75f) / 0.75f
            canvas.drawLine(swipeStartX, swipeStartY, curEndX, curEndY, swipePaint)
            canvas.drawCircle(curEndX, curEndY, 8f * density, swipePaint)
        }

        // Draw tap ripple ring
        if (tapPulseProgress < 1f) {
            val alpha = ((1f - tapPulseProgress) * 240).toInt().coerceIn(0, 255)
            pulsePaint.color = tapPulseColor
            pulsePaint.alpha = alpha
            val radius = cursorRadiusPx * (0.8f + tapPulseProgress * 1.9f)
            canvas.drawCircle(tapPulseX, tapPulseY, radius, pulsePaint)
        }

        // Outer subtle glow
        haloPaint.color = primaryColor
        haloPaint.alpha = if (isListeningActive) 55 else 30
        canvas.drawCircle(cursorX, cursorY, cursorRadiusPx * 1.35f, haloPaint)

        // Precision reticle ring
        ringPaint.color = primaryColor
        ringPaint.alpha = 235
        canvas.drawCircle(cursorX, cursorY, cursorRadiusPx, ringPaint)

        // Crosshair ticks
        val tickInner = cursorRadiusPx * 0.55f
        val tickOuter = cursorRadiusPx * 1.2f
        canvas.drawLine(cursorX - tickOuter, cursorY, cursorX - tickInner, cursorY, ringPaint)
        canvas.drawLine(cursorX + tickInner, cursorY, cursorX + tickOuter, cursorY, ringPaint)
        canvas.drawLine(cursorX, cursorY - tickOuter, cursorX, cursorY - tickInner, ringPaint)
        canvas.drawLine(cursorX, cursorY + tickInner, cursorX, cursorY + tickOuter, ringPaint)

        // Center pinpoint
        canvas.drawCircle(cursorX, cursorY, 3.5f * density, corePaint)

        // Crisp pointer tip anchored at exact (cursorX, cursorY)
        pointerPath.reset()
        pointerPath.moveTo(cursorX, cursorY)
        pointerPath.lineTo(cursorX + 14f * density, cursorY + 9f * density)
        pointerPath.lineTo(cursorX + 6f * density, cursorY + 11f * density)
        pointerPath.lineTo(cursorX + 3f * density, cursorY + 18f * density)
        pointerPath.close()

        pointerPaint.color = if (isListeningActive) Color.parseColor("#34D399") else Color.WHITE
        canvas.drawPath(pointerPath, pointerPaint)
    }
}
