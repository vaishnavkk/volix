package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.EdgeSide
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GestureLockResult {
    UNDECIDED,
    LOCKED,
    CANCELLED_WRONG_AXIS
}

data class MappedVolume(
    val progress: Float,
    val step: Int
)

/**
 * Pure Kotlin helper that arbitrates touch-slop gesture axis locking and maps
 * continuous edge swipe distances to normalized Lottie progress (0f..1f) and
 * discrete AudioManager volume steps.
 */
object VolumeStepMapper {

    /**
     * Determines whether a drag vector from ACTION_DOWN should lock into volume
     * scrubbing, be ignored so system gestures (like Back) win, or stay undecided.
     */
    fun shouldLockGesture(
        dx: Float,
        dy: Float,
        edgeSide: EdgeSide,
        touchSlopPx: Float
    ): GestureLockResult {
        val absX = abs(dx)
        val absY = abs(dy)
        val slop = touchSlopPx.coerceAtLeast(1f)

        return when (edgeSide) {
            EdgeSide.LEFT, EdgeSide.RIGHT -> {
                if (absY > slop && absY > absX) {
                    GestureLockResult.LOCKED
                } else if (absX > slop && absX >= absY) {
                    GestureLockResult.CANCELLED_WRONG_AXIS
                } else {
                    GestureLockResult.UNDECIDED
                }
            }

            EdgeSide.TOP, EdgeSide.BOTTOM -> {
                if (absX > slop && absX > absY) {
                    GestureLockResult.LOCKED
                } else if (absY > slop && absY >= absX) {
                    GestureLockResult.CANCELLED_WRONG_AXIS
                } else {
                    GestureLockResult.UNDECIDED
                }
            }
        }
    }

    /**
     * Maps cumulative drag delta from gesture-lock point into a clamped progress (0f..1f)
     * and integer volume step within [minVolume]..[maxVolume].
     *
     * When [increaseOnPositiveDelta] is null, uses default orientation conventions:
     * - LEFT / RIGHT edges: swiping UP (negative deltaY) increases volume.
     * - TOP / BOTTOM edges: swiping RIGHT (positive deltaX) increases volume.
     */
    fun mapDragToVolume(
        anchorProgress: Float,
        deltaX: Float,
        deltaY: Float,
        edgeSide: EdgeSide,
        travelRangePx: Float,
        sensitivity: Float,
        minVolume: Int,
        maxVolume: Int,
        increaseOnPositiveDelta: Boolean? = null
    ): MappedVolume {
        val safeMin = minVolume.coerceAtMost(maxVolume)
        val safeMax = maxVolume.coerceAtLeast(safeMin)
        val safeRange = travelRangePx.coerceAtLeast(1f)
        val safeSensitivity = sensitivity.coerceIn(0.1f, 5f)

        val rawAxisDelta = when (edgeSide) {
            EdgeSide.LEFT, EdgeSide.RIGHT -> deltaY
            EdgeSide.TOP, EdgeSide.BOTTOM -> deltaX
        }
        val positiveIncreases = increaseOnPositiveDelta ?: when (edgeSide) {
            EdgeSide.LEFT, EdgeSide.RIGHT -> false
            EdgeSide.TOP, EdgeSide.BOTTOM -> true
        }
        val directionalDelta = if (positiveIncreases) rawAxisDelta else -rawAxisDelta

        val normalizedDelta = (directionalDelta * safeSensitivity) / safeRange
        val progress = (anchorProgress + normalizedDelta).coerceIn(0f, 1f)
        val step = progressToStep(progress, safeMin, safeMax)
        return MappedVolume(progress = progress, step = step)
    }

    fun stepToProgress(step: Int, minVolume: Int, maxVolume: Int): Float {
        val span = (maxVolume - minVolume).coerceAtLeast(1)
        return ((step - minVolume).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun progressToStep(progress: Float, minVolume: Int, maxVolume: Int): Int {
        val safeMin = minVolume.coerceAtMost(maxVolume)
        val safeMax = maxVolume.coerceAtLeast(safeMin)
        val span = safeMax - safeMin
        if (span == 0) return safeMin
        return (safeMin + progress.coerceIn(0f, 1f) * span).roundToInt().coerceIn(safeMin, safeMax)
    }
}
