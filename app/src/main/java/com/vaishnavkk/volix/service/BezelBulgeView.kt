package com.vaishnavkk.volix.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.logic.IosMorphTimeline

/**
 * Renders the elastic pure-black bezel bulge inspired by iOS 18's physical side-button press.
 * Hugs the active physical screen edge seamlessly and swells inward with smooth cubic Bezier curves.
 */
class BezelBulgeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.BLACK
    }
    private val bulgePath = Path()
    private var animator: ValueAnimator? = null
    private var bulgeProgress: Float = 0f

    var edgeSide: EdgeSide = EdgeSide.RIGHT
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    fun swellIn() {
        animateTo(1f, IosMorphTimeline.BULGE_IN_MS)
    }

    fun meltOut(onDone: (() -> Unit)? = null) {
        animateTo(0f, IosMorphTimeline.BULGE_OUT_MS, onDone)
    }

    fun resetImmediate() {
        animator?.cancel()
        animator = null
        bulgeProgress = 0f
        visibility = GONE
        invalidate()
    }

    private fun animateTo(target: Float, durationMs: Long, onDone: (() -> Unit)? = null) {
        animator?.cancel()
        if (target > 0f && visibility != VISIBLE) {
            visibility = VISIBLE
        }
        val start = bulgeProgress
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = durationMs
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { anim ->
                bulgeProgress = anim.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    cancelled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!cancelled && target == 0f) {
                        visibility = GONE
                    }
                    if (!cancelled) onDone?.invoke()
                }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (bulgeProgress <= 0.005f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        bulgePath.reset()
        when (edgeSide) {
            EdgeSide.RIGHT -> {
                val depth = w * 0.72f * bulgeProgress
                val cy = h / 2f
                bulgePath.moveTo(w, 0f)
                bulgePath.cubicTo(
                    w, h * 0.22f,
                    w - depth, h * 0.28f,
                    w - depth, cy
                )
                bulgePath.cubicTo(
                    w - depth, h * 0.72f,
                    w, h * 0.78f,
                    w, h
                )
                bulgePath.close()
            }

            EdgeSide.LEFT -> {
                val depth = w * 0.72f * bulgeProgress
                val cy = h / 2f
                bulgePath.moveTo(0f, 0f)
                bulgePath.cubicTo(
                    0f, h * 0.22f,
                    depth, h * 0.28f,
                    depth, cy
                )
                bulgePath.cubicTo(
                    depth, h * 0.72f,
                    0f, h * 0.78f,
                    0f, h
                )
                bulgePath.close()
            }

            EdgeSide.TOP -> {
                val depth = h * 0.72f * bulgeProgress
                val cx = w / 2f
                bulgePath.moveTo(0f, 0f)
                bulgePath.cubicTo(
                    w * 0.22f, 0f,
                    w * 0.28f, depth,
                    cx, depth
                )
                bulgePath.cubicTo(
                    w * 0.72f, depth,
                    w * 0.78f, 0f,
                    w, 0f
                )
                bulgePath.close()
            }

            EdgeSide.BOTTOM -> {
                val depth = h * 0.72f * bulgeProgress
                val cx = w / 2f
                bulgePath.moveTo(0f, h)
                bulgePath.cubicTo(
                    w * 0.22f, h,
                    w * 0.28f, h - depth,
                    cx, h - depth
                )
                bulgePath.cubicTo(
                    w * 0.72f, h - depth,
                    w * 0.78f, h,
                    w, h
                )
                bulgePath.close()
            }
        }
        canvas.drawPath(bulgePath, fillPaint)
    }
}
