package com.vaishnavkk.volix.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.ScreenBounds

/**
 * Horizontal Figma-style swipe area preview card showing live Top/Center/Bottom placement
 * and Thin/Standard/Wide screen-guard touch handle thickness.
 */
@Composable
fun MiniPhonePreview(
    edgeSide: EdgeSide,
    hudMode: HudMode,
    hudShape: HudShape,
    swipePosition: SwipePosition,
    handleThickness: HandleThickness,
    handleOpacity: Float,
    handleColorArgb: Long,
    modifier: Modifier = Modifier
) {
    val frameColor = MaterialTheme.colorScheme.outline
    val screenColor = MaterialTheme.colorScheme.surface
    val hudColor = Color(0xFF161925).copy(alpha = 0.88f)
    val handleColor = Color(handleColorArgb).copy(alpha = handleOpacity.coerceIn(0.30f, 1f))
    val activeAccent = MaterialTheme.colorScheme.primary

    val virtualWidth = 390
    val virtualHeight = 820
    val boxWidth = 54.dp
    val boxHeight = 98.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val scaleX = size.width / virtualWidth.toFloat()
            val scaleY = size.height / virtualHeight.toFloat()
            val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())

            drawRoundRect(color = screenColor, size = size, cornerRadius = corner)
            drawRoundRect(
                color = frameColor,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Subtle speaker notch indicator at top
            drawRoundRect(
                color = frameColor.copy(alpha = 0.5f),
                topLeft = Offset(size.width * 0.36f, 4.dp.toPx()),
                size = Size(size.width * 0.28f, 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )

            val bounds = ScreenBounds(widthPx = virtualWidth, heightPx = virtualHeight)
            val hud = OrientationPositionCalculator.calculateHudRect(
                bounds = bounds,
                density = 1f,
                mode = hudMode,
                edgeSide = edgeSide,
                hudShape = hudShape,
                swipePosition = swipePosition
            )
            val hudW = (hud.width * scaleX).coerceAtLeast(8.dp.toPx())
            val hudH = (hud.height * scaleY).coerceAtLeast(14.dp.toPx())
            val hudX = when (hud.anchor) {
                OverlayAnchor.START_CENTER_VERTICAL -> hud.offsetX * scaleX
                OverlayAnchor.END_CENTER_VERTICAL -> size.width - hud.offsetX * scaleX - hudW
                else -> (size.width - hudW) / 2f
            }
            val hudY = ((size.height - hudH) / 2f + hud.offsetY * scaleY)
                .coerceIn(8.dp.toPx(), (size.height - hudH - 6.dp.toPx()).coerceAtLeast(8.dp.toPx()))
            drawRoundRect(
                color = hudColor,
                topLeft = Offset(hudX, hudY),
                size = Size(hudW, hudH),
                cornerRadius = CornerRadius(minOf(hudW, hudH) / 2f, minOf(hudW, hudH) / 2f)
            )
            // Inner accent fill indicator
            val innerW = (hudW * 0.5f).coerceAtLeast(3.dp.toPx())
            val innerH = (hudH * 0.52f).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                color = activeAccent,
                topLeft = Offset(hudX + (hudW - innerW) / 2f, hudY + hudH - innerH - 3.dp.toPx()),
                size = Size(innerW, innerH),
                cornerRadius = CornerRadius(innerW / 2f, innerW / 2f)
            )

            val handle = OrientationPositionCalculator.calculateHandleRect(
                bounds = bounds,
                density = 1f,
                mode = hudMode,
                edgeSide = edgeSide,
                swipePosition = swipePosition,
                handleThickness = handleThickness
            )
            val hw = (handle.width * scaleX).coerceIn(2.5.dp.toPx(), 8.dp.toPx())
            val hh = (handle.height * scaleY).coerceAtLeast(16.dp.toPx())
            val hx = if (handle.anchor == OverlayAnchor.START_CENTER_VERTICAL) 0f else size.width - hw
            val hy = ((size.height - hh) / 2f + handle.offsetY * scaleY)
                .coerceIn(8.dp.toPx(), (size.height - hh - 6.dp.toPx()).coerceAtLeast(8.dp.toPx()))
            drawRoundRect(
                color = handleColor,
                topLeft = Offset(hx, hy),
                size = Size(hw, hh),
                cornerRadius = CornerRadius(hw / 2f, hw / 2f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Swipe area preview",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "${edgeSide.label} edge • ${swipePosition.label} • ${handleThickness.dpLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Auto-centers upright in landscape.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
