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
import com.vaishnavkk.volix.service.logic.VolumeStepMapper
import kotlin.math.hypot

/**
 * Zero-delay direct-touch edge gesture handler.
 *
 * - Normal swipe: locks past [ViewConfiguration.getScaledTouchSlop] along the active axis and
 *   maps every MotionEvent directly 1:1 to normalized volume progress [0f, 1f] with zero
 *   interpolation, easing, or smoothing filters.
 * - Stationary long-press: allows dragging the handle along the edge to place it wherever
 *   the user prefers (e.g., near physical volume buttons); that relative edge position is
 *   then preserved faithfully across all portrait & landscape rotations.
 */
class EdgeGestureHandler(
    context: Context,
    private val listener: Listener
) : View.OnTouchListener {

    interface Listener {
        fun onGestureStart(): VolumeSnapshot
        fun onVolumeScrub(snapshot: VolumeSnapshot, progress: Float, targetStep: Int)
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
                        // Map finger travel directly 1:1 from ACTION_DOWN on the very first locked frame.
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
        listener.onVolumeScrub(snapshot, mapped.progress, mapped.step)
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
