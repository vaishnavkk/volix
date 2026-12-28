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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.BuildConfig
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OrientationProfile
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.ui.components.BehaviorSettingsCard
import com.vaishnavkk.volix.ui.components.LottiePreviewCard
import com.vaishnavkk.volix.ui.components.OrientationProfileCard
import com.vaishnavkk.volix.ui.components.PermissionBannerCard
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
    onSelectPreset: (String) -> Unit,
    onDeletePreset: (LottiePreset) -> Unit,
    onImportLottieClick: () -> Unit,
    onUpdateProfile: ((OrientationProfile) -> OrientationProfile) -> Unit,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onHudTimeoutChange: (Long) -> Unit,
    onHudScaleChange: (Float) -> Unit,
    onUseMaterialYouTintChange: (Boolean) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onConsumeFeedback()
    }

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
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    AssistChip(
                        onClick = {
                            if (!uiState.hasOverlayPermission) {
                                onRequestOverlayPermission()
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
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onRequestNotificationPermission = onRequestNotificationPermission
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
                            onCheckedChange = onToggleService,
                            enabled = uiState.hasOverlayPermission
                        )
                    }
                }
            }

            val profile = uiState.settings.portraitProfile
            val previewHudShape = OrientationPositionCalculator.resolveHudShape(
                presetSource = uiState.previewEffectivePreset.source,
                isLandscape = false,
                edgeSide = profile.edgeSide
            )
            val previewRotation = if (
                uiState.previewEffectivePreset.source == PresetSource.BUNDLED_LIQUID_BAR &&
                profile.edgeSide == com.vaishnavkk.volix.data.model.EdgeSide.TOP
            ) {
                90f
            } else {
                0f
            }

            val previewRawResId = when (uiState.previewEffectivePreset.source) {
                PresetSource.BUNDLED_LIQUID_BAR ->
                    com.vaishnavkk.volix.R.raw.minimal_vertical_liquid_bar
                PresetSource.BUNDLED_SPEAKER ->
                    com.vaishnavkk.volix.R.raw.pulsing_speaker_icon
                PresetSource.CUSTOM -> null
            }

            item {
                LottiePreviewCard(
                    presetName = uiState.previewEffectivePreset.name,
                    rawResId = previewRawResId,
                    isCustomSelected = previewRawResId == null,
                    composition = uiState.previewComposition,
                    hudShape = previewHudShape,
                    hudScale = uiState.settings.hudScale,
                    onHudScaleChange = onHudScaleChange,
                    barRotationDegrees = previewRotation,
                    useMaterialYouTint = uiState.settings.useMaterialYouTint,
                    onUseMaterialYouTintChange = onUseMaterialYouTintChange,
                    progress = uiState.previewProgress,
                    onProgressChange = onPreviewProgressChange,
                    onPreviewOnScreen = if (uiState.hasOverlayPermission) onPreviewLiveHud else null
                )
            }

            item {
                PresetSelectorCard(
                    presets = uiState.settings.allPresets,
                    selectedPresetId = uiState.settings.activePreset.id,
                    isImporting = uiState.isImporting,
                    onSelectPreset = onSelectPreset,
                    onDeletePreset = onDeletePreset,
                    onImportClick = onImportLottieClick
                )
            }

            item {
                OrientationProfileCard(
                    profile = profile,
                    hudShape = previewHudShape,
                    hudScale = uiState.settings.hudScale,
                    onUpdateProfile = onUpdateProfile
                )
            }

            item {
                BehaviorSettingsCard(
                    settings = uiState.settings,
                    onAutoDetectStreamChange = onAutoDetectStreamChange,
                    onHapticsChange = onHapticsChange,
                    onAutoStartOnBootChange = onAutoStartOnBootChange,
                    onHudTimeoutChange = onHudTimeoutChange
                )
            }

            item {
                Text(
                    text = "Volix • v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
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
