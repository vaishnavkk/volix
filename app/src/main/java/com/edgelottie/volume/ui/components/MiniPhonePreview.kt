package com.edgelottie.volume.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.edgelottie.volume.data.model.OrientationProfile
import com.edgelottie.volume.service.logic.OrientationPositionCalculator
import com.edgelottie.volume.service.logic.ScreenBounds

/**
 * Miniature phone mockup visualizing the exact edge trigger handle and HUD
 * placement for the currently edited Portrait or Landscape profile.
 */
@Composable
fun MiniPhonePreview(
    profile: OrientationProfile,
    isLandscape: Boolean,
    hudShape: com.edgelottie.volume.service.logic.HudShape,
    modifier: Modifier = Modifier
) {
    val frameColor = MaterialTheme.colorScheme.outline
    val screenColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val hudColor = Color(0xFF161925).copy(alpha = 0.85f)
    val handleColor = Color(profile.handleColorArgb).copy(
        alpha = if (profile.enabled) profile.handleOpacity.coerceIn(0.18f, 1f) else 0.1f
    )

    val virtualWidth = if (isLandscape) 820 else 390
    val virtualHeight = if (isLandscape) 390 else 820
    val boxWidth = if (isLandscape) 192.dp else 98.dp
    val boxHeight = if (isLandscape) 98.dp else 182.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isLandscape) 114.dp else 196.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val scaleX = size.width / virtualWidth.toFloat()
            val scaleY = size.height / virtualHeight.toFloat()
            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())

            drawRoundRect(
                color = screenColor,
                size = size,
                cornerRadius = corner
            )
            drawRoundRect(
                color = frameColor,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = 2.dp.toPx())
            )

            val bounds = ScreenBounds(widthPx = virtualWidth, heightPx = virtualHeight)
            val hud = OrientationPositionCalculator.calculateHudRect(bounds, 1f, profile, hudShape)
            drawRoundRect(
                color = hudColor,
                topLeft = Offset(hud.x * scaleX, hud.y * scaleY),
                size = Size(hud.width * scaleX, hud.height * scaleY),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )

            if (profile.enabled) {
                val handle = OrientationPositionCalculator.calculateHandleRect(bounds, 1f, profile)
                val hw = (handle.width * scaleX).coerceAtLeast(4.dp.toPx())
                val hh = (handle.height * scaleY).coerceAtLeast(4.dp.toPx())
                val hx = (handle.x * scaleX).coerceIn(0f, size.width - hw)
                val hy = (handle.y * scaleY).coerceIn(0f, size.height - hh)
                drawRoundRect(
                    color = handleColor,
                    topLeft = Offset(hx, hy),
                    size = Size(hw, hh),
                    cornerRadius = CornerRadius(minOf(hw, hh) / 2f, minOf(hw, hh) / 2f)
                )
            }
        }
    }
}
