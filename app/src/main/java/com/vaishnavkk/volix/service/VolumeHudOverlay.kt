package com.vaishnavkk.volix.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.RenderMode
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.data.LottieFileManager
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.VolixUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight floating volume HUD backed by [LottieAnimationView] (zero Compose runtime)
 * inside a non-touchable TYPE_APPLICATION_OVERLAY window.
 *
 * Driven from [VolixUiState]: renders synchronously with zero lag while dragging,
 * scales uniformly across container, corner radius, typography, and inner track from
 * 0.5x to 1.2x, and supports full 0° / +90° / -90° / 180° liquid bar rotation.
 */
class VolumeHudOverlay(
    private val context: Context,
    private val windowManager: WindowManager,
    private val layoutManager: OrientationLayoutManager,
    private val lottieFileManager: LottieFileManager,
    private val scope: CoroutineScope,
    private val onEffectivePresetChanged: () -> Unit = {}
) {
    private var rootView: LinearLayout? = null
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
    private var isCustomCompositionActive: Boolean = false
    var effectivePreset: LottiePreset = LottiePreset.BUNDLED_LIQUID_BAR
        private set
    private var currentShape: HudShape = HudShape.VERTICAL_BAR
    private var barRotationDegrees: Float = 0f
    private var hudScale: Float = OverlaySettings.DEFAULT_HUD_SCALE

    private var loadJob: Job? = null
    private var hideJob: Job? = null
    private var progressAnimator: ValueAnimator? = null
    private var currentProgress = 0.5f
    private var displayedProgress = 0.5f
    private var lastDisplayedPercent = -1
    private var lastDisplayedStreamLabel: String? = null
    private var lastBoundaryPulseAtMs = 0L

    private val popInterpolator = OvershootInterpolator(1.35f)
    private val smoothInterpolator = DecelerateInterpolator(1.8f)

    fun attach(
        initialRect: OverlayRect,
        initialShape: HudShape,
        initialBarRotationDegrees: Float = 0f,
        initialHudScale: Float = OverlaySettings.DEFAULT_HUD_SCALE
    ) {
        if (isAttached) return
        val inflated = LayoutInflater.from(context)
            .inflate(R.layout.overlay_volume_hud, null) as LinearLayout
        val params = layoutManager.createHudLayoutParams(initialRect)

        inflated.alpha = 0f
        inflated.visibility = View.GONE

        rootView = inflated
        val slot = inflated.findViewById<FrameLayout>(R.id.hud_lottie_slot)
        lottieSlot = slot
        lottieView = inflated.findViewById(R.id.hud_lottie_view)
        streamLabelView = inflated.findViewById(R.id.hud_stream_label)
        volumeTextView = inflated.findViewById(R.id.hud_volume_text)
        layoutParams = params
        hudScale = initialHudScale.coerceIn(
            OverlaySettings.MIN_HUD_SCALE,
            OverlaySettings.MAX_HUD_SCALE
        )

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

        applyCardThemeColors()
        applyShape(initialShape, initialBarRotationDegrees, hudScale)
        windowManager.addView(inflated, params)
        isAttached = true
    }

    fun updateLayout(
        rect: OverlayRect,
        shape: HudShape,
        barRotationDegrees: Float = 0f,
        hudScale: Float = this.hudScale
    ) {
        val view = rootView ?: return
        val params = layoutParams ?: return
        if (!isAttached) return
        val clampedScale = hudScale.coerceIn(
            OverlaySettings.MIN_HUD_SCALE,
            OverlaySettings.MAX_HUD_SCALE
        )
        val scaleChanged = this.hudScale != clampedScale
        this.hudScale = clampedScale
        if (scaleChanged) {
            applyCardThemeColors()
        }
        applyShape(shape, barRotationDegrees, clampedScale)
        layoutManager.updateLayoutParams(params, rect)
        runCatching { windowManager.updateViewLayout(view, params) }
        lottieSlot?.post {
            syncLottieChildDimensions(lottieSlot?.width ?: 0, lottieSlot?.height ?: 0)
        }
    }

    /**
     * Applies preset and dynamic Material You tint changes live without restarting
     * the overlay service. Skips redundant work if neither changed.
     */
    fun applyPresetAndTint(preset: LottiePreset, useMaterialYouTint: Boolean) {
        val presetChanged = requestedPresetId != preset.id
        val tintChanged = !hasAppliedConfig || this.useMaterialYouTint != useMaterialYouTint
        if (!presetChanged && !tintChanged) return

        this.useMaterialYouTint = useMaterialYouTint
        hasAppliedConfig = true

        val palette = VolumeTintPalette.fromMaterialYou(context)
        if (tintChanged) {
            applyCardThemeColors(palette)
        }

        val view = lottieView ?: return
        val bundledRawRes = preset.bundledRawResId()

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

        // Custom preset path: either load a new custom file, or handle a tint toggle on an active fallback.
        if (!presetChanged) {
            if (!isCustomCompositionActive) {
                val fallbackRawRes = effectivePreset.bundledRawResId() ?: return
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

    /**
     * Re-applies dynamic Material You colors on dark/light flips or wallpaper changes
     * inside Service.onConfigurationChanged() only when dynamic tint is enabled and a
     * bundled preset is active.
     */
    fun refreshTint() {
        val palette = VolumeTintPalette.fromMaterialYou(context)
        applyCardThemeColors(palette)
        val rawResId = effectivePreset.bundledRawResId()
        if (!isCustomCompositionActive &&
            LottieMaterialYouTinter.shouldApplyDynamicTint(rawResId, useMaterialYouTint)
        ) {
            lottieView?.let { view ->
                LottieMaterialYouTinter.applyTint(view, rawResId!!, palette)
            }
        }
    }

    /**
     * Renders the unified [VolixUiState]. When [VolixUiState.isDragging] is true,
     * updates Lottie progress and text synchronously with zero animation lag.
     */
    fun renderState(state: VolixUiState) {
        if (state.isVisible) {
            showScrubProgress(
                progress = state.volumeFraction,
                streamLabel = state.activeStream.label,
                immediate = state.isDragging
            )
        }
    }

    fun showScrubProgress(
        progress: Float,
        streamLabel: String,
        immediate: Boolean = false
    ) {
        val clamped = progress.coerceIn(0f, 1f)
        val previousProgress = currentProgress
        currentProgress = clamped
        hideJob?.cancel()

        val view = rootView ?: return
        if (streamLabel != lastDisplayedStreamLabel) {
            streamLabelView?.text = streamLabel
            lastDisplayedStreamLabel = streamLabel
        }
        val percent = (clamped * 100f).roundToInt()
        if (percent != lastDisplayedPercent) {
            volumeTextView?.text = context.getString(R.string.percent_format, percent)
            lastDisplayedPercent = percent
        }

        val wasHidden = view.visibility != View.VISIBLE
        if (wasHidden) {
            progressAnimator?.cancel()
            displayedProgress = clamped
            lottieView?.apply {
                pauseAnimation()
                this.progress = clamped
            }
            if (view.width > 0 && view.height > 0) {
                view.pivotX = view.width / 2f
                view.pivotY = view.height / 2f
            }
            view.animate().cancel()
            view.alpha = 1f
            view.scaleX = 0.90f
            view.scaleY = 0.90f
            view.visibility = View.VISIBLE
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(POP_IN_DURATION_MS)
                .setInterpolator(popInterpolator)
                .start()
        } else {
            if (immediate) {
                progressAnimator?.cancel()
                displayedProgress = clamped
                lottieView?.apply {
                    pauseAnimation()
                    this.progress = clamped
                }
            } else {
                animateProgressTo(clamped)
            }
            if (view.alpha < 0.99f || view.scaleX < 0.99f) {
                view.animate().cancel()
                view.alpha = 1f
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(RESUME_SCALE_DURATION_MS)
                    .setInterpolator(popInterpolator)
                    .start()
            } else if ((clamped == 0f || clamped == 1f) && previousProgress != clamped) {
                val now = SystemClock.uptimeMillis()
                if (now - lastBoundaryPulseAtMs > BOUNDARY_PULSE_COOLDOWN_MS) {
                    lastBoundaryPulseAtMs = now
                    pulseBoundary(view)
                }
            }
        }
    }

    fun scheduleHide(timeoutMs: Long, onHidden: () -> Unit = {}) {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(timeoutMs.coerceAtLeast(300L))
            val view = rootView ?: return@launch
            if (view.width > 0 && view.height > 0) {
                view.pivotX = view.width / 2f
                view.pivotY = view.height / 2f
            }
            view.animate().cancel()
            view.animate()
                .alpha(0f)
                .scaleX(0.92f)
                .scaleY(0.92f)
                .setDuration(FADE_OUT_DURATION_MS)
                .setInterpolator(smoothInterpolator)
                .withEndAction {
                    view.visibility = View.GONE
                    view.scaleX = 1f
                    view.scaleY = 1f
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
        progressAnimator?.cancel()
        progressAnimator = null

        val slot = lottieSlot
        val listener = slotLayoutChangeListener
        if (slot != null && listener != null) {
            slot.removeOnLayoutChangeListener(listener)
        }
        slotLayoutChangeListener = null

        lottieView?.let { LottieMaterialYouTinter.detach(it) }

        val view = rootView
        if (view != null) {
            view.animate().cancel()
            lottieView?.cancelAnimation()
            if (isAttached) {
                runCatching { windowManager.removeViewImmediate(view) }
                isAttached = false
            }
        }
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

    private fun animateProgressTo(target: Float) {
        val view = lottieView ?: return
        view.pauseAnimation()
        if (abs(target - displayedProgress) < 0.002f) {
            progressAnimator?.cancel()
            displayedProgress = target
            view.progress = target
            return
        }

        progressAnimator?.cancel()
        val start = displayedProgress
        progressAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = PROGRESS_CHASE_DURATION_MS
            interpolator = smoothInterpolator
            addUpdateListener { anim ->
                val value = (anim.animatedValue as Float).coerceIn(0f, 1f)
                displayedProgress = value
                lottieView?.progress = value
            }
            start()
        }
    }

    private fun pulseBoundary(view: View) {
        if (view.width > 0 && view.height > 0) {
            view.pivotX = view.width / 2f
            view.pivotY = view.height / 2f
        }
        view.animate().cancel()
        view.animate()
            .scaleX(BOUNDARY_PULSE_SCALE)
            .scaleY(BOUNDARY_PULSE_SCALE)
            .setDuration(70L)
            .setInterpolator(smoothInterpolator)
            .withEndAction {
                if (rootView === view) {
                    view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(110L)
                        .setInterpolator(popInterpolator)
                        .start()
                }
            }
            .start()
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
                )
            }
        } else {
            // In lottie 6.6.2, GradientFillContent.addValueCallback(GRADIENT_COLOR, null)
            // does not clear linearGradientCache/radialGradientCache, so reload the cached
            // raw preset cleanly after clearing callbacks to restore original colors.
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

    private fun LottiePreset.bundledRawResId(): Int? = when (source) {
        PresetSource.BUNDLED_LIQUID_BAR -> R.raw.minimal_vertical_liquid_bar
        PresetSource.BUNDLED_SPEAKER -> R.raw.pulsing_speaker_icon
        PresetSource.CUSTOM -> null
    }

    private fun applyCardThemeColors(
        palette: VolumeTintPalette = VolumeTintPalette.fromMaterialYou(context)
    ) {
        val container = rootView ?: return
        val density = layoutManager.density
        val scale = hudScale
        val useDynamicCard = useMaterialYouTint && !isCustomCompositionActive
        val fillColor = if (useDynamicCard) {
            ColorUtils.setAlphaComponent(palette.trackFill, 232)
        } else {
            Color.argb(217, 22, 25, 37)
        }
        val strokeColor = if (useDynamicCard) {
            ColorUtils.setAlphaComponent(palette.trackBorder, 96)
        } else {
            Color.argb(51, 255, 255, 255)
        }
        val labelColor = if (useDynamicCard) {
            ColorUtils.setAlphaComponent(palette.ticks, 195)
        } else {
            Color.rgb(184, 192, 224)
        }
        val valueColor = if (useDynamicCard) palette.ticks else Color.WHITE

        val cardBackground = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (28f * density * scale).coerceAtLeast(12f * density)
            setColor(fillColor)
            setStroke((1f * density * scale).roundToInt().coerceAtLeast(1), strokeColor)
        }
        container.background = cardBackground
        streamLabelView?.setTextColor(labelColor)
        volumeTextView?.setTextColor(valueColor)
    }

    private fun applyShape(shape: HudShape, rotationDegrees: Float, scale: Float) {
        val container = rootView ?: return
        val slot = lottieSlot ?: return
        val shapeChanged = currentShape != shape
        val rotationChanged = barRotationDegrees != rotationDegrees
        currentShape = shape
        barRotationDegrees = rotationDegrees

        val density = layoutManager.density
        // Scale typography proportionally while maintaining legible minimums at 0.5x–0.6x.
        val labelSizeSp = (BASE_LABEL_SP * scale).coerceAtLeast(MIN_LABEL_SP)
        val valueSizeSp = (BASE_VALUE_SP * scale).coerceAtLeast(MIN_VALUE_SP)
        streamLabelView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSizeSp)
        streamLabelView?.letterSpacing = if (scale < 0.75f) 0.03f else 0.08f
        volumeTextView?.setTextSize(TypedValue.COMPLEX_UNIT_SP, valueSizeSp)

        if (shape == HudShape.HORIZONTAL_BAR) {
            val padH = (12f * density * scale).roundToInt().coerceAtLeast((6f * density).roundToInt())
            val padV = (8f * density * scale).roundToInt().coerceAtLeast((4f * density).roundToInt())
            val gap = (8f * density * scale).roundToInt().coerceAtLeast((3f * density).roundToInt())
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
            val padH = (8f * density * scale).roundToInt().coerceAtLeast((4f * density).roundToInt())
            val padV = (10f * density * scale).roundToInt().coerceAtLeast((5f * density).roundToInt())
            val gap = (4f * density * scale).roundToInt().coerceAtLeast((2f * density).roundToInt())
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

        if (shapeChanged || rotationChanged) {
            syncLottieChildDimensions(slot.width, slot.height)
        }
    }

    private fun syncLottieChildDimensions(slotWidthPx: Int, slotHeightPx: Int) {
        val view = lottieView ?: return
        when (currentShape) {
            HudShape.HORIZONTAL_BAR -> {
                view.rotation = barRotationDegrees
                if (slotWidthPx > 0 && slotHeightPx > 0) {
                    val lp = view.layoutParams as? FrameLayout.LayoutParams
                        ?: FrameLayout.LayoutParams(slotHeightPx, slotWidthPx, Gravity.CENTER)
                    // Swap width/height so the ±90°-rotated view fills the slot with zero clipping.
                    if (lp.width != slotHeightPx || lp.height != slotWidthPx || lp.gravity != Gravity.CENTER) {
                        lp.width = slotHeightPx
                        lp.height = slotWidthPx
                        lp.gravity = Gravity.CENTER
                        view.layoutParams = lp
                    }
                }
            }

            HudShape.VERTICAL_BAR -> {
                view.rotation = barRotationDegrees
                ensureFullMatchParent(view)
            }

            HudShape.SQUARE -> {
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
        const val POP_IN_DURATION_MS = 90L
        const val RESUME_SCALE_DURATION_MS = 80L
        const val FADE_OUT_DURATION_MS = 180L
        const val PROGRESS_CHASE_DURATION_MS = 48L
        const val BOUNDARY_PULSE_SCALE = 1.055f
        const val BOUNDARY_PULSE_COOLDOWN_MS = 140L
        const val BASE_LABEL_SP = 10f
        const val MIN_LABEL_SP = 7.2f
        const val BASE_VALUE_SP = 13f
        const val MIN_VALUE_SP = 9.0f
    }
}
