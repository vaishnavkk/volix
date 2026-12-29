package com.vaishnavkk.volix

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaishnavkk.volix.ui.MainScreen
import com.vaishnavkk.volix.ui.MainViewModel
import com.vaishnavkk.volix.ui.theme.VolixTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val openLottieDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importLottieFile(uri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            VolixTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                MainScreen(
                    uiState = uiState,
                    onRequestOverlayPermission = ::openOverlayPermissionSettings,
                    onRequestNotificationPermission = ::requestNotificationPermission,
                    onToggleService = viewModel::setServiceEnabled,
                    onPreviewLiveHud = viewModel::previewLiveHud,
                    onPreviewProgressChange = viewModel::setPreviewProgress,
                    onHudModeChange = viewModel::setHudMode,
                    onSwipePositionChange = viewModel::setSwipePosition,
                    onHandleThicknessChange = viewModel::setHandleThickness,
                    onShowSoundSpriteChange = viewModel::setShowSoundSprite,
                    onEdgeSideChange = viewModel::setEdgeSide,
                    onHandleOpacityChange = viewModel::setHandleOpacity,
                    onHandleColorChange = viewModel::setHandleColorArgb,
                    onSensitivityChange = viewModel::setSensitivity,
                    onSelectPreset = viewModel::selectPreset,
                    onDeletePreset = viewModel::deleteCustomPreset,
                    onImportLottieClick = ::launchLottiePicker,
                    onOpenWebSearch = viewModel::openWebSearch,
                    onCloseWebSearch = viewModel::closeWebSearch,
                    onWebSearchQueryChange = viewModel::setWebSearchQuery,
                    onWebSearchSubmit = viewModel::performWebSearch,
                    onDownloadWebResult = viewModel::downloadWebResult,
                    onImportDirectUrl = viewModel::importDirectWebUrl,
                    onAutoDetectStreamChange = viewModel::setAutoDetectStream,
                    onHapticsChange = viewModel::setHapticsEnabled,
                    onAutoStartOnBootChange = viewModel::setAutoStartOnBoot,
                    onHudTimeoutChange = viewModel::setHudTimeoutMs,
                    onUseMaterialYouTintChange = viewModel::setUseMaterialYouTint,
                    onConsumeFeedback = viewModel::clearFeedbackMessage
                )
            }
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun launchLottiePicker() {
        openLottieDocumentLauncher.launch(
            arrayOf(
                "application/json",
                "application/zip",
                "application/octet-stream",
                "*/*"
            )
        )
    }
}
