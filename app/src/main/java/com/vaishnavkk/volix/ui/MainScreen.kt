package com.vaishnavkk.volix.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.BuildConfig
import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.ui.components.BehaviorSettingsCard
import com.vaishnavkk.volix.ui.components.OrientationProfileCard
import com.vaishnavkk.volix.ui.components.PermissionBannerCard
import com.vaishnavkk.volix.ui.components.PermissionRationaleDialog
import com.vaishnavkk.volix.ui.components.PermissionRequestTarget
import com.vaishnavkk.volix.ui.components.StyleSelectorCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleService: (Boolean) -> Unit,
    onVolumeStyleChange: (VolumeStyle) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onShowBuddyChange: (Boolean) -> Unit,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onSwipePositionChange: (SwipePosition) -> Unit,
    onHandleThicknessChange: (HandleThickness) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    onHandleColorChange: (Long) -> Unit,
    onSensitivityChange: (Float) -> Unit,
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

    val background by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.background,
        animationSpec = tween(260),
        label = "screenBackground"
    )

    Scaffold(
        containerColor = background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Volix",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = background
                )
            )
        }
    ) { innerPadding ->
        val settings = uiState.settings

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnimatedVisibility(
                    visible = !uiState.hasOverlayPermission || !uiState.hasNotificationPermission,
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(160))
                ) {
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Volume overlay",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        com.vaishnavkk.volix.ui.components.GlassSwitch(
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

            item {
                StyleSelectorCard(
                    selectedStyle = settings.volumeStyle,
                    showBuddy = settings.showBuddy,
                    onStyleChange = onVolumeStyleChange,
                    onShowBuddyChange = onShowBuddyChange
                )
            }

            item {
                OrientationProfileCard(
                    edgeSide = settings.edgeSide,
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
                    onThemeModeChange = onThemeModeChange,
                    onAutoDetectStreamChange = onAutoDetectStreamChange,
                    onAutoStartOnBootChange = onAutoStartOnBootChange,
                    onAutoHideDelayChange = onAutoHideDelayChange
                )
            }

            item {
                Text(
                    text = "Volix v${BuildConfig.VERSION_NAME}",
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
