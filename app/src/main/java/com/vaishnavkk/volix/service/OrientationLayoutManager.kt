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
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.ScreenBounds

/**
 * Bridges WindowMetrics (API 30+), safe display fallback (API 26–29), and DisplayRotation
 * with tight gravity-anchored WindowManager.LayoutParams bounds (zero dead padding).
 */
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
        mode: HudMode,
        edgeSide: EdgeSide,
        swipePosition: SwipePosition = SwipePosition.CENTER,
        handleThickness: HandleThickness = HandleThickness.STANDARD
    ): OverlayRect =
        OrientationPositionCalculator.calculateHandleRect(
            bounds = currentScreenBounds(),
            density = density,
            mode = mode,
            edgeSide = edgeSide,
            swipePosition = swipePosition,
            handleThickness = handleThickness
        )

    fun computeHudRect(
        mode: HudMode,
        edgeSide: EdgeSide,
        hudShape: HudShape,
        swipePosition: SwipePosition = SwipePosition.CENTER,
        includeSoundSprite: Boolean = false
    ): OverlayRect =
        OrientationPositionCalculator.calculateHudRect(
            bounds = currentScreenBounds(),
            density = density,
            mode = mode,
            edgeSide = edgeSide,
            hudShape = hudShape,
            swipePosition = swipePosition,
            includeSoundSprite = includeSoundSprite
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
        OverlayAnchor.START_CENTER_VERTICAL -> Gravity.START or Gravity.CENTER_VERTICAL
        OverlayAnchor.END_CENTER_VERTICAL -> Gravity.END or Gravity.CENTER_VERTICAL
        OverlayAnchor.TOP_CENTER_HORIZONTAL -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
        OverlayAnchor.BOTTOM_CENTER_HORIZONTAL -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    }
}
