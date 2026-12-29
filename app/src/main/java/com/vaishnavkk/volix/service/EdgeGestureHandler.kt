package com.vaishnavkk.volix.service

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.logic.GestureLockResult
import com.vaishnavkk.volix.service.logic.VolumeStepMapper

/**
 * Zero-delay direct-touch edge gesture handler.
 *
 * Crosses [ViewConfiguration.getScaledTouchSlop] along the active axis and maps every
 * subsequent MotionEvent directly 1:1 to normalized volume progress [0f, 1f] with zero
 * interpolation, easing, or smoothing filters.
 */
class EdgeGestureHandler(
    context: Context,
    private val listener: Listener
) : View.OnTouchListener {

    interface Listener {
        fun onGestureStart(): VolumeSnapshot
        fun onVolumeScrub(snapshot: VolumeSnapshot, progress: Float, targetStep: Int)
        fun onGestureEnd()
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

    var edgeSide: EdgeSide = EdgeSide.RIGHT
    var increaseOnPositiveDelta: Boolean = false
    var sensitivity: Float = 1.0f

    private var downRawX = 0f
    private var downRawY = 0f
    private var lockState = GestureLockResult.UNDECIDED
    private var activeSnapshot: VolumeSnapshot? = null

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lockState = GestureLockResult.UNDECIDED
                activeSnapshot = null
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (lockState == GestureLockResult.CANCELLED_WRONG_AXIS) {
                    return false
                }

                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY

                if (lockState == GestureLockResult.UNDECIDED) {
                    lockState = VolumeStepMapper.shouldLockGesture(
                        dx = dx,
                        dy = dy,
                        edgeSide = edgeSide,
                        touchSlopPx = touchSlopPx
                    )
                    if (lockState == GestureLockResult.LOCKED) {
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
                reset()
                if (wasLocked) {
                    listener.onGestureEnd()
                } else {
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
        lockState = GestureLockResult.UNDECIDED
        activeSnapshot = null
    }

    private companion object {
        const val BASE_TRAVEL_RANGE_DP = 200f
    }
}
