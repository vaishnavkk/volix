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
import androidx.compose.material3.OutlinedButton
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
    onSelectTab: (OrientationTab) -> Unit,
    onUpdatePortraitProfile: ((OrientationProfile) -> OrientationProfile) -> Unit,
    onUpdateLandscapeProfile: ((OrientationProfile) -> OrientationProfile) -> Unit,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onHudTimeoutChange: (Long) -> Unit,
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
        else -> "Paused"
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
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Edge Gesture Service",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (uiState.isServiceRunning) {
                                        "Swipe your screen edge to control volume smoothly."
                                    } else {
                                        "Turn on to replace broken hardware volume buttons."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Switch(
                                checked = uiState.isServiceRunning,
                                onCheckedChange = onToggleService,
                                enabled = uiState.hasOverlayPermission
                            )
                        }
                        if (uiState.hasOverlayPermission) {
                            OutlinedButton(
                                onClick = onPreviewLiveHud,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Preview Live Overlay HUD")
                            }
                        }
                    }
                }
            }

            val previewIsLandscape = uiState.selectedTab == OrientationTab.LANDSCAPE
            val previewProfile = if (previewIsLandscape) {
                uiState.settings.landscapeProfile
            } else {
                uiState.settings.portraitProfile
            }
            val previewHudShape = com.vaishnavkk.volix.service.logic.OrientationPositionCalculator.resolveHudShape(
                presetSource = uiState.previewEffectivePreset.source,
                isLandscape = previewIsLandscape,
                edgeSide = previewProfile.edgeSide
            )

            val previewRawResId = when (uiState.previewEffectivePreset.source) {
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR ->
                    com.vaishnavkk.volix.R.raw.minimal_vertical_liquid_bar
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_SPEAKER ->
                    com.vaishnavkk.volix.R.raw.pulsing_speaker_icon
                com.vaishnavkk.volix.data.model.PresetSource.CUSTOM -> null
            }

            item {
                LottiePreviewCard(
                    presetName = uiState.previewEffectivePreset.name,
                    rawResId = previewRawResId,
                    isCustomSelected = previewRawResId == null,
                    composition = uiState.previewComposition,
                    hudShape = previewHudShape,
                    useMaterialYouTint = uiState.settings.useMaterialYouTint,
                    onUseMaterialYouTintChange = onUseMaterialYouTintChange,
                    progress = uiState.previewProgress,
                    onProgressChange = onPreviewProgressChange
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
                    selectedTab = uiState.selectedTab,
                    portraitProfile = uiState.settings.portraitProfile,
                    landscapeProfile = uiState.settings.landscapeProfile,
                    hudShape = previewHudShape,
                    onSelectTab = onSelectTab,
                    onUpdateProfile = { transform ->
                        if (uiState.selectedTab == OrientationTab.LANDSCAPE) {
                            onUpdateLandscapeProfile(transform)
                        } else {
                            onUpdatePortraitProfile(transform)
                        }
                    }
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
