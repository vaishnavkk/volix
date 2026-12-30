package com.vaishnavkk.volix.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Enhanced Buddy companion hovering above the volume slider.
 *
 * - Upright (0°) in every display rotation including landscape
 * - Gentle idle breathing motion when visible
 * - Expressive volume moods:
 *   - 0% (Muted): sleepy closed eyes, muted slate body, subtle slump
 *   - 1–39% (Quiet): soft calm rounded eyes, subtle smile
 *   - 40–79% (Active): Signal Orange body, lively velocity tilt, blush cheeks
 *   - 80–100% (Loud): happy curved ^ ^ eyes + pulsing floating sound-wave dots
 * - Pure spring squash/stretch runs independently so the slider bar itself stays 1:1 zero-delay.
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
    }
    private val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val bodyRect = RectF()
    private val arcRect = RectF()

    private var volumeFraction: Float = 0.5f
    private var deltaDirection: Float = 0f
    private var breathePhase: Float = 0f
    private var bodyColor: Int = Color.rgb(255, 87, 34) // Signal Orange #FF5722
    private var mutedBgColor: Int = Color.rgb(228, 228, 231)
    private var mutedInkColor: Int = Color.rgb(63, 63, 70)
    private var breatheAnimator: ValueAnimator? = null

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
            deltaDirection = (delta * 9f).coerceIn(-1f, 1f)
            removeCallbacks(settleRunnable)
            postDelayed(settleRunnable, SETTLE_DELAY_MS)
        }
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startBreathing()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isAttachedToWindow) {
            startBreathing()
        } else {
            stopBreathing()
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(settleRunnable)
        stopBreathing()
        super.onDetachedFromWindow()
    }

    private fun startBreathing() {
        if (breatheAnimator?.isRunning == true) return
        breatheAnimator = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
            duration = 2200L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { anim ->
                breathePhase = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopBreathing() {
        breatheAnimator?.cancel()
        breatheAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val isMuted = volumeFraction <= 0.01f
        val isNeutralQuiet = volumeFraction < 0.40f
        val isLoud = volumeFraction >= 0.80f
        val isBoundary = isMuted || volumeFraction >= 0.99f
        val reaction = if (isBoundary) 0f else deltaDirection
        val breathe = sin(breathePhase.toDouble()).toFloat()

        val baseH = min(h * 0.78f, w * 0.68f)
        val baseW = baseH * 1.18f

        val scaleY = when {
            isMuted -> 0.86f + breathe * 0.025f
            reaction > 0f -> 1f + reaction * 0.14f + breathe * 0.03f
            reaction < 0f -> 1f + reaction * 0.10f + breathe * 0.03f
            else -> 1f + breathe * 0.04f
        }
        val scaleX = 1f / (scaleY * 0.90f + 0.10f)
        val drawW = (baseW * scaleX).coerceAtMost(w * 0.88f)
        val drawH = (baseH * scaleY).coerceAtMost(h * 0.88f)

        val cx = w / 2f
        val shiftY = when {
            isMuted -> h * 0.09f
            reaction > 0f -> -reaction * h * 0.07f
            reaction < 0f -> -reaction * h * 0.04f
            else -> breathe * h * 0.025f
        }
        val cy = h / 2f + h * 0.04f + shiftY
        val tiltDegrees = reaction * 8f

        val save = canvas.save()
        canvas.rotate(tiltDegrees, cx, cy)

        bodyRect.set(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
        // 0% Muted and 1–39% Quiet stay neutral monochrome; >= 40% Active/Loud shifts to Signal Orange
        bodyPaint.color = if (isNeutralQuiet) mutedBgColor else bodyColor
        canvas.drawRoundRect(bodyRect, drawH * 0.48f, drawH * 0.48f, bodyPaint)

        val eyeOffsetX = drawW * 0.21f
        val eyeY = cy - drawH * 0.06f
        val inkColor = if (isNeutralQuiet) mutedInkColor else Color.WHITE
        eyePaint.color = inkColor
        strokePaint.color = inkColor
        strokePaint.strokeWidth = drawH * 0.085f

        when {
            isMuted -> {
                // Sleepy closed line eyes + quiet mouth
                val ew = drawW * 0.13f
                canvas.drawLine(cx - eyeOffsetX - ew / 2f, eyeY, cx - eyeOffsetX + ew / 2f, eyeY, strokePaint)
                canvas.drawLine(cx + eyeOffsetX - ew / 2f, eyeY, cx + eyeOffsetX + ew / 2f, eyeY, strokePaint)
                canvas.drawLine(cx - ew * 0.35f, cy + drawH * 0.18f, cx + ew * 0.35f, cy + drawH * 0.18f, strokePaint)
            }

            isLoud -> {
                // Happy excited ^ ^ eyes + big open joy mouth
                val arcW = drawW * 0.13f
                val arcH = drawH * 0.14f
                arcRect.set(cx - eyeOffsetX - arcW / 2f, eyeY - arcH / 2f, cx - eyeOffsetX + arcW / 2f, eyeY + arcH / 2f)
                canvas.drawArc(arcRect, 195f, 150f, false, strokePaint)
                arcRect.set(cx + eyeOffsetX - arcW / 2f, eyeY - arcH / 2f, cx + eyeOffsetX + arcW / 2f, eyeY + arcH / 2f)
                canvas.drawArc(arcRect, 195f, 150f, false, strokePaint)

                val cheekR = drawH * 0.075f
                cheekPaint.color = Color.argb(135, 255, 255, 255)
                canvas.drawCircle(cx - eyeOffsetX * 1.48f, eyeY + drawH * 0.18f, cheekR, cheekPaint)
                canvas.drawCircle(cx + eyeOffsetX * 1.48f, eyeY + drawH * 0.18f, cheekR, cheekPaint)

                canvas.drawCircle(cx, cy + drawH * 0.18f, drawH * 0.088f, eyePaint)
            }

            else -> {
                val eyeR = drawH * (if (reaction > 0.2f) 0.112f else 0.092f)
                canvas.drawCircle(cx - eyeOffsetX, eyeY, eyeR, eyePaint)
                canvas.drawCircle(cx + eyeOffsetX, eyeY, eyeR, eyePaint)

                val cheekR = drawH * 0.058f
                cheekPaint.color = Color.argb(85, 255, 255, 255)
                canvas.drawCircle(cx - eyeOffsetX * 1.46f, eyeY + drawH * 0.16f, cheekR, cheekPaint)
                canvas.drawCircle(cx + eyeOffsetX * 1.46f, eyeY + drawH * 0.16f, cheekR, cheekPaint)

                if (volumeFraction < 0.40f) {
                    // Calm soft smile
                    val smW = drawW * 0.12f
                    val smH = drawH * 0.08f
                    arcRect.set(cx - smW / 2f, cy + drawH * 0.11f, cx + smW / 2f, cy + drawH * 0.11f + smH)
                    canvas.drawArc(arcRect, 15f, 150f, false, strokePaint)
                } else {
                    val mouthR = drawH * (0.048f + volumeFraction * 0.036f)
                    canvas.drawCircle(cx, cy + drawH * 0.18f, mouthR, eyePaint)
                }
            }
        }

        canvas.restoreToCount(save)

        // Pulsing floating energy dots around Buddy at high volume (>= 85%)
        if (volumeFraction >= 0.85f) {
            val pulse = 0.55f + 0.45f * sin((breathePhase * 2.0)).toFloat()
            puffPaint.color = bodyColor
            puffPaint.alpha = (180 * pulse).toInt().coerceIn(50, 220)
            val r = min(w, h) * 0.055f * (0.85f + 0.25f * pulse)
            canvas.drawCircle(cx - drawW * 0.58f, cy - drawH * 0.46f - pulse * 2f, r, puffPaint)
            canvas.drawCircle(cx + drawW * 0.58f, cy - drawH * 0.46f - (1f - pulse) * 2f, r * 0.85f, puffPaint)
        }
    }

    private companion object {
        const val SETTLE_DELAY_MS = 220L
    }
}
