package com.vaishnavkk.volix.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import com.vaishnavkk.volix.service.logic.IosMorphTimeline

/**
 * Current-gen iOS inspired volume slider featuring:
 * - Instant 1:1 fill tracking (zero drag lag)
 * - Wide-open entrance capsule (`64dp`) that smoothly morphs narrow (`26dp`) while actively adjusting
 * - Two-pass clipped upright speaker icon that smoothly cross-colors across the white fill edge
 * - Subtle specular rim highlight & soft outer elevation shadow
 * - Rubber-band stretch when dragged at 0% / 100% bounds
 */
class IosVolumeSliderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = context.resources.displayMetrics.density
    private val pillRect = RectF()
    private val clipPath = Path()
    private val speakerPath = Path()
    private val waveRect = RectF()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.TRANSPARENT
        setShadowLayer(12f * density, 0f, 4f * density, Color.argb(72, 0, 0, 0))
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(232, 42, 48, 58)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        color = Color.argb(56, 255, 255, 255)
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private var volumeFraction: Float = 0.5f
    private var horizontal: Boolean = false
    private var isDragging: Boolean = false
    private var gestureOpenedAtMs: Long = 0L
    private var narrowFraction: Float = 0f
    private var iconAlpha: Float = 1f
    private var overscrollStretch: Float = 0f

    private var morphAnimator: ValueAnimator? = null
    private val triggerMorphRunnable = Runnable {
        if (isDragging) startNarrowMorph()
    }

    // Uses hardware-accelerated canvas rendering (no CPU software layer overhead).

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

    fun setOverscroll(amount: Float) {
        val clamped = if (amount.isFinite()) amount.coerceIn(-1f, 1f) else 0f
        if (overscrollStretch != clamped) {
            overscrollStretch = clamped
            invalidate()
        }
    }

    fun onGestureStarted() {
        isDragging = true
        gestureOpenedAtMs = SystemClock.uptimeMillis()
        morphAnimator?.cancel()
        removeCallbacks(triggerMorphRunnable)
        narrowFraction = 0f
        iconAlpha = 1f
        invalidate()
        postDelayed(triggerMorphRunnable, IosMorphTimeline.WIDE_HOLD_MS)
    }

    fun onGestureEnded() {
        isDragging = false
        overscrollStretch = 0f
        removeCallbacks(triggerMorphRunnable)
        animateMorphTo(0f, 220L)
    }

    private fun startNarrowMorph() {
        animateMorphTo(1f, IosMorphTimeline.NARROW_DURATION_MS)
    }

    private fun animateMorphTo(target: Float, durationMs: Long) {
        morphAnimator?.cancel()
        val start = narrowFraction
        morphAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = durationMs
            interpolator = PathInterpolator(0.25f, 0.9f, 0.35f, 1f)
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                narrowFraction = v
                iconAlpha = (1f - (v / 0.6f)).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(triggerMorphRunnable)
        morphAnimator?.cancel()
        morphAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val vw = width.toFloat()
        val vh = height.toFloat()
        if (vw <= 0f || vh <= 0f) return

        val thickDp = IosMorphTimeline.WIDE_THICKNESS_DP +
            (IosMorphTimeline.NARROW_THICKNESS_DP - IosMorphTimeline.WIDE_THICKNESS_DP) * narrowFraction
        val lenDp = IosMorphTimeline.WIDE_LENGTH_DP +
            (IosMorphTimeline.NARROW_LENGTH_DP - IosMorphTimeline.WIDE_LENGTH_DP) * narrowFraction

        val maxCross = (if (horizontal) vh else vw) - 16f * density
        val maxLen = (if (horizontal) vw else vh) - 16f * density
        val thick = (thickDp * density).coerceIn(18f * density, maxCross.coerceAtLeast(18f * density))
        val stretchPx = kotlin.math.abs(overscrollStretch) * 7f * density
        val len = ((lenDp * density) + stretchPx).coerceIn(48f * density, maxLen.coerceAtLeast(48f * density))

        val cx = vw / 2f
        val cy = vh / 2f
        val drawW = if (horizontal) len else thick
        val drawH = if (horizontal) thick else len
        val shift = overscrollStretch * 3.5f * density
        val tx = if (horizontal) shift else 0f
        val ty = if (horizontal) 0f else -shift

        pillRect.set(
            cx - drawW / 2f + tx,
            cy - drawH / 2f + ty,
            cx + drawW / 2f + tx,
            cy + drawH / 2f + ty
        )

        val corner = minOf(drawW, drawH) * 0.44f
        clipPath.reset()
        clipPath.addRoundRect(pillRect, corner, corner, Path.Direction.CW)

        // Outer soft elevation shadow
        canvas.drawRoundRect(pillRect, corner, corner, shadowPaint)

        // Clip all stacked layers strictly inside the pill silhouette
        val save = canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(pillRect, trackPaint)

        // Filled region (instant 1:1 tracking)
        val fillLeft: Float
        val fillTop: Float
        val fillRight: Float
        val fillBottom: Float
        if (horizontal) {
            fillLeft = pillRect.left
            fillTop = pillRect.top
            fillRight = pillRect.left + pillRect.width() * volumeFraction
            fillBottom = pillRect.bottom
        } else {
            fillLeft = pillRect.left
            fillTop = pillRect.bottom - pillRect.height() * volumeFraction
            fillRight = pillRect.right
            fillBottom = pillRect.bottom
        }
        canvas.drawRect(fillLeft, fillTop, fillRight, fillBottom, fillPaint)

        // Two-pass upright speaker icon (dark slate on white fill, white on dark track)
        if (iconAlpha > 0.02f) {
            val iconCx = if (horizontal) pillRect.left + minOf(drawW, drawH) * 0.50f else pillRect.centerX()
            val iconCy = if (horizontal) pillRect.centerY() else pillRect.bottom - minOf(drawW, drawH) * 0.48f
            val iconSize = minOf(drawW, drawH) * 0.36f
            val alphaInt = (iconAlpha * 255f).toInt().coerceIn(0, 255)

            // Pass 1: white icon on empty track
            val s1 = canvas.save()
            canvas.clipRect(pillRect)
            drawSpeakerIcon(canvas, iconCx, iconCy, iconSize, Color.argb(alphaInt, 240, 245, 250))
            canvas.restoreToCount(s1)

            // Pass 2: dark graphite icon strictly inside white fill
            val s2 = canvas.save()
            canvas.clipRect(fillLeft, fillTop, fillRight, fillBottom)
            drawSpeakerIcon(canvas, iconCx, iconCy, iconSize, Color.argb(alphaInt, 38, 45, 56))
            canvas.restoreToCount(s2)
        }

        canvas.restoreToCount(save)

        // Subtle crisp rim highlight
        canvas.drawRoundRect(pillRect, corner, corner, rimPaint)
    }

    private fun drawSpeakerIcon(canvas: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val half = size * 0.5f
        iconFillPaint.color = color
        iconStrokePaint.color = color
        iconStrokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(1.6f * density)

        val coneLeft = cx - half * 0.85f
        val coneMid = cx - half * 0.38f
        val coneRight = cx + half * 0.05f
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
            val mx = cx + half * 0.56f
            val r = half * 0.28f
            canvas.drawLine(mx - r, cy - r, mx + r, cy + r, iconStrokePaint)
            canvas.drawLine(mx + r, cy - r, mx - r, cy + r, iconStrokePaint)
        } else {
            val waveOriginX = coneRight - half * 0.04f
            if (volumeFraction > 0.01f) {
                val r1 = half * 0.34f
                waveRect.set(waveOriginX - r1, cy - r1, waveOriginX + r1, cy + r1)
                canvas.drawArc(waveRect, -42f, 84f, false, iconStrokePaint)
            }
            if (volumeFraction >= 0.38f) {
                val r2 = half * 0.62f
                waveRect.set(waveOriginX - r2, cy - r2, waveOriginX + r2, cy + r2)
                canvas.drawArc(waveRect, -46f, 92f, false, iconStrokePaint)
            }
            if (volumeFraction >= 0.72f) {
                val r3 = half * 0.90f
                waveRect.set(waveOriginX - r3, cy - r3, waveOriginX + r3, cy + r3)
                canvas.drawArc(waveRect, -48f, 96f, false, iconStrokePaint)
            }
        }
    }
}
