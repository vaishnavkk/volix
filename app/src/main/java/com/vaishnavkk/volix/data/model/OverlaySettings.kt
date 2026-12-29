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

enum class HudMode(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard")
}

enum class SwipePosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom")
}

enum class HandleThickness(val label: String, val dpLabel: String, val dp: Float) {
    THIN("Thin", "14 dp", 14f),
    STANDARD("Standard", "22 dp", 22f),
    WIDE("Wide", "36 dp", 36f)
}

enum class AudioStreamType(val label: String) {
    MUSIC("MEDIA"),
    VOICE_CALL("CALL"),
    RING("RING"),
    ALARM("ALARM")
}

enum class PresetSource {
    BUNDLED_WAVE,
    BUNDLED_SOUND_ASSISTANT,
    BUNDLED_LIQUID_BAR,
    BUNDLED_SPEAKER,
    BUNDLED_EQUALIZER,
    BUNDLED_NEON_PILL,
    CUSTOM
}

data class LottiePreset(
    val id: String,
    val name: String,
    val description: String = "",
    val source: PresetSource,
    val customFilePath: String? = null,
    val isZip: Boolean = false
) {
    val isBundled: Boolean get() = source != PresetSource.CUSTOM

    companion object {
        const val ID_WAVE = "bundled_wave_liquid_bar"
        const val ID_SOUND_ASSISTANT = "bundled_sound_assistant"
        const val ID_LIQUID_BAR = "bundled_liquid_bar"
        const val ID_SPEAKER = "bundled_pulsing_speaker"
        const val ID_EQUALIZER = "bundled_equalizer_glow"
        const val ID_NEON_PILL = "bundled_minimal_neon_pill"

        val BUNDLED_WAVE = LottiePreset(
            id = ID_WAVE,
            name = "Wave",
            description = "Flowing liquid wave edge animation",
            source = PresetSource.BUNDLED_WAVE
        )

        val BUNDLED_SOUND_ASSISTANT = LottiePreset(
            id = ID_SOUND_ASSISTANT,
            name = "Sound Assistant",
            description = "One UI-inspired segmented glowing bar",
            source = PresetSource.BUNDLED_SOUND_ASSISTANT
        )

        val BUNDLED_LIQUID_BAR = LottiePreset(
            id = ID_LIQUID_BAR,
            name = "Standard Liquid Bar",
            description = "Classic glassmorphic liquid fill bar",
            source = PresetSource.BUNDLED_LIQUID_BAR
        )

        val BUNDLED_SPEAKER = LottiePreset(
            id = ID_SPEAKER,
            name = "Pulsing Speaker",
            description = "Dynamic speaker icon with mute & wave pulse",
            source = PresetSource.BUNDLED_SPEAKER
        )

        val BUNDLED_EQUALIZER = LottiePreset(
            id = ID_EQUALIZER,
            name = "Equalizer Glow",
            description = "Reactive multi-bar equalizer track",
            source = PresetSource.BUNDLED_EQUALIZER
        )

        val BUNDLED_NEON_PILL = LottiePreset(
            id = ID_NEON_PILL,
            name = "Minimal Neon Pill",
            description = "Ultra-minimal glowing stroke & bead",
            source = PresetSource.BUNDLED_NEON_PILL
        )

        val BUNDLED_DEFAULTS: List<LottiePreset> = listOf(
            BUNDLED_WAVE,
            BUNDLED_SOUND_ASSISTANT,
            BUNDLED_LIQUID_BAR,
            BUNDLED_SPEAKER,
            BUNDLED_EQUALIZER,
            BUNDLED_NEON_PILL
        )

        val BUNDLED_IDS: Set<String> = BUNDLED_DEFAULTS.map { it.id }.toSet()
    }
}

data class OverlaySettings(
    val serviceEnabled: Boolean = false,
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    val hudMode: HudMode = HudMode.STANDARD,
    val swipePosition: SwipePosition = SwipePosition.CENTER,
    val handleThickness: HandleThickness = HandleThickness.STANDARD,
    val showSoundSprite: Boolean = false,
    val handleOpacity: Float = 0.35f,
    val handleColorArgb: Long = 0xFF6B5CE7L,
    val sensitivity: Float = 1.0f,
    val autoDetectStream: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = false,
    val hudTimeoutMs: Long = DEFAULT_HUD_TIMEOUT_MS,
    val useMaterialYouTint: Boolean = true,
    val selectedPresetId: String = LottiePreset.ID_LIQUID_BAR,
    val customPresets: List<LottiePreset> = emptyList()
) {
    val allPresets: List<LottiePreset>
        get() = LottiePreset.BUNDLED_DEFAULTS + customPresets

    val activePreset: LottiePreset
        get() = allPresets.firstOrNull { it.id == selectedPresetId }
            ?: LottiePreset.BUNDLED_LIQUID_BAR

    fun sanitized(): OverlaySettings = copy(
        edgeSide = if (edgeSide == EdgeSide.LEFT || edgeSide == EdgeSide.RIGHT) edgeSide else EdgeSide.RIGHT,
        handleOpacity = handleOpacity.coerceIn(0f, 1f),
        sensitivity = sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
        hudTimeoutMs = hudTimeoutMs.coerceIn(MIN_HUD_TIMEOUT_MS, MAX_HUD_TIMEOUT_MS)
    )

    companion object {
        const val MIN_SENSITIVITY = 0.5f
        const val MAX_SENSITIVITY = 2.5f
        const val MIN_HUD_TIMEOUT_MS = 500L
        const val MAX_HUD_TIMEOUT_MS = 5000L
        const val DEFAULT_HUD_TIMEOUT_MS = 1500L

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
