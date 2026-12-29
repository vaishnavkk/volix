package com.vaishnavkk.volix.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.RenderMode
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.data.LottieFileManager
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.VolixUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Floating liquid-glass volume overlay backed by [PillGlassContainer] and [LottieAnimationView].
 *
 * Updates Lottie progress and percentage readout synchronously 1:1 from [VolixUiState] with
 * zero interpolation, easing, or catch-up delay. Uses tight Compact/Standard bounding boxes,
 * clips every stacked layer inside a single unified pill outline, and keeps the speaker icon
 * upright (0°) across all display rotations while rotating bar styles 90° CW in landscape.
 */
class VolumeHudOverlay(
    private val context: Context,
    private val windowManager: WindowManager,
    private val layoutManager: OrientationLayoutManager,
    private val lottieFileManager: LottieFileManager,
    private val scope: CoroutineScope,
    private val onEffectivePresetChanged: () -> Unit = {}
) {
    private var wrapperView: LinearLayout? = null
    private var soundSpriteView: SoundSpriteView? = null
    private var rootView: PillGlassContainer? = null
    private var lottieSlot: FrameLayout? = null
    private var lottieView: LottieAnimationView? = null
    private var streamLabelView: TextView? = null
    private var volumeTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var slotLayoutChangeListener: View.OnLayoutChangeListener? = null

    private var isAttached = false
    private var requestedPresetId: String? = null
    private var hasAppliedConfig = false
    private var useMaterialYouTint: Boolean = true
    private var showSoundSprite: Boolean = false
    private var isCustomCompositionActive: Boolean = false
    var effectivePreset: LottiePreset = LottiePreset.BUNDLED_LIQUID_BAR
        private set

    private var currentShape: HudShape = HudShape.VERTICAL_BAR
    private var contentRotationDegrees: Float = 0f
    private var currentMode: HudMode = HudMode.STANDARD

    private var loadJob: Job? = null
    private var hideJob: Job? = null
    private var currentProgress: Float = 0.5f
    private var lastDisplayedPercent: Int = -1
    private var lastDisplayedStreamLabel: String? = null

    fun attach(
        initialRect: OverlayRect,
        initialShape: HudShape,
        initialContentRotationDegrees: Float,
        initialMode: HudMode,
        initialShowSoundSprite: Boolean = false
    ) {
        if (isAttached) return
        val inflated = LayoutInflater.from(context)
            .inflate(R.layout.overlay_volume_hud, null) as LinearLayout
        val params = layoutManager.createHudLayoutParams(initialRect)

        inflated.alpha = 0f
        inflated.visibility = View.GONE

        wrapperView = inflated
        soundSpriteView = inflated.findViewById(R.id.hud_sound_sprite)
        val glass = inflated.findViewById<PillGlassContainer>(R.id.hud_container)
        rootView = glass
        val slot = glass.findViewById<FrameLayout>(R.id.hud_lottie_slot)
        lottieSlot = slot
        lottieView = glass.findViewById(R.id.hud_lottie_view)
        streamLabelView = glass.findViewById(R.id.hud_stream_label)
        volumeTextView = glass.findViewById(R.id.hud_volume_text)
        layoutParams = params
        currentMode = initialMode
        showSoundSprite = initialShowSoundSprite
        soundSpriteView?.visibility = if (initialShowSoundSprite) View.VISIBLE else View.GONE

        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            syncLottieChildDimensions(v.width, v.height)
        }
        slotLayoutChangeListener = listener
        slot.addOnLayoutChangeListener(listener)

        lottieView?.apply {
            setRenderMode(RenderMode.HARDWARE)
            repeatCount = 0
            pauseAnimation()
            progress = currentProgress
        }

        applyGlassThemeColors()
        applyShapeAndMode(initialShape, initialContentRotationDegrees, initialMode)
        windowManager.addView(inflated, params)
        isAttached = true
    }

    fun updateLayout(
        rect: OverlayRect,
        shape: HudShape,
        contentRotationDegrees: Float,
        mode: HudMode,
        showSoundSprite: Boolean = this.showSoundSprite
    ) {
        val wrapper = wrapperView ?: return
        val params = layoutParams ?: return
        if (!isAttached) return
        this.showSoundSprite = showSoundSprite
        soundSpriteView?.visibility = if (showSoundSprite) View.VISIBLE else View.GONE
        applyShapeAndMode(shape, contentRotationDegrees, mode)
        layoutManager.updateLayoutParams(params, rect)
        runCatching { windowManager.updateViewLayout(wrapper, params) }
        lottieSlot?.post {
            syncLottieChildDimensions(lottieSlot?.width ?: 0, lottieSlot?.height ?: 0)
        }
    }

    fun applyPresetAndTint(preset: LottiePreset, useMaterialYouTint: Boolean) {
        val presetChanged = requestedPresetId != preset.id
        val tintChanged = !hasAppliedConfig || this.useMaterialYouTint != useMaterialYouTint
        if (!presetChanged && !tintChanged) return

        this.useMaterialYouTint = useMaterialYouTint
        hasAppliedConfig = true

        val palette = VolumeTintPalette.fromMaterialYou(context)
        if (tintChanged) {
            applyGlassThemeColors(palette)
        }

        val view = lottieView ?: return
        val bundledRawRes = LottieFileManager.bundledRawResFor(preset.source)

        if (bundledRawRes != null) {
            requestedPresetId = preset.id
            loadJob?.cancel()
            isCustomCompositionActive = false
            val previousEffectiveSource = effectivePreset.source
            effectivePreset = preset

            if (presetChanged) {
                loadBundledPreset(view, bundledRawRes, useMaterialYouTint, palette)
            } else if (tintChanged) {
                toggleTintOnLoadedBundled(view, bundledRawRes, useMaterialYouTint, palette)
            }

            if (previousEffectiveSource != preset.source) {
                onEffectivePresetChanged()
            }
            return
        }

        if (!presetChanged) {
            if (!isCustomCompositionActive) {
                val fallbackRawRes = LottieFileManager.bundledRawResFor(effectivePreset.source) ?: return
                toggleTintOnLoadedBundled(view, fallbackRawRes, useMaterialYouTint, palette)
            } else {
                LottieMaterialYouTinter.detach(view)
                LottieMaterialYouTinter.clearBundledCallbacks(view)
            }
            return
        }

        requestedPresetId = preset.id
        loadJob?.cancel()
        loadJob = scope.launch {
            val loaded = lottieFileManager.loadComposition(preset)
            if (requestedPresetId != preset.id) return@launch
            val previousEffectiveSource = effectivePreset.source
            effectivePreset = loaded.effectivePreset
            val targetView = lottieView ?: return@launch

            if (loaded.usedFallback) {
                isCustomCompositionActive = false
                loadBundledPreset(
                    view = targetView,
                    rawResId = R.raw.minimal_vertical_liquid_bar,
                    tintEnabled = this@VolumeHudOverlay.useMaterialYouTint,
                    palette = VolumeTintPalette.fromMaterialYou(context),
                )
            } else {
                isCustomCompositionActive = true
                LottieMaterialYouTinter.detach(targetView)
                LottieMaterialYouTinter.clearBundledCallbacks(targetView)
                loaded.composition?.let { composition ->
                    targetView.setComposition(composition)
                    targetView.repeatCount = 0
                    targetView.pauseAnimation()
                    targetView.progress = currentProgress
                }
            }

            if (previousEffectiveSource != loaded.effectivePreset.source) {
                onEffectivePresetChanged()
            }
        }
    }

    fun refreshTint() {
        val palette = VolumeTintPalette.fromMaterialYou(context)
        applyGlassThemeColors(palette)
        val rawResId = LottieFileManager.bundledRawResFor(effectivePreset.source)
        if (!isCustomCompositionActive &&
            LottieMaterialYouTinter.shouldApplyDynamicTint(rawResId, useMaterialYouTint)
        ) {
            lottieView?.let { view ->
                LottieMaterialYouTinter.applyTint(view, rawResId!!, palette)
            }
        }
    }

    /**
     * Renders [VolixUiState] synchronously with ZERO interpolation, easing, or catch-up delay.
     */
    fun renderState(state: VolixUiState) {
        if (!state.isVisible) return

        val raw = state.volumeFraction
        val clamped = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
        currentProgress = clamped
        hideJob?.cancel()

        val wrapper = wrapperView ?: return
        val label = state.activeStream.label
        if (label != lastDisplayedStreamLabel) {
            streamLabelView?.text = label
            lastDisplayedStreamLabel = label
        }

        val percent = (clamped * 100f).roundToInt()
        if (percent != lastDisplayedPercent) {
            volumeTextView?.text = context.getString(R.string.percent_format, percent)
            lastDisplayedPercent = percent
        }

        // Direct 1:1 progress lock on every single touch/state emission.
        lottieView?.apply {
            pauseAnimation()
            progress = clamped
        }

        if (showSoundSprite) {
            soundSpriteView?.updateVolume(clamped)
        }

        if (wrapper.visibility != View.VISIBLE || wrapper.alpha < 1f) {
            wrapper.animate().cancel()
            wrapper.alpha = 1f
            wrapper.visibility = View.VISIBLE
        }
    }

    fun scheduleHide(timeoutMs: Long, onHidden: () -> Unit = {}) {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(timeoutMs.coerceAtLeast(300L))
            val wrapper = wrapperView ?: return@launch
            wrapper.animate().cancel()
            wrapper.animate()
                .alpha(0f)
                .setDuration(FADE_OUT_DURATION_MS)
                .withEndAction {
                    wrapper.visibility = View.GONE
                    wrapper.alpha = 0f
                    onHidden()
                }
                .start()
        }
    }

    fun detach() {
        hideJob?.cancel()
        hideJob = null
        loadJob?.cancel()
        loadJob = null

        val slot = lottieSlot
        val listener = slotLayoutChangeListener
        if (slot != null && listener != null) {
            slot.removeOnLayoutChangeListener(listener)
        }
        slotLayoutChangeListener = null

        lottieView?.let {
            LottieMaterialYouTinter.detach(it)
            LottieMaterialYouTinter.clearBundledCallbacks(it)
        }

        val wrapper = wrapperView
        if (wrapper != null) {
            wrapper.animate().cancel()
            lottieView?.cancelAnimation()
            if (isAttached) {
                runCatching { windowManager.removeViewImmediate(wrapper) }
                isAttached = false
            }
        }
        wrapperView = null
        soundSpriteView = null
        rootView = null
        lottieSlot = null
        lottieView = null
        streamLabelView = null
        volumeTextView = null
        layoutParams = null
        requestedPresetId = null
        hasAppliedConfig = false
        isCustomCompositionActive = false
        lastDisplayedPercent = -1
        lastDisplayedStreamLabel = null
        effectivePreset = LottiePreset.BUNDLED_LIQUID_BAR
    }

    private fun loadBundledPreset(
        view: LottieAnimationView,
        rawResId: Int,
        tintEnabled: Boolean,
        palette: VolumeTintPalette
    ) {
        if (LottieMaterialYouTinter.shouldApplyDynamicTint(rawResId, tintEnabled)) {
            LottieMaterialYouTinter.loadAndTint(
                lottieView = view,
                rawResId = rawResId,
                palette = palette,
                initialProgress = currentProgress,
                progressProvider = { currentProgress },
            )
        } else {
            LottieMaterialYouTinter.detach(view)
            LottieMaterialYouTinter.clearBundledCallbacks(view)
            view.setAnimation(rawResId)
            view.repeatCount = 0
            view.pauseAnimation()
            view.progress = currentProgress
            view.invalidate()
        }
    }

    private fun toggleTintOnLoadedBundled(
        view: LottieAnimationView,
        rawResId: Int,
        tintEnabled: Boolean,
        palette: VolumeTintPalette
    ) {
        if (LottieMaterialYouTinter.shouldApplyDynamicTint(rawResId, tintEnabled)) {
            if (view.composition != null) {
                LottieMaterialYouTinter.applyTint(view, rawResId, palette)
                view.pauseAnimation()
                view.progress = currentProgress
                view.invalidate()
            } else {
                LottieMaterialYouTinter.loadAndTint(
                    lottieView = view,
                    rawResId = rawResId,
                    palette = palette,
                    initialProgress = currentProgress,
                    progressProvider = { currentProgress },
                )
            }
        } else {
            val savedProgress = currentProgress
            LottieMaterialYouTinter.detach(view)
            LottieMaterialYouTinter.clearBundledCallbacks(view)
            view.setAnimation(rawResId)
            view.repeatCount = 0
            view.pauseAnimation()
            view.progress = savedProgress
            view.invalidate()
        }
    }

    private fun applyGlassThemeColors(
        palette: VolumeTintPalette = VolumeTintPalette.fromMaterialYou(context)
    ) {
        val container = rootView ?: return
        val isDark = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val useDynamic = useMaterialYouTint && !isCustomCompositionActive
        val baseColor = when {
            useDynamic -> palette.trackFill
            isDark -> Color.rgb(18, 22, 34)
            else -> Color.rgb(240, 244, 252)
        }
        val accentTint = if (useDynamic) palette.liquidEnd else Color.rgb(72, 188, 255)
        container.applyGlassTheme(
            isDark = isDark,
            baseColor = baseColor,
            accentTint = accentTint
        )

        // High-contrast typography with opposing subtle shadow so text stays crisp over
        // both empty frosted glass tracks and bright filled liquid layers.
        val isLightDynamicGlass = !isDark && useDynamic
        val primaryTextColor = if (isLightDynamicGlass) Color.rgb(18, 22, 36) else Color.WHITE
        val secondaryTextColor = if (isLightDynamicGlass) Color.rgb(38, 46, 70) else Color.rgb(236, 242, 255)
        val shadowColor = if (isLightDynamicGlass) Color.argb(175, 255, 255, 255) else Color.argb(205, 0, 0, 0)

        val spriteAccent = if (useDynamic) palette.liquidStart else Color.rgb(107, 92, 231)
        val spriteMutedBg = if (isDark) Color.rgb(42, 48, 66) else Color.rgb(225, 229, 240)
        val spriteMutedInk = if (isDark) Color.rgb(184, 192, 214) else Color.rgb(74, 80, 102)
        soundSpriteView?.applyTheme(spriteAccent, spriteMutedBg, spriteMutedInk)
        soundSpriteView?.updateVolume(currentProgress)

        streamLabelView?.apply {
            setTextColor(secondaryTextColor)
            setShadowLayer(3f * layoutManager.density, 0f, 1f * layoutManager.density, shadowColor)
        }
        volumeTextView?.apply {
            setTextColor(primaryTextColor)
            setShadowLayer(4f * layoutManager.density, 0f, 1f * layoutManager.density, shadowColor)
        }
    }

    private fun applyShapeAndMode(shape: HudShape, contentRotation: Float, mode: HudMode) {
        val container = rootView ?: return
        val slot = lottieSlot ?: return
        val shapeChanged = currentShape != shape
        val rotationChanged = contentRotationDegrees != contentRotation
        val modeChanged = currentMode != mode
        currentShape = shape
        contentRotationDegrees = contentRotation
        currentMode = mode

        val density = layoutManager.density
        val isCompact = mode == HudMode.COMPACT

        val labelSp = if (isCompact) 7.5f else 9.5f
        val valueSp = if (isCompact) 10.5f else 13f
        streamLabelView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp)
        streamLabelView?.letterSpacing = if (isCompact) 0.04f else 0.08f
        volumeTextView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, valueSp)

        if (shape == HudShape.HORIZONTAL_BAR) {
            val padH = ((if (isCompact) 9f else 13f) * density).roundToInt()
            val padV = ((if (isCompact) 5f else 7f) * density).roundToInt()
            val gap = ((if (isCompact) 5f else 8f) * density).roundToInt()
            container.orientation = LinearLayout.HORIZONTAL
            container.setPadding(padH, padV, padH, padV)
            slot.layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1f
            ).apply {
                marginStart = gap
                marginEnd = gap
            }
        } else {
            val padH = ((if (isCompact) 5f else 7f) * density).roundToInt()
            val padV = ((if (isCompact) 8f else 11f) * density).roundToInt()
            val gap = ((if (isCompact) 2f else 4f) * density).roundToInt()
            container.orientation = LinearLayout.VERTICAL
            container.setPadding(padH, padV, padH, padV)
            slot.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = gap
                bottomMargin = gap
            }
        }

        if (shapeChanged || rotationChanged || modeChanged) {
            syncLottieChildDimensions(slot.width, slot.height)
        }
    }

    private fun syncLottieChildDimensions(slotWidthPx: Int, slotHeightPx: Int) {
        val view = lottieView ?: return
        when (currentShape) {
            HudShape.HORIZONTAL_BAR -> {
                if (slotWidthPx > 0 && slotHeightPx > 0) {
                    val lp = view.layoutParams as? FrameLayout.LayoutParams
                        ?: FrameLayout.LayoutParams(slotHeightPx, slotWidthPx, Gravity.CENTER)
                    if (lp.width != slotHeightPx || lp.height != slotWidthPx || lp.gravity != Gravity.CENTER) {
                        lp.width = slotHeightPx
                        lp.height = slotWidthPx
                        lp.gravity = Gravity.CENTER
                        view.layoutParams = lp
                    }
                    view.pivotX = slotHeightPx / 2f
                    view.pivotY = slotWidthPx / 2f
                }
                view.rotation = contentRotationDegrees
            }

            HudShape.VERTICAL_BAR -> {
                if (slotWidthPx > 0 && slotHeightPx > 0) {
                    view.pivotX = slotWidthPx / 2f
                    view.pivotY = slotHeightPx / 2f
                }
                view.rotation = contentRotationDegrees
                ensureFullMatchParent(view)
            }

            HudShape.SQUARE -> {
                // Pulsing Speaker & custom animations stay upright (0°) in every rotation.
                view.rotation = 0f
                ensureFullMatchParent(view)
            }
        }
    }

    private fun ensureFullMatchParent(view: View) {
        val lp = view.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        if (lp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
            lp.height != ViewGroup.LayoutParams.MATCH_PARENT ||
            lp.gravity != Gravity.CENTER
        ) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            lp.gravity = Gravity.CENTER
            view.layoutParams = lp
        }
    }

    private companion object {
        const val FADE_OUT_DURATION_MS = 160L
    }
}
