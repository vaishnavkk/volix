package com.vaishnavkk.volix.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.logic.GestureLockResult
import com.vaishnavkk.volix.service.logic.IosMorphTimeline
import com.vaishnavkk.volix.service.logic.VolumeStepMapper
import kotlin.math.hypot

/**
 * Zero-delay direct-touch edge gesture handler with optional rubber-band overscroll feedback
 * for the iOS slider style and stationary long-press repositioning along the active edge.
 */
class EdgeGestureHandler(
    context: Context,
    private val listener: Listener
) : View.OnTouchListener {

    interface Listener {
        fun onGestureStart(): VolumeSnapshot
        fun onVolumeScrub(snapshot: VolumeSnapshot, progress: Float, targetStep: Int, overscroll: Float)
        fun onGestureEnd()
        fun onHandleReposition(screenCenterAlongEdgePx: Float)
    }

    data class VolumeSnapshot(
        val streamType: Int,
        val streamEnum: AudioStreamType,
        val streamLabel: String,
        val currentStep: Int,
        val minStep: Int,
        val maxStep: Int,
        val initialProgress: Float
    )

    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(1f)
    private val travelRangePx = BASE_TRAVEL_RANGE_DP * context.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())

    var edgeSide: EdgeSide = EdgeSide.RIGHT
    var increaseOnPositiveDelta: Boolean = false
    var sensitivity: Float = 1.0f

    private var downRawX = 0f
    private var downRawY = 0f
    private var lockState = GestureLockResult.UNDECIDED
    private var isRepositioning = false
    private var activeSnapshot: VolumeSnapshot? = null

    private val longPressRunnable = Runnable {
        if (lockState == GestureLockResult.UNDECIDED) {
            isRepositioning = true
        }
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lockState = GestureLockResult.UNDECIDED
                isRepositioning = false
                activeSnapshot = null
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, LONG_PRESS_REPOSITION_MS)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (isRepositioning) {
                    val centerAlongEdge = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) {
                        event.rawY
                    } else {
                        event.rawX
                    }
                    listener.onHandleReposition(centerAlongEdge)
                    return true
                }

                if (lockState == GestureLockResult.CANCELLED_WRONG_AXIS) {
                    return false
                }

                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY

                if (lockState == GestureLockResult.UNDECIDED) {
                    if (hypot(dx, dy) > touchSlopPx * 0.6f) {
                        handler.removeCallbacks(longPressRunnable)
                    }
                    lockState = VolumeStepMapper.shouldLockGesture(
                        dx = dx,
                        dy = dy,
                        edgeSide = edgeSide,
                        touchSlopPx = touchSlopPx
                    )
                    if (lockState == GestureLockResult.LOCKED) {
                        handler.removeCallbacks(longPressRunnable)
                        val snapshot = listener.onGestureStart()
                        activeSnapshot = snapshot
                        dispatchMapped(snapshot, dx, dy)
                    }
                    return lockState != GestureLockResult.CANCELLED_WRONG_AXIS
                }

                val snapshot = activeSnapshot ?: return false
                dispatchMapped(snapshot, dx, dy)
                return true
            }

            MotionEvent.ACTION_UP -> {
                val wasLocked = lockState == GestureLockResult.LOCKED
                val wasRepositioning = isRepositioning
                reset()
                if (wasLocked) {
                    listener.onGestureEnd()
                } else if (!wasRepositioning) {
                    v.performClick()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                val wasLocked = lockState == GestureLockResult.LOCKED
                reset()
                if (wasLocked) {
                    listener.onGestureEnd()
                }
                return true
            }

            else -> return false
        }
    }

    /**
     * Cancels any in-progress gesture (e.g., on screen rotation) and returns true if a locked
     * volume scrub was active so callers can trigger [Listener.onGestureEnd] and arm auto-hide.
     */
    fun cancelActiveGesture(): Boolean {
        val wasLocked = lockState == GestureLockResult.LOCKED
        reset()
        return wasLocked
    }

    fun release() {
        reset()
    }

    private fun dispatchMapped(snapshot: VolumeSnapshot, dx: Float, dy: Float) {
        val mapped = VolumeStepMapper.mapDragToVolume(
            anchorProgress = snapshot.initialProgress,
            deltaX = dx,
            deltaY = dy,
            edgeSide = edgeSide,
            travelRangePx = travelRangePx,
            sensitivity = sensitivity,
            minVolume = snapshot.minStep,
            maxVolume = snapshot.maxStep,
            increaseOnPositiveDelta = increaseOnPositiveDelta
        )
        val axisDelta = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) dy else dx
        val signedDelta = if (increaseOnPositiveDelta) axisDelta else -axisDelta
        val effectiveRange = (travelRangePx / sensitivity.coerceIn(0.5f, 2.5f)).coerceAtLeast(1f)
        val rawFraction = snapshot.initialProgress + (signedDelta / effectiveRange)
        val overscroll = IosMorphTimeline.rubberBandOverscroll(rawFraction)
        listener.onVolumeScrub(snapshot, mapped.progress, mapped.step, overscroll)
    }

    private fun reset() {
        handler.removeCallbacks(longPressRunnable)
        lockState = GestureLockResult.UNDECIDED
        isRepositioning = false
        activeSnapshot = null
    }

    private companion object {
        const val BASE_TRAVEL_RANGE_DP = 200f
        const val LONG_PRESS_REPOSITION_MS = 450L
    }
}
