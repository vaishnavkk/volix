package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.data.model.SwipePosition
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HudShape {
    SQUARE,
    VERTICAL_BAR,
    HORIZONTAL_BAR
}

enum class DisplayRotation {
    ROTATION_0,   // Upright portrait
    ROTATION_90,  // Landscape (camera on left)
    ROTATION_180, // Upside-down portrait
    ROTATION_270  // Landscape (camera on right)
}

enum class OverlayAnchor {
    START_CENTER_VERTICAL,
    END_CENTER_VERTICAL,
    TOP_CENTER_HORIZONTAL,
    BOTTOM_CENTER_HORIZONTAL
}

data class EffectiveEdgeLayout(
    val edgeSide: EdgeSide,
    val barRotationDegrees: Float,
    val increaseOnPositiveDelta: Boolean,
    val isLandscape: Boolean
)

data class ScreenBounds(
    val widthPx: Int,
    val heightPx: Int,
    val insetTopPx: Int = 0,
    val insetBottomPx: Int = 0,
    val insetLeftPx: Int = 0,
    val insetRightPx: Int = 0
) {
    val usableWidthPx: Int get() = (widthPx - insetLeftPx - insetRightPx).coerceAtLeast(1)
    val usableHeightPx: Int get() = (heightPx - insetTopPx - insetBottomPx).coerceAtLeast(1)
}

data class OverlayRect(
    val anchor: OverlayAnchor,
    val offsetX: Int,
    val offsetY: Int,
    val width: Int,
    val height: Int
)

/**
 * Pure Kotlin layout calculator computing tight, zero-dead-padding WindowManager bounds
 * from [HudMode] (Compact / Standard), [SwipePosition] (Top / Center / Bottom),
 * [HandleThickness] (screen-guard safe swipe width), selected edge (Left / Right),
 * optional sound sprite buddy space, and [DisplayRotation].
 */
object OrientationPositionCalculator {

    const val MAX_EXCLUSION_HEIGHT_DP = 200f

    // Tight Compact mode dimensions
    const val COMPACT_HANDLE_LENGTH_DP = 120f
    const val COMPACT_HANDLE_THICKNESS_DP = 16f
    const val COMPACT_BAR_THICKNESS_DP = 56f
    const val COMPACT_BAR_LENGTH_DP = 178f
    const val COMPACT_SQUARE_DP = 96f
    const val COMPACT_EDGE_GAP_DP = 10f

    // Comfortable One UI-inspired Standard mode dimensions
    const val STANDARD_HANDLE_LENGTH_DP = 156f
    const val STANDARD_HANDLE_THICKNESS_DP = 22f
    const val STANDARD_BAR_THICKNESS_DP = 76f
    const val STANDARD_BAR_LENGTH_DP = 228f
    const val STANDARD_SQUARE_DP = 128f
    const val STANDARD_EDGE_GAP_DP = 14f

    // Vertical allowance reserved strictly above the pill when optional playful blob sprite is enabled
    const val SOUND_SPRITE_HEIGHT_DP = 28f
    const val SOUND_SPRITE_GAP_DP = 6f
    const val SOUND_SPRITE_EXTRA_HEIGHT_DP = SOUND_SPRITE_HEIGHT_DP + SOUND_SPRITE_GAP_DP

    // Fraction of remaining vertical half-span used by Top / Bottom positions (keeps clear of bars)
    const val VERTICAL_POSITION_FACTOR = 0.68f

    /**
     * Maps the user's Left / Right edge choice across all four display rotations.
     *
     * In both landscape rotations ([DisplayRotation.ROTATION_90] and [DisplayRotation.ROTATION_270]),
     * the liquid bar rotates 90° clockwise (`barRotationDegrees = 90f`), filling left-to-right so
     * swiping right (`+dx`) increases volume. The speaker icon and optional sound sprite stay
     * upright (`0f`) so the viewer always sees a consistent orientation.
     */
    fun resolvePhysicalEdgeLayout(
        userEdgeSide: EdgeSide,
        rotation: DisplayRotation
    ): EffectiveEdgeLayout {
        val baseSide = if (userEdgeSide == EdgeSide.LEFT) EdgeSide.LEFT else EdgeSide.RIGHT
        return when (rotation) {
            DisplayRotation.ROTATION_0 -> EffectiveEdgeLayout(
                edgeSide = baseSide,
                barRotationDegrees = 0f,
                increaseOnPositiveDelta = false, // swipe UP increases volume
                isLandscape = false
            )

            DisplayRotation.ROTATION_180 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.LEFT else EdgeSide.RIGHT,
                barRotationDegrees = 180f,
                increaseOnPositiveDelta = true, // swipe DOWN increases volume
                isLandscape = false
            )

            // Landscape (camera on left): RIGHT edge -> TOP, LEFT edge -> BOTTOM
            DisplayRotation.ROTATION_90 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.TOP else EdgeSide.BOTTOM,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true, // swipe RIGHT increases along 90° CW bar
                isLandscape = true
            )

            // Landscape (camera on right): RIGHT edge -> BOTTOM, LEFT edge -> TOP
            DisplayRotation.ROTATION_270 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.BOTTOM else EdgeSide.TOP,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true, // swipe RIGHT increases along 90° CW bar
                isLandscape = true
            )
        }
    }

    fun resolveHudShape(
        presetSource: PresetSource,
        barRotationDegrees: Float
    ): HudShape = when (presetSource) {
        PresetSource.BUNDLED_SPEAKER,
        PresetSource.CUSTOM -> HudShape.SQUARE

        PresetSource.BUNDLED_WAVE,
        PresetSource.BUNDLED_SOUND_ASSISTANT,
        PresetSource.BUNDLED_LIQUID_BAR,
        PresetSource.BUNDLED_EQUALIZER,
        PresetSource.BUNDLED_NEON_PILL -> {
            if (abs(barRotationDegrees) == 90f) HudShape.HORIZONTAL_BAR else HudShape.VERTICAL_BAR
        }
    }

    /**
     * Speaker and custom animations always stay upright (0°); bar presets rotate with the screen.
     */
    fun resolveContentRotationDegrees(
        presetSource: PresetSource,
        barRotationDegrees: Float
    ): Float = when (presetSource) {
        PresetSource.BUNDLED_SPEAKER,
        PresetSource.CUSTOM -> 0f
        else -> barRotationDegrees
    }

    fun handleThicknessDp(
        mode: HudMode,
        thickness: HandleThickness = HandleThickness.STANDARD
    ): Float = when (thickness) {
        HandleThickness.THIN -> HandleThickness.THIN.dp
        HandleThickness.WIDE -> HandleThickness.WIDE.dp
        HandleThickness.STANDARD -> if (mode == HudMode.COMPACT) COMPACT_HANDLE_THICKNESS_DP else STANDARD_HANDLE_THICKNESS_DP
    }

    fun handleLengthDp(mode: HudMode): Float =
        if (mode == HudMode.COMPACT) COMPACT_HANDLE_LENGTH_DP else STANDARD_HANDLE_LENGTH_DP

    /**
     * Computes vertical `Gravity.CENTER_VERTICAL` offset for portrait Top / Center / Bottom
     * placement while keeping the view completely inside safe usable insets.
     */
    internal fun verticalOffsetPx(
        bounds: ScreenBounds,
        viewHeightPx: Int,
        swipePosition: SwipePosition
    ): Int {
        val centerOffsetY = (bounds.insetTopPx - bounds.insetBottomPx) / 2
        val maxShift = ((bounds.usableHeightPx - viewHeightPx) / 2).coerceAtLeast(0)
        val shift = (maxShift * VERTICAL_POSITION_FACTOR).roundToInt()
        return when (swipePosition) {
            SwipePosition.TOP -> centerOffsetY - shift
            SwipePosition.CENTER -> centerOffsetY
            SwipePosition.BOTTOM -> centerOffsetY + shift
        }
    }

    fun calculateHandleRect(
        bounds: ScreenBounds,
        density: Float,
        mode: HudMode,
        edgeSide: EdgeSide,
        swipePosition: SwipePosition = SwipePosition.CENTER,
        handleThickness: HandleThickness = HandleThickness.STANDARD
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val lengthPx = (handleLengthDp(mode) * safeDensity).roundToInt().coerceAtLeast(1)
        val thicknessPx = (handleThicknessDp(mode, handleThickness) * safeDensity).roundToInt().coerceAtLeast(1)
        val centerOffsetX = (bounds.insetLeftPx - bounds.insetRightPx) / 2

        return when (edgeSide) {
            EdgeSide.LEFT -> {
                val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
                OverlayRect(
                    anchor = OverlayAnchor.START_CENTER_VERTICAL,
                    offsetX = bounds.insetLeftPx,
                    offsetY = verticalOffsetPx(bounds, h, swipePosition),
                    width = thicknessPx.coerceAtMost(bounds.usableWidthPx),
                    height = h
                )
            }

            EdgeSide.RIGHT -> {
                val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
                OverlayRect(
                    anchor = OverlayAnchor.END_CENTER_VERTICAL,
                    offsetX = bounds.insetRightPx,
                    offsetY = verticalOffsetPx(bounds, h, swipePosition),
                    width = thicknessPx.coerceAtMost(bounds.usableWidthPx),
                    height = h
                )
            }

            // Landscape edges always auto-center horizontally for movies and games.
            EdgeSide.TOP -> OverlayRect(
                anchor = OverlayAnchor.TOP_CENTER_HORIZONTAL,
                offsetX = centerOffsetX,
                offsetY = bounds.insetTopPx,
                width = lengthPx.coerceAtMost(bounds.usableWidthPx),
                height = thicknessPx.coerceAtMost(bounds.usableHeightPx)
            )

            EdgeSide.BOTTOM -> OverlayRect(
                anchor = OverlayAnchor.BOTTOM_CENTER_HORIZONTAL,
                offsetX = centerOffsetX,
                offsetY = bounds.insetBottomPx,
                width = lengthPx.coerceAtMost(bounds.usableWidthPx),
                height = thicknessPx.coerceAtMost(bounds.usableHeightPx)
            )
        }
    }

    /**
     * Computes tight WindowManager bounds pinned near the active physical edge so the
     * floating glass pill never reserves dead transparent touch-blocking padding.
     */
    fun calculateHudRect(
        bounds: ScreenBounds,
        density: Float,
        mode: HudMode,
        edgeSide: EdgeSide,
        hudShape: HudShape,
        swipePosition: SwipePosition = SwipePosition.CENTER,
        includeSoundSprite: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val isCompact = mode == HudMode.COMPACT
        val barThick = (if (isCompact) COMPACT_BAR_THICKNESS_DP else STANDARD_BAR_THICKNESS_DP) * safeDensity
        val barLen = (if (isCompact) COMPACT_BAR_LENGTH_DP else STANDARD_BAR_LENGTH_DP) * safeDensity
        val square = (if (isCompact) COMPACT_SQUARE_DP else STANDARD_SQUARE_DP) * safeDensity
        val edgeGap = ((if (isCompact) COMPACT_EDGE_GAP_DP else STANDARD_EDGE_GAP_DP) * safeDensity).roundToInt()
        val spriteExtraPx = if (includeSoundSprite) {
            (SOUND_SPRITE_EXTRA_HEIGHT_DP * safeDensity).roundToInt()
        } else {
            0
        }

        val (desiredW, desiredH) = when (hudShape) {
            HudShape.VERTICAL_BAR -> barThick.roundToInt() to (barLen.roundToInt() + spriteExtraPx)
            HudShape.HORIZONTAL_BAR -> barLen.roundToInt() to (barThick.roundToInt() + spriteExtraPx)
            HudShape.SQUARE -> square.roundToInt() to (square.roundToInt() + spriteExtraPx)
        }

        val hudWidth = desiredW.coerceIn(1, bounds.usableWidthPx)
        val hudHeight = desiredH.coerceIn(1, bounds.usableHeightPx)
        val centerOffsetX = (bounds.insetLeftPx - bounds.insetRightPx) / 2

        return when (edgeSide) {
            EdgeSide.LEFT -> OverlayRect(
                anchor = OverlayAnchor.START_CENTER_VERTICAL,
                offsetX = (bounds.insetLeftPx + edgeGap)
                    .coerceAtMost((bounds.widthPx - bounds.insetRightPx - hudWidth).coerceAtLeast(0)),
                offsetY = verticalOffsetPx(bounds, hudHeight, swipePosition),
                width = hudWidth,
                height = hudHeight
            )

            EdgeSide.RIGHT -> OverlayRect(
                anchor = OverlayAnchor.END_CENTER_VERTICAL,
                offsetX = (bounds.insetRightPx + edgeGap)
                    .coerceAtMost((bounds.widthPx - bounds.insetLeftPx - hudWidth).coerceAtLeast(0)),
                offsetY = verticalOffsetPx(bounds, hudHeight, swipePosition),
                width = hudWidth,
                height = hudHeight
            )

            EdgeSide.TOP -> OverlayRect(
                anchor = OverlayAnchor.TOP_CENTER_HORIZONTAL,
                offsetX = centerOffsetX,
                offsetY = (bounds.insetTopPx + edgeGap)
                    .coerceAtMost((bounds.heightPx - bounds.insetBottomPx - hudHeight).coerceAtLeast(0)),
                width = hudWidth,
                height = hudHeight
            )

            EdgeSide.BOTTOM -> OverlayRect(
                anchor = OverlayAnchor.BOTTOM_CENTER_HORIZONTAL,
                offsetX = centerOffsetX,
                offsetY = (bounds.insetBottomPx + edgeGap)
                    .coerceAtMost((bounds.heightPx - bounds.insetTopPx - hudHeight).coerceAtLeast(0)),
                width = hudWidth,
                height = hudHeight
            )
        }
    }

    /**
     * Returns a view-local exclusion rectangle capped at Android's 200dp per-edge
     * system gesture exclusion limit.
     */
    fun calculateSystemGestureExclusionRect(
        handleWidthPx: Int,
        handleHeightPx: Int,
        density: Float
    ): SimpleRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val safeW = handleWidthPx.coerceAtLeast(0)
        val safeH = handleHeightPx.coerceAtLeast(0)
        val maxExclusionPx = (MAX_EXCLUSION_HEIGHT_DP * safeDensity).roundToInt().coerceAtLeast(1)

        if (safeH <= maxExclusionPx) {
            return SimpleRect(x = 0, y = 0, width = safeW, height = safeH)
        }

        val topOffset = (safeH - maxExclusionPx) / 2
        return SimpleRect(
            x = 0,
            y = topOffset,
            width = safeW,
            height = maxExclusionPx
        )
    }
}

data class SimpleRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)
