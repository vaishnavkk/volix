package com.edgelottie.volume.service

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.edgelottie.volume.data.model.EdgeSide
import com.edgelottie.volume.service.logic.GestureLockResult
import com.edgelottie.volume.service.logic.VolumeStepMapper

/**
 * Handles touch events on the slim edge overlay trigger with axis locking
 * to avoid conflicts with system Back or app horizontal/vertical scrolling.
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
        val streamLabel: String,
        val currentStep: Int,
        val minStep: Int,
        val maxStep: Int,
        val initialProgress: Float
    )

    private val touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val travelRangePx = BASE_TRAVEL_RANGE_DP * context.resources.displayMetrics.density

    var edgeSide: EdgeSide = EdgeSide.RIGHT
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
                        activeSnapshot = listener.onGestureStart()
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
                    maxVolume = snapshot.maxStep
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
        const val BASE_TRAVEL_RANGE_DP = 240f
    }
}
