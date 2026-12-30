package com.vaishnavkk.volix.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator

/**
 * Distinct Samsung One UI 6/7 volume slider:
 * - Outer frosted translucent capsule shell (clearly differentiated from iOS's full-bleed white squircle)
 * - Slim inner centered Signal Orange slider track (`14dp` thick) with a floating glossy pill thumb knob
 * - Dedicated round speaker icon badge anchored at the bottom (portrait) / left (landscape)
 * - Subtle 1.04x active-drag pulse with instant 1:1 tracking
 */
class OneUiVolumeSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = context.resources.displayMetrics.density
    private val shellRect = RectF()
    private val trackRect = RectF()
    private val fillRect = RectF()
    private val thumbRect = RectF()
    private val speakerPath = Path()
    private val waveRect = RectF()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.TRANSPARENT
        setShadowLayer(12f * density, 0f, 4f * density, Color.argb(66, 0, 0, 0))
    }
    private val shellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        setShadowLayer(4f * density, 0f, 1.5f * density, Color.argb(90, 0, 0, 0))
    }
    private val thumbRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var volumeFraction: Float = 0.5f
    private var horizontal: Boolean = false
    private var isDark: Boolean = false
    private var dragScale: Float = 1f
    private var scaleAnimator: ValueAnimator? = null

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        applyTheme(false)
    }

    fun applyTheme(dark: Boolean) {
        isDark = dark
        val accent = if (dark) Color.rgb(255, 87, 34) else Color.rgb(255, 77, 0)
        fillPaint.color = accent
        thumbRingPaint.color = accent
        if (dark) {
            shellPaint.color = Color.argb(214, 18, 18, 20)
            borderPaint.color = Color.argb(56, 255, 255, 255)
            trackPaint.color = Color.argb(180, 44, 44, 48)
            badgePaint.color = Color.argb(220, 32, 32, 36)
        } else {
            shellPaint.color = Color.argb(228, 250, 250, 252)
            borderPaint.color = Color.argb(38, 0, 0, 0)
            trackPaint.color = Color.argb(200, 224, 224, 228)
            badgePaint.color = Color.argb(235, 236, 236, 240)
        }
        invalidate()
    }

    fun setOrientation(isHorizontal: Boolean) {
        if (horizontal != isHorizontal) {
            horizontal = isHorizontal
            invalidate()
        }
    }

    fun setVolumeImmediate(fraction: Float) {
        volumeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        invalidate()
    }

    fun onGestureStarted() {
        animateScale(1.045f, 160L)
    }

    fun onGestureEnded() {
        animateScale(1f, 220L)
    }

    private fun animateScale(target: Float, durationMs: Long) {
        scaleAnimator?.cancel()
        scaleAnimator = ValueAnimator.ofFloat(dragScale, target).apply {
            duration = durationMs
            interpolator = PathInterpolator(0.2f, 0.9f, 0.3f, 1f)
            addUpdateListener { anim ->
                dragScale = anim.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        scaleAnimator?.cancel()
        scaleAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return

        val pad = 8f * density
        val maxCross = ((if (horizontal) vh else vw) - pad * 2f).coerceAtLeast(36f * density)
        val maxLen = ((if (horizontal) vw else vh) - pad * 2f).coerceAtLeast(80f * density)
        val baseThick = (56f * density).coerceAtMost(maxCross)
        val baseLen = (196f * density).coerceAtMost(maxLen)

        val drawW = (if (horizontal) baseLen else baseThick) * dragScale
        val drawH = (if (horizontal) baseThick else baseLen) * dragScale
        val cx = vw / 2f
        val cy = vh / 2f

        shellRect.set(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f)
        val shellCorner = minOf(drawW, drawH) / 2f

        // Frosted One UI outer card shell
        canvas.drawRoundRect(shellRect, shellCorner, shellCorner, shadowPaint)
        canvas.drawRoundRect(shellRect, shellCorner, shellCorner, shellPaint)
        canvas.drawRoundRect(shellRect, shellCorner, shellCorner, borderPaint)

        val badgeRadius = minOf(drawW, drawH) * 0.30f
        val badgeCx: Float
        val badgeCy: Float
        val trackThickness = 12f * density
        val thumbRadius = 11f * density

        if (horizontal) {
            badgeCx = shellRect.left + badgeRadius + 10f * density
            badgeCy = cy
            val trackStart = badgeCx + badgeRadius + 12f * density
            val trackEnd = shellRect.right - 16f * density
            trackRect.set(trackStart, cy - trackThickness / 2f, trackEnd, cy + trackThickness / 2f)
            val thumbX = trackStart + (trackEnd - trackStart) * volumeFraction
            fillRect.set(trackStart, trackRect.top, thumbX, trackRect.bottom)
            thumbRect.set(thumbX - thumbRadius, cy - thumbRadius, thumbX + thumbRadius, cy + thumbRadius)
        } else {
            badgeCx = cx
            badgeCy = shellRect.bottom - badgeRadius - 10f * density
            val trackBottom = badgeCy - badgeRadius - 12f * density
            val trackTop = shellRect.top + 16f * density
            trackRect.set(cx - trackThickness / 2f, trackTop, cx + trackThickness / 2f, trackBottom)
            val thumbY = trackBottom - (trackBottom - trackTop) * volumeFraction
            fillRect.set(trackRect.left, thumbY, trackRect.right, trackBottom)
            thumbRect.set(cx - thumbRadius, thumbY - thumbRadius, cx + thumbRadius, thumbY + thumbRadius)
        }

        // Slim pill track + Signal Orange active fill + round floating thumb knob
        val trackCorner = trackThickness / 2f
        canvas.drawRoundRect(trackRect, trackCorner, trackCorner, trackPaint)
        if (volumeFraction > 0.01f) {
            canvas.drawRoundRect(fillRect, trackCorner, trackCorner, fillPaint)
        }
        canvas.drawOval(thumbRect, thumbPaint)
        canvas.drawOval(thumbRect, thumbRingPaint)

        // Dedicated circular icon badge at bottom (portrait) / left (landscape)
        canvas.drawCircle(badgeCx, badgeCy, badgeRadius, badgePaint)
        val iconColor = when {
            volumeFraction <= 0.01f -> if (isDark) Color.rgb(161, 161, 170) else Color.rgb(113, 113, 122)
            else -> if (isDark) Color.rgb(255, 87, 34) else Color.rgb(255, 77, 0)
        }
        drawSpeakerIcon(canvas, badgeCx, badgeCy, badgeRadius * 1.15f, iconColor)
    }

    private fun drawSpeakerIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val half = size * 0.5f
        iconFillPaint.color = color
        iconStrokePaint.color = color
        iconStrokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(1.4f * density)

        val coneLeft = cx - half * 0.80f
        val coneMid = cx - half * 0.36f
        val coneRight = cx + half * 0.06f
        speakerPath.reset()
        speakerPath.moveTo(coneLeft, cy - half * 0.28f)
        speakerPath.lineTo(coneMid, cy - half * 0.28f)
        speakerPath.lineTo(coneRight, cy - half * 0.68f)
        speakerPath.lineTo(coneRight, cy + half * 0.68f)
        speakerPath.lineTo(coneMid, cy + half * 0.28f)
        speakerPath.lineTo(coneLeft, cy + half * 0.28f)
        speakerPath.close()
        canvas.drawPath(speakerPath, iconFillPaint)

        if (volumeFraction <= 0.01f) {
            val mx = cx + half * 0.55f
            val r = half * 0.26f
            canvas.drawLine(mx - r, cy - r, mx + r, cy + r, iconStrokePaint)
            canvas.drawLine(mx + r, cy - r, mx - r, cy + r, iconStrokePaint)
        } else {
            val waveOriginX = coneRight - half * 0.04f
            val r1 = half * 0.34f
            waveRect.set(waveOriginX - r1, cy - r1, waveOriginX + r1, cy + r1)
            canvas.drawArc(waveRect, -42f, 84f, false, iconStrokePaint)
            if (volumeFraction >= 0.45f) {
                val r2 = half * 0.62f
                waveRect.set(waveOriginX - r2, cy - r2, waveOriginX + r2, cy + r2)
                canvas.drawArc(waveRect, -46f, 92f, false, iconStrokePaint)
            }
            if (volumeFraction >= 0.78f) {
                val r3 = half * 0.88f
                waveRect.set(waveOriginX - r3, cy - r3, waveOriginX + r3, cy + r3)
                canvas.drawArc(waveRect, -48f, 96f, false, iconStrokePaint)
            }
        }
    }
}
