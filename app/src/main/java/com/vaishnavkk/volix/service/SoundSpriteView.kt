package com.vaishnavkk.volix.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.min

/**
 * Optional playful blob sound sprite hovering above the floating volume pill.
 *
 * Implements the Figma spec behavior:
 * - Upright (0°) in every rotation including landscape
 * - Closed quiet eyes at 0% (muted)
 * - Perks up and stretches slightly while volume rises
 * - Lowers and softens slightly while volume falls
 * - Settles cleanly without bouncing at 0% and 100%
 */
class SoundSpriteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    private val cheekPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(95, 255, 255, 255)
    }
    private val bodyRect = RectF()

    private var volumeFraction: Float = 0.5f
    private var deltaDirection: Float = 0f // -1f..1f (negative=down, positive=up, 0=idle)
    private var bodyColor: Int = Color.rgb(107, 92, 231)
    private var mutedBgColor: Int = Color.rgb(220, 224, 238)
    private var mutedInkColor: Int = Color.rgb(74, 80, 102)

    private val settleRunnable = Runnable {
        if (deltaDirection != 0f) {
            deltaDirection = 0f
            invalidate()
        }
    }

    fun applyTheme(accentColor: Int, mutedContainerColor: Int, mutedIconColor: Int) {
        bodyColor = accentColor
        mutedBgColor = mutedContainerColor
        mutedInkColor = mutedIconColor
        invalidate()
    }

    fun updateVolume(progress: Float) {
        val clamped = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        val delta = clamped - volumeFraction
        volumeFraction = clamped

        if (abs(delta) > 0.002f) {
            deltaDirection = (delta * 8f).coerceIn(-1f, 1f)
            removeCallbacks(settleRunnable)
            // Settle back to calm idle shortly after change stops (no bouncing at 0% / 100%).
            postDelayed(settleRunnable, SETTLE_DELAY_MS)
        }
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(settleRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val isMuted = volumeFraction <= 0.01f
        val isBoundary = isMuted || volumeFraction >= 0.99f
        val reaction = if (isBoundary) 0f else deltaDirection

        val baseH = min(h * 0.86f, w * 0.78f)
        val baseW = baseH * 1.18f

        // Subtle squash/stretch responding immediately to direction
        val scaleY = when {
            isMuted -> 0.84f
            reaction > 0f -> 1f + reaction * 0.14f
            reaction < 0f -> 1f + reaction * 0.10f
            else -> 1f
        }
        val scaleX = 1f / (scaleY * 0.92f + 0.08f)
        val drawW = (baseW * scaleX).coerceAtMost(w * 0.96f)
        val drawH = (baseH * scaleY).coerceAtMost(h * 0.96f)

        val cx = w / 2f
        val verticalShift = when {
            isMuted -> h * 0.08f
            reaction > 0f -> -reaction * h * 0.06f
            reaction < 0f -> -reaction * h * 0.04f
            else -> 0f
        }
        val cy = h / 2f + verticalShift

        bodyRect.set(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
        bodyPaint.color = if (isMuted) mutedBgColor else bodyColor
        canvas.drawRoundRect(bodyRect, drawH * 0.48f, drawH * 0.48f, bodyPaint)

        val eyeOffsetX = drawW * 0.21f
        val eyeY = cy - drawH * 0.05f
        val inkColor = if (isMuted) mutedInkColor else Color.WHITE

        if (isMuted) {
            // Closed quiet eyes + tiny calm mouth line
            strokePaint.color = inkColor
            strokePaint.strokeWidth = drawH * 0.09f
            val ew = drawW * 0.12f
            canvas.drawLine(cx - eyeOffsetX - ew / 2f, eyeY, cx - eyeOffsetX + ew / 2f, eyeY, strokePaint)
            canvas.drawLine(cx + eyeOffsetX - ew / 2f, eyeY, cx + eyeOffsetX + ew / 2f, eyeY, strokePaint)
            canvas.drawLine(cx - ew * 0.35f, cy + drawH * 0.18f, cx + ew * 0.35f, cy + drawH * 0.18f, strokePaint)
        } else {
            eyePaint.color = inkColor
            val eyeR = drawH * (if (reaction > 0.25f) 0.115f else 0.095f)
            canvas.drawCircle(cx - eyeOffsetX, eyeY, eyeR, eyePaint)
            canvas.drawCircle(cx + eyeOffsetX, eyeY, eyeR, eyePaint)

            // Soft cheeks
            val cheekR = drawH * 0.06f
            cheekPaint.color = Color.argb(if (volumeFraction >= 0.99f) 130 else 85, 255, 255, 255)
            canvas.drawCircle(cx - eyeOffsetX * 1.48f, eyeY + drawH * 0.16f, cheekR, cheekPaint)
            canvas.drawCircle(cx + eyeOffsetX * 1.48f, eyeY + drawH * 0.16f, cheekR, cheekPaint)

            // Little dot mouth reacts to volume level
            val mouthR = drawH * (0.045f + volumeFraction * 0.04f)
            canvas.drawCircle(cx, cy + drawH * 0.17f, mouthR, eyePaint)
        }
    }

    private companion object {
        const val SETTLE_DELAY_MS = 220L
    }
}
