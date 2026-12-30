package com.vaishnavkk.volix.data.model

enum class EdgeSide(val label: String) {
    LEFT("Left"),
    RIGHT("Right"),
    TOP("Top"),
    BOTTOM("Bottom");

    companion object {
        // Users choose Left or Right edge; landscape maps them onto Top/Bottom automatically.
        val SELECTABLE: List<EdgeSide> = listOf(LEFT, RIGHT)
    }
}

enum class SwipePosition(val label: String, val relativePosition: Float) {
    TOP("Top", 0.14f),
    CENTER("Center", 0.50f),
    BOTTOM("Bottom", 0.86f)
}

enum class HandleThickness(val label: String, val dpLabel: String, val dp: Float) {
    THIN("Thin", "14 dp", 14f),
    STANDARD("Standard", "22 dp", 22f),
    WIDE("Wide", "36 dp", 36f)
}

enum class AutoHideDelay(val label: String, val millis: Long) {
    SHORT("0.5s", 500L),
    MEDIUM("1s", 1000L),
    LONG("2s", 2000L)
}

enum class AudioStreamType(val label: String) {
    MUSIC("MEDIA"),
    VOICE_CALL("CALL"),
    RING("RING"),
    ALARM("ALARM")
}

/**
 * Volix v2.0.0 signature volume slider styles:
 * - [DEFAULT]: Uses Android's native system volume slider (`AudioManager.FLAG_SHOW_UI`).
 * - [IOS]: Current-gen iOS elastic black bezel bulge + wide-open white pill that morphs narrow.
 * - [ONE_UI]: Distinct Samsung One UI slim capsule track inside a frosted shell with round icon badge.
 * - [LIQUID_BAR]: Alpha-matted Lottie liquid fill bar in Signal Orange with rising bubbles.
 */
enum class VolumeStyle(val label: String) {
    DEFAULT("System"),
    IOS("iOS"),
    ONE_UI("One UI"),
    LIQUID_BAR("Liquid")
}

/**
 * Monochrome + Signal Orange theme modes.
 */
enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    OLED("OLED")
}

data class OverlaySettings(
    val serviceEnabled: Boolean = false,
    val volumeStyle: VolumeStyle = VolumeStyle.DEFAULT,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    val swipePosition: SwipePosition = SwipePosition.CENTER,
    val handleThickness: HandleThickness = HandleThickness.STANDARD,
    val showBuddy: Boolean = false,
    val handleOpacity: Float = 0.45f,
    val handleColorArgb: Long = 0xFFFF5722L,
    val sensitivity: Float = 1.0f,
    val autoDetectStream: Boolean = true,
    val autoStartOnBoot: Boolean = false,
    val autoHideDelay: AutoHideDelay = AutoHideDelay.MEDIUM
) {
    fun sanitized(): OverlaySettings = copy(
        edgeSide = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) edgeSide else EdgeSide.RIGHT,
        handleOpacity = handleOpacity.coerceIn(0f, 1f),
        sensitivity = sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY)
    )

    companion object {
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f

        val PRESET_COLORS: List<Long> = listOf(
            0xFFFF5722L, // Signal Orange
            0xFFFFFFFFL, // White
            0xFFA1A1AAL, // Silver
            0xFF3F3F46L, // Graphite
            0xFF000000L  // Black
        )
    }
}
