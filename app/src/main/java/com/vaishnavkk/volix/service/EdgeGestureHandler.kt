package com.vaishnavkk.volix.service

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.logic.GestureLockResult
import com.vaishnavkk.volix.service.logic.VolumeStepMapper

/**
 * Handles touch events on the slim edge overlay trigger with responsive axis locking
 * and rotation-aware swipe direction mapping.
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
        val streamEnum: com.vaishnavkk.volix.data.model.AudioStreamType,
        val streamLabel: String,
        val currentStep: Int,
        val minStep: Int,
        val maxStep: Int,
        val initialProgress: Float
    )

    // Slightly tighter lock threshold than default touchSlop for rapid, crisp activation
    // while still requiring primary-axis dominance so Back gestures are never swallowed.
    private val touchSlopPx = (ViewConfiguration.get(context).scaledTouchSlop * 0.65f).coerceAtLeast(6f)
    private val travelRangePx = BASE_TRAVEL_RANGE_DP * context.resources.displayMetrics.density

    var edgeSide: EdgeSide = EdgeSide.RIGHT
    var increaseOnPositiveDelta: Boolean = false
    var sensitivity: Float = 1.0f

    private var downRawX = 0f
    private var downRawY = 0f
    private var lockRawX = 0f
    private var lockRawY = 0f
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

                if (lockState == GestureLockResult.UNDECIDED) {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    lockState = VolumeStepMapper.shouldLockGesture(
                        dx = dx,
                        dy = dy,
                        edgeSide = edgeSide,
                        touchSlopPx = touchSlopPx
                    )
                    if (lockState == GestureLockResult.LOCKED) {
                        lockRawX = event.rawX
                        lockRawY = event.rawY
                        val snapshot = listener.onGestureStart()
                        activeSnapshot = snapshot
                        // Immediately apply the initial drag delta on the very same event frame.
                        val mapped = VolumeStepMapper.mapDragToVolume(
                            anchorProgress = snapshot.initialProgress,
                            deltaX = 0f,
                            deltaY = 0f,
                            edgeSide = edgeSide,
                            travelRangePx = travelRangePx,
                            sensitivity = sensitivity,
                            minVolume = snapshot.minStep,
                            maxVolume = snapshot.maxStep,
                            increaseOnPositiveDelta = increaseOnPositiveDelta
                        )
                        listener.onVolumeScrub(snapshot, mapped.progress, mapped.step)
                    }
                    return lockState != GestureLockResult.CANCELLED_WRONG_AXIS
                }

                val snapshot = activeSnapshot ?: return false
                val mapped = VolumeStepMapper.mapDragToVolume(
                    anchorProgress = snapshot.initialProgress,
                    deltaX = event.rawX - lockRawX,
                    deltaY = event.rawY - lockRawY,
                    edgeSide = edgeSide,
                    travelRangePx = travelRangePx,
                    sensitivity = sensitivity,
                    minVolume = snapshot.minStep,
                    maxVolume = snapshot.maxStep,
                    increaseOnPositiveDelta = increaseOnPositiveDelta
                )
                listener.onVolumeScrub(snapshot, mapped.progress, mapped.step)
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

    private fun reset() {
        lockState = GestureLockResult.UNDECIDED
        activeSnapshot = null
    }

    private companion object {
        const val BASE_TRAVEL_RANGE_DP = 210f
    }
}
