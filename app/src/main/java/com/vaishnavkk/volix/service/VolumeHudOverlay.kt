package com.vaishnavkk.volix.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.SystemClock
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.RenderMode
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.logic.AutoHideWatchdog
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OverlayRect
import com.vaishnavkk.volix.service.logic.VolixUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Manages the floating overlay window hosting:
 * - [VolumeStyle.DEFAULT]: Hidden — Android's native system volume slider is used directly.
 * - [VolumeStyle.IOS]: Elastic black bezel bulge + wide-to-narrow morphing white slider.
 * - [VolumeStyle.ONE_UI]: Distinct Samsung One UI frosted shell + slim Signal Orange track + badge.
 * - [VolumeStyle.LIQUID_BAR]: Alpha-matted Lottie liquid fill bar in Signal Orange.
 * - Optional **Buddy** hovering upright above custom styles (neutral 0-39%, Signal Orange >= 40%).
 *
 * Uses a monotonic [AutoHideWatchdog] polling loop so orientation changes, layout updates,
 * or interrupted animations can never leave the volume pill stuck on screen.
 */
class VolumeHudOverlay(
    private val context: Context,
    private val windowManager: WindowManager,
    private val layoutManager: OrientationLayoutManager,
    private val scope: CoroutineScope
) {
    private var wrapperView: LinearLayout? = null
    private var soundSpriteView: SoundSpriteView? = null
    private var iosSliderView: IosVolumeSliderView? = null
    private var oneUiSliderView: OneUiVolumeSliderView? = null
    private var liquidContainer: PillGlassContainer? = null
    private var lottieSlot: FrameLayout? = null
    private var lottieView: LottieAnimationView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var slotLayoutChangeListener: View.OnLayoutChangeListener? = null

    private var bulgeView: BezelBulgeView? = null
    private var bulgeParams: WindowManager.LayoutParams? = null
    private var isBulgeAttached = false

    private var isAttached = false
    private var currentStyle: VolumeStyle = VolumeStyle.DEFAULT
    private var currentThemeMode: AppThemeMode = AppThemeMode.SYSTEM
    private var currentShape: HudShape = HudShape.VERTICAL_BAR
    private var contentRotationDegrees: Float = 0f
    private var showBuddy: Boolean = false
    private var currentProgress: Float = 0.5f
    private var lastAutoHideTimeoutMs: Long = 1000L

    private val watchdog = AutoHideWatchdog()
    private var watchdogJob: Job? = null
    private var isHiding: Boolean = false
    private var onHiddenCallback: () -> Unit = {}

    private val jumpInInterpolator = OvershootInterpolator(1.25f)
    private val jumpOutInterpolator = AccelerateInterpolator(1.6f)

    fun attach(
        initialHudRect: OverlayRect,
        initialBulgeRect: OverlayRect,
        initialEdgeSide: EdgeSide,
        initialShape: HudShape,
        initialContentRotationDegrees: Float,
        initialStyle: VolumeStyle,
        initialThemeMode: AppThemeMode,
        initialShowBuddy: Boolean
    ) {
        if (isAttached) return

        val inflated = LayoutInflater.from(context)
            .inflate(R.layout.overlay_volume_hud, null) as LinearLayout
        val params = layoutManager.createHudLayoutParams(initialHudRect)
        inflated.alpha = 0f
        inflated.scaleX = JUMP_START_SCALE
        inflated.scaleY = JUMP_START_SCALE
        inflated.visibility = View.GONE

        wrapperView = inflated
        soundSpriteView = inflated.findViewById(R.id.hud_sound_sprite)
        iosSliderView = inflated.findViewById(R.id.hud_ios_slider)
        oneUiSliderView = inflated.findViewById(R.id.hud_oneui_slider)
        liquidContainer = inflated.findViewById(R.id.hud_liquid_container)
        val slot = inflated.findViewById<FrameLayout>(R.id.hud_lottie_slot)
        lottieSlot = slot
        lottieView = inflated.findViewById(R.id.hud_lottie_view)
        layoutParams = params

        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            syncLottieChildDimensions(v.width, v.height)
        }
        slotLayoutChangeListener = listener
        slot.addOnLayoutChangeListener(listener)

        lottieView?.apply {
            setRenderMode(RenderMode.HARDWARE)
            val boostPaint = Paint().apply {
                val contrast = 1.08f
                val brightness = 10f
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, brightness,
                            0f, contrast, 0f, 0f, brightness,
                            0f, 0f, contrast, 0f, brightness,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            setLayerType(View.LAYER_TYPE_HARDWARE, boostPaint)
            setAnimation(R.raw.minimal_vertical_liquid_bar)
            repeatCount = 0
            pauseAnimation()
            progress = currentProgress
        }

        val bulge = BezelBulgeView(context).apply {
            edgeSide = initialEdgeSide
            visibility = View.GONE
        }
        val bParams = layoutManager.createHudLayoutParams(initialBulgeRect)
        bulgeView = bulge
        bulgeParams = bParams
        runCatching {
            windowManager.addView(bulge, bParams)
            isBulgeAttached = true
        }

        currentStyle = initialStyle
        currentThemeMode = initialThemeMode
        showBuddy = initialShowBuddy

        applyStyleAndTheme(initialStyle, initialThemeMode, initialShape, initialContentRotationDegrees, initialShowBuddy)
        runCatching {
            windowManager.addView(inflated, params)
            isAttached = true
        }
    }

    fun updateLayout(
        hudRect: OverlayRect,
        bulgeRect: OverlayRect,
        edgeSide: EdgeSide,
        shape: HudShape,
        contentRotationDegrees: Float,
        style: VolumeStyle,
        themeMode: AppThemeMode,
        showBuddy: Boolean
    ) {
        if (!isAttached) return
        applyStyleAndTheme(style, themeMode, shape, contentRotationDegrees, showBuddy)

        val wrapper = wrapperView
        val params = layoutParams
        if (wrapper != null && params != null) {
            layoutManager.updateLayoutParams(params, hudRect)
            runCatching { windowManager.updateViewLayout(wrapper, params) }
        }

        val bulge = bulgeView
        val bParams = bulgeParams
        if (bulge != null && bParams != null && isBulgeAttached) {
            bulge.edgeSide = edgeSide
            layoutManager.updateLayoutParams(bParams, bulgeRect)
            runCatching { windowManager.updateViewLayout(bulge, bParams) }
        }

        lottieSlot?.post {
            syncLottieChildDimensions(lottieSlot?.width ?: 0, lottieSlot?.height ?: 0)
        }
    }

    /**
     * Called on every display rotation / configuration change so the auto-hide watchdog
     * always stays armed (or fires immediately if the deadline already passed).
     */
    fun onRotationChanged(timeoutMs: Long, isVisible: Boolean, isDragging: Boolean, onHidden: () -> Unit) {
        lastAutoHideTimeoutMs = timeoutMs.coerceAtLeast(AutoHideWatchdog.MIN_TIMEOUT_MS)
        onHiddenCallback = onHidden
        if (!isVisible || isDragging || currentStyle == VolumeStyle.DEFAULT) {
            if (currentStyle == VolumeStyle.DEFAULT) {
                hideImmediately()
                onHidden()
            }
            return
        }
        val now = SystemClock.uptimeMillis()
        watchdog.ensureArmed(now, lastAutoHideTimeoutMs, isVisible = true, isDragging = false)
        if (watchdog.shouldHide(now, isVisible = true, isDragging = false)) {
            startHideAnimation(onHidden)
        } else {
            ensureWatchdogLoop(onHidden)
        }
    }

    fun refreshTheme(themeMode: AppThemeMode = currentThemeMode) {
        currentThemeMode = themeMode
        applyThemeColors()
    }

    fun onGestureStarted() {
        stopWatchdog()
        isHiding = false
        when (currentStyle) {
            VolumeStyle.DEFAULT -> Unit
            VolumeStyle.IOS -> {
                iosSliderView?.onGestureStarted()
                bulgeView?.swellIn()
            }
            VolumeStyle.ONE_UI -> oneUiSliderView?.onGestureStarted()
            VolumeStyle.LIQUID_BAR -> Unit
        }
    }

    fun onOverscroll(amount: Float) {
        if (currentStyle == VolumeStyle.IOS) {
            iosSliderView?.setOverscroll(amount)
        }
    }

    fun onGestureEnded() {
        when (currentStyle) {
            VolumeStyle.DEFAULT -> Unit
            VolumeStyle.IOS -> {
                iosSliderView?.onGestureEnded()
                bulgeView?.meltOut()
            }
            VolumeStyle.ONE_UI -> oneUiSliderView?.onGestureEnded()
            VolumeStyle.LIQUID_BAR -> Unit
        }
    }

    fun renderState(state: VolixUiState) {
        if (!state.isVisible) {
            if (wrapperView?.visibility == View.VISIBLE && !isHiding) {
                hideImmediately()
            }
            return
        }

        // When System volume style is selected, keep Volix's custom overlay completely hidden.
        if (currentStyle == VolumeStyle.DEFAULT) {
            hideImmediately()
            return
        }

        val clamped = if (state.volumeFraction.isFinite()) state.volumeFraction.coerceIn(0f, 1f) else 0f
        val volumeChanged = abs(clamped - currentProgress) > 0.0005f
        val wrapper = wrapperView ?: return
        val wasHidden = wrapper.visibility != View.VISIBLE

        currentProgress = clamped

        when (currentStyle) {
            VolumeStyle.DEFAULT -> return
            VolumeStyle.IOS -> iosSliderView?.setVolumeImmediate(clamped)
            VolumeStyle.ONE_UI -> oneUiSliderView?.setVolumeImmediate(clamped)
            VolumeStyle.LIQUID_BAR -> lottieView?.apply {
                pauseAnimation()
                progress = clamped
            }
        }

        if (showBuddy) {
            soundSpriteView?.updateVolume(clamped)
        }

        // Only reset/disarm the auto-hide countdown when the user is actively dragging
        // or the actual volume value changed. Config/rotation emissions MUST NOT kill
        // an active auto-hide timer (fixes pill getting stuck after rotation!).
        if (state.isDragging) {
            stopWatchdog()
            isHiding = false
        } else if (volumeChanged && !wasHidden && !isHiding) {
            watchdog.arm(SystemClock.uptimeMillis(), lastAutoHideTimeoutMs)
            ensureWatchdogLoop(onHiddenCallback)
        } else if (!isHiding) {
            watchdog.ensureArmed(
                nowMs = SystemClock.uptimeMillis(),
                timeoutMs = lastAutoHideTimeoutMs,
                isVisible = true,
                isDragging = false
            )
            ensureWatchdogLoop(onHiddenCallback)
        }

        if (wasHidden || (state.isDragging && (isHiding || wrapper.alpha < 1f))) {
            isHiding = false
            wrapper.animate().cancel()
            if (wasHidden) {
                wrapper.pivotX = if (wrapper.width > 0) wrapper.width / 2f else 0f
                wrapper.pivotY = if (wrapper.height > 0) wrapper.height / 2f else 0f
                wrapper.alpha = 0f
                wrapper.scaleX = JUMP_START_SCALE
                wrapper.scaleY = JUMP_START_SCALE
                wrapper.visibility = View.VISIBLE
            }
            wrapper.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(JUMP_IN_DURATION_MS)
                .setInterpolator(jumpInInterpolator)
                .start()
        }
    }

    fun scheduleHide(timeoutMs: Long, onHidden: () -> Unit = {}) {
        lastAutoHideTimeoutMs = timeoutMs.coerceAtLeast(AutoHideWatchdog.MIN_TIMEOUT_MS)
        onHiddenCallback = onHidden
        if (currentStyle == VolumeStyle.DEFAULT) {
            hideImmediately()
            onHidden()
            return
        }
        isHiding = false
        watchdog.arm(SystemClock.uptimeMillis(), lastAutoHideTimeoutMs)
        ensureWatchdogLoop(onHidden)
    }

    private fun ensureWatchdogLoop(onHidden: () -> Unit) {
        onHiddenCallback = onHidden
        if (watchdogJob?.isActive == true) return
        watchdogJob = scope.launch {
            while (isActive) {
                val now = SystemClock.uptimeMillis()
                val visible = wrapperView?.visibility == View.VISIBLE
                if (!visible) {
                    watchdog.disarm()
                    break
                }
                if (watchdog.shouldHide(now, isVisible = true, isDragging = false)) {
                    startHideAnimation(onHiddenCallback)
                    break
                }
                delay(AutoHideWatchdog.POLL_INTERVAL_MS)
            }
        }
    }

    private fun startHideAnimation(onHidden: () -> Unit) {
        val wrapper = wrapperView
        if (wrapper == null || wrapper.visibility != View.VISIBLE) {
            watchdog.disarm()
            isHiding = false
            onHidden()
            return
        }
        if (isHiding) return
        isHiding = true
        bulgeView?.meltOut()
        wrapper.animate().cancel()
        wrapper.pivotX = if (wrapper.width > 0) wrapper.width / 2f else 0f
        wrapper.pivotY = if (wrapper.height > 0) wrapper.height / 2f else 0f
        wrapper.animate()
            .alpha(0f)
            .scaleX(JUMP_END_SCALE)
            .scaleY(JUMP_END_SCALE)
            .setDuration(JUMP_OUT_DURATION_MS)
            .setInterpolator(jumpOutInterpolator)
            .withEndAction {
                completeHide(onHidden)
            }
            .start()

        // Hard safety net in case ViewPropertyAnimator is canceled or dropped by WindowManager
        scope.launch {
            delay(JUMP_OUT_DURATION_MS + 90L)
            if (isHiding) {
                completeHide(onHidden)
            }
        }
    }

    private fun completeHide(onHidden: () -> Unit) {
        stopWatchdog()
        isHiding = false
        bulgeView?.resetImmediate()
        wrapperView?.let { wrapper ->
            wrapper.animate().cancel()
            wrapper.visibility = View.GONE
            wrapper.alpha = 0f
            wrapper.scaleX = JUMP_START_SCALE
            wrapper.scaleY = JUMP_START_SCALE
        }
        onHidden()
    }

    private fun stopWatchdog() {
        watchdog.disarm()
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun hideImmediately() {
        stopWatchdog()
        isHiding = false
        bulgeView?.resetImmediate()
        wrapperView?.let { wrapper ->
            wrapper.animate().cancel()
            wrapper.visibility = View.GONE
            wrapper.alpha = 0f
            wrapper.scaleX = JUMP_START_SCALE
            wrapper.scaleY = JUMP_START_SCALE
        }
    }

    fun detach() {
        stopWatchdog()
        isHiding = false

        val slot = lottieSlot
        val listener = slotLayoutChangeListener
        if (slot != null && listener != null) {
            slot.removeOnLayoutChangeListener(listener)
        }
        slotLayoutChangeListener = null

        bulgeView?.let { b ->
            b.resetImmediate()
            if (isBulgeAttached) {
                runCatching { windowManager.removeViewImmediate(b) }
                isBulgeAttached = false
            }
        }
        bulgeView = null
        bulgeParams = null

        wrapperView?.let { wrapper ->
            wrapper.animate().cancel()
            lottieView?.cancelAnimation()
            if (isAttached) {
                runCatching { windowManager.removeViewImmediate(wrapper) }
                isAttached = false
            }
        }
        wrapperView = null
        soundSpriteView = null
        iosSliderView = null
        oneUiSliderView = null
        liquidContainer = null
        lottieSlot = null
        lottieView = null
        layoutParams = null
    }

    private fun applyStyleAndTheme(
        style: VolumeStyle,
        themeMode: AppThemeMode,
        shape: HudShape,
        contentRotation: Float,
        showBuddy: Boolean
    ) {
        currentStyle = style
        currentThemeMode = themeMode
        currentShape = shape
        contentRotationDegrees = contentRotation
        this.showBuddy = showBuddy

        if (style == VolumeStyle.DEFAULT) {
            hideImmediately()
            return
        }

        val isHorizontal = shape == HudShape.HORIZONTAL_BAR
        soundSpriteView?.visibility = if (showBuddy) View.VISIBLE else View.GONE
        if (showBuddy) {
            soundSpriteView?.updateVolume(currentProgress)
        }

        iosSliderView?.visibility = if (style == VolumeStyle.IOS) View.VISIBLE else View.GONE
        oneUiSliderView?.visibility = if (style == VolumeStyle.ONE_UI) View.VISIBLE else View.GONE
        liquidContainer?.visibility = if (style == VolumeStyle.LIQUID_BAR) View.VISIBLE else View.GONE
        if (style != VolumeStyle.IOS) {
            bulgeView?.resetImmediate()
        }

        iosSliderView?.setOrientation(isHorizontal)
        oneUiSliderView?.setOrientation(isHorizontal)
        iosSliderView?.setVolumeImmediate(currentProgress)
        oneUiSliderView?.setVolumeImmediate(currentProgress)
        lottieView?.apply {
            pauseAnimation()
            progress = currentProgress
        }

        applyThemeColors()
        syncLottieChildDimensions(lottieSlot?.width ?: 0, lottieSlot?.height ?: 0)
    }

    private fun applyThemeColors() {
        val isDark = when (currentThemeMode) {
            AppThemeMode.LIGHT -> false
            AppThemeMode.OLED -> true
            AppThemeMode.SYSTEM -> (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }

        oneUiSliderView?.applyTheme(isDark)
        liquidContainer?.applyGlassTheme(
            isDark = isDark,
            baseColor = if (isDark) Color.rgb(18, 18, 20) else Color.rgb(244, 244, 245),
            accentTint = if (isDark) Color.rgb(255, 87, 34) else Color.rgb(255, 77, 0)
        )

        val buddyAccent = if (isDark) Color.rgb(255, 87, 34) else Color.rgb(255, 77, 0)
        val buddyMutedBg = if (isDark) Color.rgb(39, 39, 42) else Color.rgb(228, 228, 231)
        val buddyMutedInk = if (isDark) Color.rgb(161, 161, 170) else Color.rgb(63, 63, 70)
        soundSpriteView?.applyTheme(buddyAccent, buddyMutedBg, buddyMutedInk)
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
    }

    companion object {
        private const val JUMP_IN_DURATION_MS = 130L
        private const val JUMP_OUT_DURATION_MS = 120L
        private const val JUMP_START_SCALE = 0.84f
        private const val JUMP_END_SCALE = 0.86f
    }
}
