package com.vaishnavkk.volix.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import kotlin.math.min

/**
 * Root liquid-glass pill container enforcing a single unified pill [Path] clip and
 * [ViewOutlineProvider] so every stacked layer—adaptive scrim, liquid fill, Lottie canvas,
 * shimmer sheen, and inner highlights—clips strictly inside the pill silhouette with zero
 * corner bleed, finished with a crisp 1.25dp translucent gradient rim stroke.
 */
class PillGlassContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val density = context.resources.displayMetrics.density
    private val clipPath = Path()
    private val boundsRect = RectF()
    private val strokeRect = RectF()

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = RIM_STROKE_DP * density
    }

    @ColorInt private var scrimBaseColor: Int = Color.argb(205, 18, 22, 34)
    @ColorInt private var rimStartColor: Int = Color.argb(145, 255, 255, 255)
    @ColorInt private var rimMidColor: Int = Color.argb(52, 255, 255, 255)
    @ColorInt private var rimEndColor: Int = Color.argb(105, 200, 225, 255)
    private var isDarkSurface: Boolean = true

    init {
        setWillNotDraw(false)
        clipToOutline = true
        clipChildren = true
        clipToPadding = false
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val w = view.width
                val h = view.height
                if (w > 0 && h > 0) {
                    outline.setRoundRect(0, 0, w, h, min(w, h) / 2f)
                }
            }
        }
    }

    fun applyGlassTheme(
        isDark: Boolean,
        @ColorInt baseColor: Int,
        @ColorInt accentTint: Int
    ) {
        isDarkSurface = isDark
        scrimBaseColor = if (isDark) {
            ColorUtils.setAlphaComponent(baseColor, 222)
        } else {
            ColorUtils.setAlphaComponent(baseColor, 228)
        }
        rimStartColor = if (isDark) {
            Color.argb(185, 255, 255, 255)
        } else {
            Color.argb(240, 255, 255, 255)
        }
        rimMidColor = ColorUtils.setAlphaComponent(accentTint, if (isDark) 115 else 130)
        rimEndColor = if (isDark) {
            Color.argb(120, 255, 255, 255)
        } else {
            Color.argb(190, 255, 255, 255)
        }
        rebuildShaders(width, height)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildPathsAndShaders(w, h)
        invalidateOutline()
    }

    private fun rebuildPathsAndShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val radius = min(w, h) / 2f
        boundsRect.set(0f, 0f, w.toFloat(), h.toFloat())
        clipPath.reset()
        clipPath.addRoundRect(boundsRect, radius, radius, Path.Direction.CW)

        val halfStroke = rimPaint.strokeWidth / 2f
        strokeRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke)
        rebuildShaders(w, h)
    }

    private fun rebuildShaders(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        scrimPaint.color = scrimBaseColor

        sheenPaint.shader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            h * 0.65f,
            intArrayOf(
                Color.argb(if (isDarkSurface) 62 else 125, 255, 255, 255),
                Color.argb(if (isDarkSurface) 14 else 34, 255, 255, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )

        rimPaint.shader = LinearGradient(
            0f,
            0f,
            w.toFloat(),
            h.toFloat(),
            intArrayOf(rimStartColor, rimMidColor, rimEndColor),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun dispatchDraw(canvas: Canvas) {
        val w = width
        val h = height
        if (w <= 0 || h <= 0) {
            super.dispatchDraw(canvas)
            return
        }

        val radius = min(w, h) / 2f
        val save = canvas.save()
        canvas.clipPath(clipPath)

        // Adaptive frosted scrim underneath Lottie / liquid content
        canvas.drawRoundRect(boundsRect, radius, radius, scrimPaint)

        // Children (Lottie animation, stream badge, high-contrast readout)
        super.dispatchDraw(canvas)

        // Subtle glass sheen strictly inside pill clip
        canvas.drawRoundRect(boundsRect, radius, radius, sheenPaint)

        canvas.restoreToCount(save)

        // Crisp 1.5dp translucent gradient rim stroke tracing the pill outline
        val strokeRadius = (radius - rimPaint.strokeWidth / 2f).coerceAtLeast(1f)
        canvas.drawRoundRect(strokeRect, strokeRadius, strokeRadius, rimPaint)
    }

    private companion object {
        const val RIM_STROKE_DP = 1.5f
    }
}
