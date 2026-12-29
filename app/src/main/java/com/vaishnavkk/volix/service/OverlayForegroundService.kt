package com.vaishnavkk.volix.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Display
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vaishnavkk.volix.MainActivity
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.VolixApp
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.EffectiveEdgeLayout
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.VolixStateController
import com.vaishnavkk.volix.service.logic.VolixUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Persistent foreground service (`specialUse` on Android 14+/15+) hosting the conflict-free
 * screen-edge swipe handle and the zero-delay liquid-glass floating volume overlay.
 *
 * Includes Pause and Settings actions directly inside the persistent notification.
 */
class OverlayForegroundService : Service(), EdgeGestureHandler.Listener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val stateController = VolixStateController()
    val uiState: StateFlow<VolixUiState> = stateController.state

    private lateinit var windowManager: WindowManager
    private lateinit var layoutManager: OrientationLayoutManager
    private lateinit var volumeController: VolumeController
    private lateinit var hudOverlay: VolumeHudOverlay
    private lateinit var gestureHandler: EdgeGestureHandler
    private var displayManager: DisplayManager? = null

    private var handleView: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var handleLayoutChangeListener: View.OnLayoutChangeListener? = null
    private var isHandleAttached = false
    private var isVolumeReceiverRegistered = false

    private var currentSettings: OverlaySettings = OverlaySettings()
    private var lastRotation: DisplayRotation? = null
    private var lastAppliedStep: Int = -1

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val rotation = layoutManager.currentDisplayRotation()
            if (rotation != lastRotation) {
                lastRotation = rotation
                applyActiveLayout()
            }
        }
    }

    private val volumeChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_VOLUME_CHANGED) return
            val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
            val (streamEnum, progress) = volumeController.readStreamProgress(streamType)
            stateController.onSystemVolumeChanged(
                volumeFraction = progress,
                activeStream = streamEnum,
                nowMs = SystemClock.uptimeMillis()
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        layoutManager = OrientationLayoutManager(this, windowManager)
        volumeController = VolumeController(this)
        gestureHandler = EdgeGestureHandler(this, this)
        displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager

        val app = application as VolixApp
        hudOverlay = VolumeHudOverlay(
            context = this,
            windowManager = windowManager,
            layoutManager = layoutManager,
            lottieFileManager = app.lottieFileManager,
            scope = serviceScope,
            onEffectivePresetChanged = ::applyActiveLayout
        )

        lastRotation = layoutManager.currentDisplayRotation()
        displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        registerVolumeReceiver()
        observeUiState()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    (application as VolixApp).settingsRepository.setServiceEnabled(false)
                }
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_PREVIEW_HUD -> {
                startAsForeground()
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlaysAttached()
                observeSettings()
                serviceScope.launch {
                    val snapshot = volumeController.captureSnapshot(currentSettings.autoDetectStream)
                    stateController.onShowPreview(snapshot.initialProgress, snapshot.streamEnum)
                    hudOverlay.scheduleHide(currentSettings.hudTimeoutMs) {
                        stateController.onHide()
                    }
                }
                return START_STICKY
            }

            else -> {
                startAsForeground()
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                _isRunning.value = true
                ensureOverlaysAttached()
                observeSettings()
                return START_STICKY
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        lastRotation = layoutManager.currentDisplayRotation()
        hudOverlay.refreshTint()
        applyActiveLayout()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        _isRunning.value = false
        unregisterVolumeReceiver()
        displayManager?.unregisterDisplayListener(displayListener)
        displayManager = null
        serviceScope.cancel()
        detachHandle()
        hudOverlay.detach()
        super.onDestroy()
    }

    // ---- EdgeGestureHandler.Listener ----

    override fun onGestureStart(): EdgeGestureHandler.VolumeSnapshot {
        val snapshot = volumeController.captureSnapshot(currentSettings.autoDetectStream)
        lastAppliedStep = snapshot.currentStep
        volumeController.resetHapticDebounce(initialStep = snapshot.currentStep)
        stateController.onDragStart(snapshot.initialProgress, snapshot.streamEnum)
        return snapshot
    }

    override fun onVolumeScrub(
        snapshot: EdgeGestureHandler.VolumeSnapshot,
        progress: Float,
        targetStep: Int
    ) {
        // Lock visual fill + percentage + Lottie directly to finger before AudioManager IPC.
        stateController.onDragScrub(progress)
        val changed = volumeController.applyStep(
            streamType = snapshot.streamType,
            lastAppliedStep = lastAppliedStep,
            targetStep = targetStep,
            minStep = snapshot.minStep,
            maxStep = snapshot.maxStep,
            hapticsEnabled = currentSettings.hapticsEnabled,
            feedbackView = handleView
        )
        if (changed) {
            lastAppliedStep = targetStep
        }
    }

    override fun onGestureEnd() {
        lastAppliedStep = -1
        volumeController.resetHapticDebounce()
        stateController.onDragEnd(SystemClock.uptimeMillis())
        hudOverlay.scheduleHide(currentSettings.hudTimeoutMs) {
            stateController.onHide()
        }
    }

    // ---- Private helpers ----

    private var observingSettings = false

    private fun observeUiState() {
        serviceScope.launch {
            stateController.state.collect { state ->
                hudOverlay.renderState(state)
            }
        }
    }

    private fun observeSettings() {
        if (observingSettings) return
        observingSettings = true
        val repo = (application as VolixApp).settingsRepository
        serviceScope.launch {
            repo.settingsFlow.collect { settings ->
                currentSettings = settings
                hudOverlay.applyPresetAndTint(
                    preset = settings.activePreset,
                    useMaterialYouTint = settings.useMaterialYouTint
                )
                applyActiveLayout()
            }
        }
    }

    private fun registerVolumeReceiver() {
        if (isVolumeReceiverRegistered) return
        val filter = IntentFilter(ACTION_VOLUME_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                volumeChangedReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isVolumeReceiverRegistered = true
        }
    }

    private fun unregisterVolumeReceiver() {
        if (!isVolumeReceiverRegistered) return
        runCatching { unregisterReceiver(volumeChangedReceiver) }
        isVolumeReceiverRegistered = false
    }

    private fun resolveEffectiveLayout(): Pair<DisplayRotation, EffectiveEdgeLayout> {
        val rotation = layoutManager.currentDisplayRotation()
        lastRotation = rotation
        val effective = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            userEdgeSide = currentSettings.edgeSide,
            rotation = rotation
        )
        return rotation to effective
    }

    private fun ensureOverlaysAttached() {
        val (rotation, effective) = resolveEffectiveLayout()
        val mode = currentSettings.hudMode
        stateController.onConfigUpdated(mode, effective.edgeSide, rotation)

        if (!isHandleAttached) {
            val rect = layoutManager.computeHandleRect(
                mode = mode,
                edgeSide = effective.edgeSide,
                swipePosition = currentSettings.swipePosition,
                handleThickness = currentSettings.handleThickness
            )
            val params = layoutManager.createHandleLayoutParams(rect)
            val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                if (v.visibility == View.VISIBLE) {
                    layoutManager.applySystemGestureExclusion(v, v.width, v.height)
                } else {
                    layoutManager.applySystemGestureExclusion(v, 0, 0)
                }
            }
            val view = View(this).apply {
                contentDescription = getString(R.string.edge_handle_content_description)
                setOnTouchListener(gestureHandler)
                addOnLayoutChangeListener(listener)
            }
            handleLayoutChangeListener = listener
            handleView = view
            handleParams = params
            styleHandleView(view)
            runCatching {
                windowManager.addView(view, params)
                isHandleAttached = true
            }
        }

        val source = hudOverlay.effectivePreset.source
        val hudShape = OrientationPositionCalculator.resolveHudShape(source, effective.barRotationDegrees)
        val contentRotation = OrientationPositionCalculator.resolveContentRotationDegrees(source, effective.barRotationDegrees)
        hudOverlay.attach(
            initialRect = layoutManager.computeHudRect(
                mode = mode,
                edgeSide = effective.edgeSide,
                hudShape = hudShape,
                swipePosition = currentSettings.swipePosition,
                includeSoundSprite = currentSettings.showSoundSprite
            ),
            initialShape = hudShape,
            initialContentRotationDegrees = contentRotation,
            initialMode = mode,
            initialShowSoundSprite = currentSettings.showSoundSprite
        )
        hudOverlay.applyPresetAndTint(
            preset = currentSettings.activePreset,
            useMaterialYouTint = currentSettings.useMaterialYouTint
        )
        applyActiveLayout()
    }

    private fun applyActiveLayout() {
        val (rotation, effective) = resolveEffectiveLayout()
        val mode = currentSettings.hudMode
        stateController.onConfigUpdated(mode, effective.edgeSide, rotation)

        gestureHandler.edgeSide = effective.edgeSide
        gestureHandler.increaseOnPositiveDelta = effective.increaseOnPositiveDelta
        gestureHandler.sensitivity = currentSettings.sensitivity

        val view = handleView
        val params = handleParams
        if (view != null && params != null && isHandleAttached) {
            val handleRect = layoutManager.computeHandleRect(
                mode = mode,
                edgeSide = effective.edgeSide,
                swipePosition = currentSettings.swipePosition,
                handleThickness = currentSettings.handleThickness
            )
            layoutManager.updateLayoutParams(params, handleRect)
            styleHandleView(view)
            view.visibility = View.VISIBLE
            runCatching { windowManager.updateViewLayout(view, params) }

            layoutManager.applySystemGestureExclusion(view, handleRect.width, handleRect.height)
            view.post {
                if (handleView === view && isHandleAttached) {
                    layoutManager.applySystemGestureExclusion(view, view.width, view.height)
                }
            }
        }

        val source = hudOverlay.effectivePreset.source
        val hudShape = OrientationPositionCalculator.resolveHudShape(source, effective.barRotationDegrees)
        val contentRotation = OrientationPositionCalculator.resolveContentRotationDegrees(source, effective.barRotationDegrees)
        hudOverlay.updateLayout(
            rect = layoutManager.computeHudRect(
                mode = mode,
                edgeSide = effective.edgeSide,
                hudShape = hudShape,
                swipePosition = currentSettings.swipePosition,
                includeSoundSprite = currentSettings.showSoundSprite
            ),
            shape = hudShape,
            contentRotationDegrees = contentRotation,
            mode = mode,
            showSoundSprite = currentSettings.showSoundSprite
        )
    }

    private fun styleHandleView(view: View) {
        val baseColor = currentSettings.handleColorArgb.toInt()
        val alphaInt = (currentSettings.handleOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val fillColor = Color.argb(
            alphaInt,
            Color.red(baseColor),
            Color.green(baseColor),
            Color.blue(baseColor)
        )
        val mode = currentSettings.hudMode
        val cornerPx = (minOf(
            OrientationPositionCalculator.handleThicknessDp(mode, currentSettings.handleThickness),
            OrientationPositionCalculator.handleLengthDp(mode)
        ) * layoutManager.density) / 2f
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(fillColor)
        }
    }

    private fun detachHandle() {
        val view = handleView
        val listener = handleLayoutChangeListener
        if (view != null) {
            if (listener != null) {
                view.removeOnLayoutChangeListener(listener)
            }
            view.setOnTouchListener(null)
            if (isHandleAttached) {
                runCatching { windowManager.removeViewImmediate(view) }
                isHandleAttached = false
            }
        }
        handleLayoutChangeListener = null
        handleView = null
        handleParams = null
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val settingsPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, OverlayForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_volume_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(getString(R.string.notification_text))
            )
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(settingsPendingIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopPendingIntent)
            .addAction(0, getString(R.string.notification_action_settings), settingsPendingIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.vaishnavkk.volix.action.START"
        const val ACTION_STOP = "com.vaishnavkk.volix.action.STOP"
        const val ACTION_PREVIEW_HUD = "com.vaishnavkk.volix.action.PREVIEW_HUD"

        private const val CHANNEL_ID = "volix_overlay_channel"
        private const val NOTIFICATION_ID = 1042
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, OverlayForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayForegroundService::class.java))
        }

        fun previewHud(context: Context) {
            val intent = Intent(context, OverlayForegroundService::class.java).apply {
                action = ACTION_PREVIEW_HUD
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
