package com.vaishnavkk.volix.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.ScreenBounds

class OrientationLayoutManager(
    private val context: Context,
    private val windowManager: WindowManager
) {
    val density: Float
        get() = context.resources.displayMetrics.density

    fun currentDisplayRotation(): DisplayRotation {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val rawRotation = displayManager
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.rotation
            ?: Surface.ROTATION_0
        return when (rawRotation) {
            Surface.ROTATION_90 -> DisplayRotation.ROTATION_90
            Surface.ROTATION_180 -> DisplayRotation.ROTATION_180
            Surface.ROTATION_270 -> DisplayRotation.ROTATION_270
            else -> DisplayRotation.ROTATION_0
        }
    }

    fun currentScreenBounds(): ScreenBounds {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            ScreenBounds(
                widthPx = bounds.width(),
                heightPx = bounds.height(),
                insetTopPx = insets.top,
                insetBottomPx = insets.bottom,
                insetLeftPx = insets.left,
                insetRightPx = insets.right
            )
        } else {
            val dm = context.resources.displayMetrics
            ScreenBounds(
                widthPx = dm.widthPixels,
                heightPx = dm.heightPixels
            )
        }
    }

    fun createHandleLayoutParams(rect: OverlayRect): WindowManager.LayoutParams =
        baseOverlayParams(rect, extraFlags = 0)

    fun createHudLayoutParams(rect: OverlayRect): WindowManager.LayoutParams =
        baseOverlayParams(rect, extraFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)

    fun computeHandleRect(
        edgeSide: EdgeSide,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = OrientationPositionCalculator.DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false
    ): OverlayRect =
        OrientationPositionCalculator.calculateHandleRect(
            bounds = currentScreenBounds(),
            density = density,
            edgeSide = edgeSide,
            handleThickness = handleThickness,
            relativeEdgePosition = relativeEdgePosition,
            invertEdgeAxis = invertEdgeAxis
        )

    fun computeBulgeRect(
        edgeSide: EdgeSide,
        relativeEdgePosition: Float = OrientationPositionCalculator.DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false
    ): OverlayRect =
        OrientationPositionCalculator.calculateBulgeRect(
            bounds = currentScreenBounds(),
            density = density,
            edgeSide = edgeSide,
            relativeEdgePosition = relativeEdgePosition,
            invertEdgeAxis = invertEdgeAxis
        )

    fun computeHudRect(
        style: VolumeStyle,
        edgeSide: EdgeSide,
        hudShape: HudShape,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = OrientationPositionCalculator.DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false,
        includeBuddy: Boolean = false
    ): OverlayRect =
        OrientationPositionCalculator.calculateHudRect(
            bounds = currentScreenBounds(),
            density = density,
            style = style,
            edgeSide = edgeSide,
            hudShape = hudShape,
            handleThickness = handleThickness,
            relativeEdgePosition = relativeEdgePosition,
            invertEdgeAxis = invertEdgeAxis,
            includeBuddy = includeBuddy
        )

    fun updateLayoutParams(params: WindowManager.LayoutParams, rect: OverlayRect) {
        params.gravity = rect.anchor.toAndroidGravity()
        params.x = rect.offsetX
        params.y = rect.offsetY
        params.width = rect.width
        params.height = rect.height
    }

    fun applySystemGestureExclusion(view: View, widthPx: Int, heightPx: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (widthPx <= 0 || heightPx <= 0) {
            view.systemGestureExclusionRects = emptyList()
            return
        }
        val exclusion = OrientationPositionCalculator.calculateSystemGestureExclusionRect(
            handleWidthPx = widthPx,
            handleHeightPx = heightPx,
            density = density
        )
        view.systemGestureExclusionRects = listOf(
            Rect(
                exclusion.x,
                exclusion.y,
                exclusion.x + exclusion.width,
                exclusion.y + exclusion.height
            )
        )
    }

    private fun baseOverlayParams(
        rect: OverlayRect,
        extraFlags: Int
    ): WindowManager.LayoutParams {
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            extraFlags

        return WindowManager.LayoutParams(
            rect.width,
            rect.height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = rect.anchor.toAndroidGravity()
            x = rect.offsetX
            y = rect.offsetY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun OverlayAnchor.toAndroidGravity(): Int = when (this) {
        OverlayAnchor.LEFT_TOP -> Gravity.LEFT or Gravity.TOP
        OverlayAnchor.RIGHT_TOP -> Gravity.RIGHT or Gravity.TOP
        OverlayAnchor.TOP_LEFT -> Gravity.TOP or Gravity.LEFT
        OverlayAnchor.BOTTOM_LEFT -> Gravity.BOTTOM or Gravity.LEFT
    }
}
