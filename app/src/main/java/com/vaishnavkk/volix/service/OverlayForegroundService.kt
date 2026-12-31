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
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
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
 * inset edge handle and the iOS / One UI / Liquid Bar volume overlay.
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
    private var observingSettings = false

    private var currentSettings: OverlaySettings = OverlaySettings()
    private var lastRotation: DisplayRotation? = null
    private var lastAppliedStep: Int = -1
    private var lastSwipePosition: SwipePosition? = null
    private var relativeEdgePosition: Float = OrientationPositionCalculator.DEFAULT_RELATIVE_EDGE_POSITION

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val rotation = layoutManager.currentDisplayRotation()
            if (rotation != lastRotation) {
                lastRotation = rotation
                handleRotationTransition()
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

        hudOverlay = VolumeHudOverlay(
            context = this,
            windowManager = windowManager,
            layoutManager = layoutManager,
            scope = serviceScope
        )

        lastRotation = layoutManager.currentDisplayRotation()
        displayManager?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
        registerVolumeReceiver()
        observeUiState()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    (application as VolixApp).settingsRepository.setServiceEnabled(false)
                }
                stopSelf()
                START_NOT_STICKY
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
                START_STICKY
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        lastRotation = layoutManager.currentDisplayRotation()
        hudOverlay.refreshTheme(currentSettings.themeMode)
        handleRotationTransition()
    }

    private fun handleRotationTransition() {
        val wasDragging = gestureHandler.cancelActiveGesture()
        if (wasDragging) {
            stateController.onDragCancelled(SystemClock.uptimeMillis())
            hudOverlay.onGestureEnded()
            hudOverlay.scheduleHide(currentSettings.autoHideDelay.millis) {
                stateController.onHide()
            }
        }
        applyActiveLayout()
        val state = stateController.state.value
        hudOverlay.onRotationChanged(
            timeoutMs = currentSettings.autoHideDelay.millis,
            isVisible = state.isVisible,
            isDragging = state.isDragging
        ) {
            stateController.onHide()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        _isRunning.value = false
        unregisterVolumeReceiver()
        displayManager?.unregisterDisplayListener(displayListener)
        displayManager = null
        gestureHandler.release()
        serviceScope.cancel()
        detachHandle()
        hudOverlay.detach()
        super.onDestroy()
    }

    // ---- EdgeGestureHandler.Listener ----

    override fun onGestureStart(): EdgeGestureHandler.VolumeSnapshot {
        val snapshot = volumeController.captureSnapshot(currentSettings.autoDetectStream)
        lastAppliedStep = snapshot.currentStep
        if (currentSettings.volumeStyle == VolumeStyle.DEFAULT) {
            volumeController.triggerSystemUi(snapshot.streamType)
        } else {
            hudOverlay.onGestureStarted()
        }
        stateController.onDragStart(snapshot.initialProgress, snapshot.streamEnum)
        return snapshot
    }

    override fun onVolumeScrub(
        snapshot: EdgeGestureHandler.VolumeSnapshot,
        progress: Float,
        targetStep: Int,
        overscroll: Float
    ) {
        val useSystemUi = currentSettings.volumeStyle == VolumeStyle.DEFAULT
        stateController.onDragScrub(progress)
        if (!useSystemUi) {
            hudOverlay.onOverscroll(overscroll)
        }
        val changed = volumeController.applyStep(
            streamType = snapshot.streamType,
            lastAppliedStep = lastAppliedStep,
            targetStep = targetStep,
            showSystemUi = useSystemUi
        )
        if (changed) {
            lastAppliedStep = targetStep
        }
    }

    override fun onGestureEnd() {
        lastAppliedStep = -1
        val useSystemUi = currentSettings.volumeStyle == VolumeStyle.DEFAULT
        if (!useSystemUi) {
            hudOverlay.onGestureEnded()
        }
        stateController.onDragEnd(SystemClock.uptimeMillis())
        if (!useSystemUi) {
            hudOverlay.scheduleHide(currentSettings.autoHideDelay.millis) {
                stateController.onHide()
            }
        } else {
            stateController.onHide()
        }
    }

    override fun onHandleReposition(screenCenterAlongEdgePx: Float) {
        val (_, effective) = resolveEffectiveLayout()
        val bounds = layoutManager.currentScreenBounds()
        val lengthPx = (OrientationPositionCalculator.DEFAULT_HANDLE_LENGTH_DP * layoutManager.density)
            .roundToInt().coerceAtLeast(1)

        relativeEdgePosition = if (effective.edgeSide == EdgeSide.LEFT || effective.edgeSide == EdgeSide.RIGHT) {
            OrientationPositionCalculator.resolveRelativeFromScreenOffset(
                screenCenterAlongEdgePx = screenCenterAlongEdgePx,
                edgeStartInsetPx = bounds.insetTopPx,
                usableEdgeSpanPx = bounds.usableHeightPx,
                viewSpanAlongEdgePx = lengthPx.coerceAtMost(bounds.usableHeightPx),
                invertEdgeAxis = effective.invertEdgeAxis
            )
        } else {
            OrientationPositionCalculator.resolveRelativeFromScreenOffset(
                screenCenterAlongEdgePx = screenCenterAlongEdgePx,
                edgeStartInsetPx = bounds.insetLeftPx,
                usableEdgeSpanPx = bounds.usableWidthPx,
                viewSpanAlongEdgePx = lengthPx.coerceAtMost(bounds.usableWidthPx),
                invertEdgeAxis = effective.invertEdgeAxis
            )
        }
        applyActiveLayout()
    }

    // ---- Private helpers ----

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
                if (lastSwipePosition != settings.swipePosition) {
                    lastSwipePosition = settings.swipePosition
                    relativeEdgePosition = settings.swipePosition.relativePosition
                }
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
        stateController.onConfigUpdated(currentSettings.volumeStyle, effective.edgeSide, rotation)

        if (!isHandleAttached) {
            val rect = layoutManager.computeHandleRect(
                edgeSide = effective.edgeSide,
                handleThickness = currentSettings.handleThickness,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis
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

        val hudShape = OrientationPositionCalculator.resolveHudShape(effective.barRotationDegrees)
        hudOverlay.attach(
            initialHudRect = layoutManager.computeHudRect(
                style = currentSettings.volumeStyle,
                edgeSide = effective.edgeSide,
                hudShape = hudShape,
                handleThickness = currentSettings.handleThickness,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis,
                includeBuddy = currentSettings.showBuddy
            ),
            initialBulgeRect = layoutManager.computeBulgeRect(
                edgeSide = effective.edgeSide,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis
            ),
            initialEdgeSide = effective.edgeSide,
            initialShape = hudShape,
            initialContentRotationDegrees = effective.barRotationDegrees,
            initialStyle = currentSettings.volumeStyle,
            initialThemeMode = currentSettings.themeMode,
            initialShowBuddy = currentSettings.showBuddy
        )
        applyActiveLayout()
    }

    private fun applyActiveLayout() {
        val (rotation, effective) = resolveEffectiveLayout()
        stateController.onConfigUpdated(currentSettings.volumeStyle, effective.edgeSide, rotation)

        gestureHandler.edgeSide = effective.edgeSide
        gestureHandler.increaseOnPositiveDelta = effective.increaseOnPositiveDelta
        gestureHandler.sensitivity = currentSettings.sensitivity

        val view = handleView
        val params = handleParams
        if (view != null && params != null && isHandleAttached) {
            val handleRect = layoutManager.computeHandleRect(
                edgeSide = effective.edgeSide,
                handleThickness = currentSettings.handleThickness,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis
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

        val hudShape = OrientationPositionCalculator.resolveHudShape(effective.barRotationDegrees)
        hudOverlay.updateLayout(
            hudRect = layoutManager.computeHudRect(
                style = currentSettings.volumeStyle,
                edgeSide = effective.edgeSide,
                hudShape = hudShape,
                handleThickness = currentSettings.handleThickness,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis,
                includeBuddy = currentSettings.showBuddy
            ),
            bulgeRect = layoutManager.computeBulgeRect(
                edgeSide = effective.edgeSide,
                relativeEdgePosition = relativeEdgePosition,
                invertEdgeAxis = effective.invertEdgeAxis
            ),
            edgeSide = effective.edgeSide,
            shape = hudShape,
            contentRotationDegrees = effective.barRotationDegrees,
            style = currentSettings.volumeStyle,
            themeMode = currentSettings.themeMode,
            showBuddy = currentSettings.showBuddy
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
        val cornerPx = (minOf(
            OrientationPositionCalculator.handleThicknessDp(currentSettings.handleThickness),
            OrientationPositionCalculator.DEFAULT_HANDLE_LENGTH_DP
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
    }
}
