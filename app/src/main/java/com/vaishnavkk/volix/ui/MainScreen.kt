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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.vaishnavkk.volix.data.WebLottieResult
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.ui.components.BehaviorSettingsCard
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
    onHudModeChange: (HudMode) -> Unit,
    onHandleThicknessChange: (HandleThickness) -> Unit,
    onShowSpiritBuddyChange: (Boolean) -> Unit,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onSwipePositionChange: (SwipePosition) -> Unit,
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
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onAutoHideDelayChange: (AutoHideDelay) -> Unit,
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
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
                    shape = RoundedCornerShape(24.dp),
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
                            .padding(horizontal = 20.dp, vertical = 14.dp),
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
            val hudShape = OrientationPositionCalculator.resolveHudShape(
                presetSource = settings.activePreset.source,
                barRotationDegrees = 0f
            )

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Overlay Size",
                            style = MaterialTheme.typography.titleMedium
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            HudMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = settings.hudMode == mode,
                                    onClick = { onHudModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = HudMode.entries.size
                                    ),
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                PresetSelectorCard(
                    presets = settings.allPresets,
                    selectedPresetId = settings.activePreset.id,
                    isImporting = uiState.isImporting,
                    showSpiritBuddy = settings.showSpiritBuddy,
                    onShowSpiritBuddyChange = onShowSpiritBuddyChange,
                    onSelectPreset = onSelectPreset,
                    onDeletePreset = onDeletePreset,
                    onImportClick = onImportLottieClick,
                    onSearchWebClick = onOpenWebSearch
                )
            }

            item {
                OrientationProfileCard(
                    edgeSide = settings.edgeSide,
                    swipePosition = settings.swipePosition,
                    hudMode = settings.hudMode,
                    hudShape = hudShape,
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
                    onAutoStartOnBootChange = onAutoStartOnBootChange,
                    onAutoHideDelayChange = onAutoHideDelayChange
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
