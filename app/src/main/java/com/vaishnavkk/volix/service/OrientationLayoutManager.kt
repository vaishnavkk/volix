package com.vaishnavkk.volix.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.vaishnavkk.volix.data.model.OrientationProfile
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.ScreenBounds

/**
 * Bridges Android WindowMetrics (API 30+) and safe display fallback (API 26-29)
 * with [OrientationPositionCalculator] without using deprecated Display.getMetrics.
 */
class OrientationLayoutManager(
    private val context: Context,
    private val windowManager: WindowManager
) {
    val density: Float
        get() = context.resources.displayMetrics.density

    fun currentDisplayRotation(): com.vaishnavkk.volix.service.logic.DisplayRotation {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        val rawRotation = displayManager
            ?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
            ?.rotation
            ?: android.view.Surface.ROTATION_0
        return when (rawRotation) {
            android.view.Surface.ROTATION_90 -> com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_90
            android.view.Surface.ROTATION_180 -> com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_180
            android.view.Surface.ROTATION_270 -> com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_270
            else -> com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_0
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

    fun createHandleLayoutParams(rect: OverlayRect): WindowManager.LayoutParams {
        return baseOverlayParams(
            rect = rect,
            extraFlags = 0
        )
    }

    fun createHudLayoutParams(rect: OverlayRect): WindowManager.LayoutParams {
        return baseOverlayParams(
            rect = rect,
            extraFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        )
    }

    fun computeHandleRect(profile: OrientationProfile): OverlayRect =
        OrientationPositionCalculator.calculateHandleRect(
            bounds = currentScreenBounds(),
            density = density,
            profile = profile
        )

    fun computeHudRect(
        profile: OrientationProfile,
        hudShape: com.vaishnavkk.volix.service.logic.HudShape = com.vaishnavkk.volix.service.logic.HudShape.SQUARE,
        hudScale: Float = 1.0f
    ): OverlayRect =
        OrientationPositionCalculator.calculateHudRect(
            bounds = currentScreenBounds(),
            density = density,
            profile = profile,
            hudShape = hudShape,
            hudScale = hudScale
        )

    fun updateLayoutParams(params: WindowManager.LayoutParams, rect: OverlayRect) {
        params.x = rect.x
        params.y = rect.y
        params.width = rect.width
        params.height = rect.height
    }

    /**
     * Applies Android 10+ (API 29) system gesture exclusion rects capped at 200dp height
     * so vertical swipes on the edge handle never trigger the system Back gesture.
     */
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
            gravity = Gravity.TOP or Gravity.START
            x = rect.x
            y = rect.y
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
}
