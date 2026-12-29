package com.vaishnavkk.volix.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.BuildConfig
import com.vaishnavkk.volix.data.LottieFileManager
import com.vaishnavkk.volix.data.WebLottieResult
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.ui.components.BehaviorSettingsCard
import com.vaishnavkk.volix.ui.components.LottiePreviewCard
import com.vaishnavkk.volix.ui.components.LottieWebSearchDialog
import com.vaishnavkk.volix.ui.components.OrientationProfileCard
import com.vaishnavkk.volix.ui.components.PermissionBannerCard
import com.vaishnavkk.volix.ui.components.PermissionRationaleDialog
import com.vaishnavkk.volix.ui.components.PermissionRequestTarget
import com.vaishnavkk.volix.ui.components.PresetSelectorCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onPreviewLiveHud: () -> Unit,
    onPreviewProgressChange: (Float) -> Unit,
    onHudModeChange: (HudMode) -> Unit,
    onSwipePositionChange: (SwipePosition) -> Unit,
    onHandleThicknessChange: (HandleThickness) -> Unit,
    onShowSoundSpriteChange: (Boolean) -> Unit,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    onHandleColorChange: (Long) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onSelectPreset: (String) -> Unit,
    onDeletePreset: (LottiePreset) -> Unit,
    onImportLottieClick: () -> Unit,
    onOpenWebSearch: () -> Unit,
    onCloseWebSearch: () -> Unit,
    onWebSearchQueryChange: (String) -> Unit,
    onWebSearchSubmit: () -> Unit,
    onDownloadWebResult: (WebLottieResult) -> Unit,
    onImportDirectUrl: (String) -> Unit,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onHudTimeoutChange: (Long) -> Unit,
    onUseMaterialYouTintChange: (Boolean) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var rationaleTarget by remember { mutableStateOf<PermissionRequestTarget?>(null) }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onConsumeFeedback()
    }

    rationaleTarget?.let { target ->
        PermissionRationaleDialog(
            target = target,
            onContinue = {
                rationaleTarget = null
                if (target == PermissionRequestTarget.OVERLAY) {
                    onRequestOverlayPermission()
                } else {
                    onRequestNotificationPermission()
                }
            },
            onDismiss = { rationaleTarget = null }
        )
    }

    if (uiState.showWebSearch) {
        LottieWebSearchDialog(
            query = uiState.webSearchQuery,
            results = uiState.webSearchResults,
            isSearching = uiState.isWebSearching,
            downloadingId = uiState.webDownloadingId,
            errorMessage = uiState.webSearchError,
            onQueryChange = onWebSearchQueryChange,
            onSearch = onWebSearchSubmit,
            onDownloadAndApply = onDownloadWebResult,
            onImportDirectUrl = onImportDirectUrl,
            onDismiss = onCloseWebSearch
        )
    }

    val versionTag = "v${BuildConfig.VERSION_NAME}"
    val statusText = when {
        !uiState.hasOverlayPermission -> "Needs Permission"
        uiState.isServiceRunning -> "Active"
        else -> "Off"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Volix",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = versionTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    AssistChip(
                        onClick = {
                            if (!uiState.hasOverlayPermission) {
                                rationaleTarget = PermissionRequestTarget.OVERLAY
                            } else {
                                onToggleService(!uiState.isServiceRunning)
                            }
                        },
                        label = { Text(statusText) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = when {
                                !uiState.hasOverlayPermission -> MaterialTheme.colorScheme.errorContainer
                                uiState.isServiceRunning -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!uiState.hasOverlayPermission || !uiState.hasNotificationPermission) {
                item {
                    PermissionBannerCard(
                        hasOverlayPermission = uiState.hasOverlayPermission,
                        hasNotificationPermission = uiState.hasNotificationPermission,
                        onRequestOverlayPermission = {
                            rationaleTarget = PermissionRequestTarget.OVERLAY
                        },
                        onRequestNotificationPermission = {
                            rationaleTarget = PermissionRequestTarget.NOTIFICATION
                        }
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (uiState.isServiceRunning) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (uiState.isServiceRunning) "On" else "Off",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (uiState.isServiceRunning) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Switch(
                            checked = uiState.isServiceRunning,
                            onCheckedChange = { enabled ->
                                if (enabled && !uiState.hasOverlayPermission) {
                                    rationaleTarget = PermissionRequestTarget.OVERLAY
                                } else {
                                    onToggleService(enabled)
                                }
                            }
                        )
                    }
                }
            }

            val settings = uiState.settings
            val previewHudShape = OrientationPositionCalculator.resolveHudShape(
                presetSource = uiState.previewEffectivePreset.source,
                barRotationDegrees = 0f
            )
            val previewRawResId = LottieFileManager.bundledRawResFor(uiState.previewEffectivePreset.source)

            item {
                LottiePreviewCard(
                    presetName = uiState.previewEffectivePreset.name,
                    rawResId = previewRawResId,
                    isCustomSelected = previewRawResId == null ||
                        !com.vaishnavkk.volix.service.LottieMaterialYouTinter.shouldApplyDynamicTint(previewRawResId, true),
                    composition = uiState.previewComposition,
                    hudShape = previewHudShape,
                    hudMode = settings.hudMode,
                    onHudModeChange = onHudModeChange,
                    showSoundSprite = settings.showSoundSprite,
                    onShowSoundSpriteChange = onShowSoundSpriteChange,
                    useMaterialYouTint = settings.useMaterialYouTint,
                    onUseMaterialYouTintChange = onUseMaterialYouTintChange,
                    progress = uiState.previewProgress,
                    onProgressChange = onPreviewProgressChange,
                    onPreviewOnScreen = if (uiState.hasOverlayPermission) onPreviewLiveHud else null
                )
            }

            item {
                PresetSelectorCard(
                    presets = settings.allPresets,
                    selectedPresetId = settings.activePreset.id,
                    isImporting = uiState.isImporting,
                    onSelectPreset = onSelectPreset,
                    onDeletePreset = onDeletePreset,
                    onImportClick = onImportLottieClick,
                    onSearchWebClick = onOpenWebSearch
                )
            }

            item {
                OrientationProfileCard(
                    edgeSide = settings.edgeSide,
                    hudMode = settings.hudMode,
                    hudShape = previewHudShape,
                    swipePosition = settings.swipePosition,
                    handleThickness = settings.handleThickness,
                    handleOpacity = settings.handleOpacity,
                    handleColorArgb = settings.handleColorArgb,
                    sensitivity = settings.sensitivity,
                    onEdgeSideChange = onEdgeSideChange,
                    onSwipePositionChange = onSwipePositionChange,
                    onHandleThicknessChange = onHandleThicknessChange,
                    onHandleOpacityChange = onHandleOpacityChange,
                    onHandleColorChange = onHandleColorChange,
                    onSensitivityChange = onSensitivityChange
                )
            }

            item {
                BehaviorSettingsCard(
                    settings = settings,
                    onAutoDetectStreamChange = onAutoDetectStreamChange,
                    onHapticsChange = onHapticsChange,
                    onAutoStartOnBootChange = onAutoStartOnBootChange,
                    onHudTimeoutChange = onHudTimeoutChange
                )
            }

            item {
                Text(
                    text = "Volix $versionTag (Build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}
