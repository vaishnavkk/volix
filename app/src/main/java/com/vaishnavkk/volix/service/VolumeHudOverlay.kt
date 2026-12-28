package com.vaishnavkk.volix.service

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.airbnb.lottie.LottieAnimationView
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.data.LottieFileManager
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OverlayRect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Lightweight floating volume HUD backed by [LottieAnimationView] (zero Compose runtime)
 * inside a non-touchable TYPE_APPLICATION_OVERLAY window.
 *
 * Adapts layout orientation and swaps [LottieAnimationView] dimensions when rotating
 * the vertical liquid bar 90° for Landscape horizontal (Top-edge) mode, keeps the pulsing
 * speaker upright, and supports live toggling of Material You tinting without restarting
 * the foreground service.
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

    private var loadJob: Job? = null
    private var hideJob: Job? = null
    private var currentProgress = 0.5f

    fun attach(initialRect: OverlayRect, initialShape: HudShape) {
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

        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            syncLottieChildDimensions(v.width, v.height)
        }
        slotLayoutChangeListener = listener
        slot.addOnLayoutChangeListener(listener)

        lottieView?.apply {
            repeatCount = 0
            pauseAnimation()
            progress = currentProgress
        }

        applyCardThemeColors()
        applyShape(initialShape)
        windowManager.addView(inflated, params)
        isAttached = true
    }

    fun updateLayout(rect: OverlayRect, shape: HudShape) {
        val view = rootView ?: return
        val params = layoutParams ?: return
        if (!isAttached) return
        applyShape(shape)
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

    fun showScrubProgress(progress: Float, streamLabel: String) {
        val clamped = progress.coerceIn(0f, 1f)
        currentProgress = clamped
        hideJob?.cancel()

        val view = rootView ?: return
        streamLabelView?.text = streamLabel
        volumeTextView?.text = context.getString(R.string.percent_format, (clamped * 100f).roundToInt())
        lottieView?.apply {
            pauseAnimation()
            this.progress = clamped
        }

        view.animate().cancel()
        if (view.visibility != View.VISIBLE) {
            view.visibility = View.VISIBLE
            view.alpha = 0f
        }
        if (view.alpha < 1f) {
            view.animate()
                .alpha(1f)
                .setDuration(FADE_IN_DURATION_MS)
                .start()
        }
    }

    fun scheduleHide(timeoutMs: Long) {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(timeoutMs.coerceAtLeast(300L))
            val view = rootView ?: return@launch
            view.animate().cancel()
            view.animate()
                .alpha(0f)
                .setDuration(FADE_OUT_DURATION_MS)
                .withEndAction {
                    view.visibility = View.GONE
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
            cornerRadius = 28f * density
            setColor(fillColor)
            setStroke((1f * density).roundToInt().coerceAtLeast(1), strokeColor)
        }
        container.background = cardBackground
        streamLabelView?.setTextColor(labelColor)
        volumeTextView?.setTextColor(valueColor)
    }

    private fun applyShape(shape: HudShape) {
        val container = rootView ?: return
        val slot = lottieSlot ?: return
        val changed = currentShape != shape
        currentShape = shape

        val density = layoutManager.density
        if (shape == HudShape.HORIZONTAL_BAR) {
            val padH = (12f * density).roundToInt()
            val padV = (8f * density).roundToInt()
            val gap = (8f * density).roundToInt()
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
            val pad = (10f * density).roundToInt()
            val gap = (4f * density).roundToInt()
            container.orientation = LinearLayout.VERTICAL
            container.setPadding(pad, pad, pad, pad)
            slot.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                topMargin = gap
                bottomMargin = gap
            }
        }

        if (changed) {
            syncLottieChildDimensions(slot.width, slot.height)
        }
    }

    private fun syncLottieChildDimensions(slotWidthPx: Int, slotHeightPx: Int) {
        val view = lottieView ?: return
        if (currentShape == HudShape.HORIZONTAL_BAR) {
            view.rotation = 90f
            if (slotWidthPx > 0 && slotHeightPx > 0) {
                val lp = view.layoutParams as? FrameLayout.LayoutParams
                    ?: FrameLayout.LayoutParams(slotHeightPx, slotWidthPx, Gravity.CENTER)
                // Swap width/height so the 90°-rotated view matches the slot bounds with zero clipping.
                if (lp.width != slotHeightPx || lp.height != slotWidthPx || lp.gravity != Gravity.CENTER) {
                    lp.width = slotHeightPx
                    lp.height = slotWidthPx
                    lp.gravity = Gravity.CENTER
                    view.layoutParams = lp
                }
            }
        } else {
            view.rotation = 0f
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
    }

    private companion object {
        const val FADE_IN_DURATION_MS = 120L
        const val FADE_OUT_DURATION_MS = 220L
    }
}
