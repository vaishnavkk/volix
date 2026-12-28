package com.vaishnavkk.volix.data.model

enum class EdgeSide(val label: String) {
    LEFT("Left"),
    RIGHT("Right"),
    TOP("Top"),
    BOTTOM("Bottom");

    companion object {
        val SELECTABLE: List<EdgeSide> = listOf(LEFT, RIGHT, TOP)
    }
}

enum class HudPosition(val label: String) {
    NEAR_EDGE("Near Edge"),
    CENTER("Center"),
    TOP_CENTER("Top"),
    BOTTOM_CENTER("Bottom")
}

enum class AudioStreamType(val label: String) {
    MUSIC("MEDIA"),
    VOICE_CALL("CALL"),
    RING("RING"),
    ALARM("ALARM")
}

enum class PresetSource {
    BUNDLED_LIQUID_BAR,
    BUNDLED_SPEAKER,
    CUSTOM
}

data class LottiePreset(
    val id: String,
    val name: String,
    val source: PresetSource,
    val customFilePath: String? = null,
    val isZip: Boolean = false
) {
    val isBundled: Boolean get() = source != PresetSource.CUSTOM

    companion object {
        const val ID_LIQUID_BAR = "bundled_liquid_bar"
        const val ID_SPEAKER = "bundled_pulsing_speaker"

        val BUNDLED_LIQUID_BAR = LottiePreset(
            id = ID_LIQUID_BAR,
            name = "Minimal Liquid Bar",
            source = PresetSource.BUNDLED_LIQUID_BAR
        )

        val BUNDLED_SPEAKER = LottiePreset(
            id = ID_SPEAKER,
            name = "Pulsing Speaker",
            source = PresetSource.BUNDLED_SPEAKER
        )

        val BUNDLED_DEFAULTS: List<LottiePreset> = listOf(BUNDLED_LIQUID_BAR, BUNDLED_SPEAKER)
    }
}

data class OrientationProfile(
    val enabled: Boolean = true,
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    val positionPercent: Float = 0.5f,
    val handleLengthDp: Int = 140,
    val handleThicknessDp: Int = 20,
    val handleOpacity: Float = 0.35f,
    val handleColorArgb: Long = 0xFF6B5CE7L,
    val sensitivity: Float = 1.0f,
    val hudSizeDp: Int = 140,
    val hudPosition: HudPosition = HudPosition.NEAR_EDGE
) {
    fun sanitized(): OrientationProfile = copy(
        positionPercent = positionPercent.coerceIn(0f, 1f),
        handleLengthDp = handleLengthDp.coerceIn(MIN_LENGTH_DP, MAX_LENGTH_DP),
        handleThicknessDp = handleThicknessDp.coerceIn(MIN_THICKNESS_DP, MAX_THICKNESS_DP),
        handleOpacity = handleOpacity.coerceIn(0f, 1f),
        sensitivity = sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
        hudSizeDp = hudSizeDp.coerceIn(MIN_HUD_SIZE_DP, MAX_HUD_SIZE_DP)
    )

    companion object {
        const val MIN_LENGTH_DP = 60
        const val MAX_LENGTH_DP = 240
        const val MIN_THICKNESS_DP = 12
        const val MAX_THICKNESS_DP = 40
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        const val MIN_HUD_SIZE_DP = 96
        const val MAX_HUD_SIZE_DP = 220

        val DEFAULT_PORTRAIT = OrientationProfile(
            enabled = true,
            edgeSide = EdgeSide.RIGHT,
            positionPercent = 0.5f,
            handleLengthDp = 140,
            handleThicknessDp = 20,
            handleOpacity = 0.35f,
            handleColorArgb = 0xFF6B5CE7L,
            sensitivity = 1.0f,
            hudSizeDp = 140,
            hudPosition = HudPosition.NEAR_EDGE
        )

        val DEFAULT_LANDSCAPE = OrientationProfile(
            enabled = true,
            edgeSide = EdgeSide.TOP,
            positionPercent = 0.5f,
            handleLengthDp = 160,
            handleThicknessDp = 18,
            handleOpacity = 0.30f,
            handleColorArgb = 0xFF00D6F5L,
            sensitivity = 1.0f,
            hudSizeDp = 128,
            hudPosition = HudPosition.TOP_CENTER
        )

        val PRESET_COLORS: List<Long> = listOf(
            0xFF6B5CE7L, // Indigo Violet
            0xFF00D6F5L, // Cyan Glow
            0xFF34D399L, // Mint Green
            0xFFF59E0BL, // Amber
            0xFFFB7185L, // Coral Rose
            0xFFE2E8F0L  // Soft Ice
        )
    }
}

data class OverlaySettings(
    val serviceEnabled: Boolean = false,
    val autoDetectStream: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = false,
    val hudTimeoutMs: Long = DEFAULT_HUD_TIMEOUT_MS,
    val hudScale: Float = DEFAULT_HUD_SCALE,
    val useMaterialYouTint: Boolean = true,
    val selectedPresetId: String = LottiePreset.ID_LIQUID_BAR,
    val customPresets: List<LottiePreset> = emptyList(),
    val portraitProfile: OrientationProfile = OrientationProfile.DEFAULT_PORTRAIT,
    val landscapeProfile: OrientationProfile = OrientationProfile.DEFAULT_LANDSCAPE
) {
    val allPresets: List<LottiePreset>
        get() = LottiePreset.BUNDLED_DEFAULTS + customPresets

    val activePreset: LottiePreset
        get() = allPresets.firstOrNull { it.id == selectedPresetId }
            ?: LottiePreset.BUNDLED_LIQUID_BAR

    companion object {
        const val MIN_HUD_TIMEOUT_MS = 500L
        const val MAX_HUD_TIMEOUT_MS = 5000L
        const val DEFAULT_HUD_TIMEOUT_MS = 1500L

        const val MIN_HUD_SCALE = 0.5f
        const val MAX_HUD_SCALE = 1.2f
        const val DEFAULT_HUD_SCALE = 1.0f
        const val COMPACT_HUD_SCALE = 0.6f
        const val STANDARD_HUD_SCALE = 1.0f
        const val LARGE_HUD_SCALE = 1.2f
    }
}
