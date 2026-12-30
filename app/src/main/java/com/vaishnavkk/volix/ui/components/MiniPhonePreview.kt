package com.vaishnavkk.volix.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
 * Clean title-free diagram illustrating the inset trigger handle aligned with the chosen edge bar.
 */
@Composable
fun MiniPhonePreview(
    edgeSide: EdgeSide,
    swipePosition: SwipePosition,
    hudMode: HudMode,
    hudShape: HudShape,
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
    val boxWidth = 64.dp
    val boxHeight = 116.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .height(144.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val scaleX = size.width / virtualWidth.toFloat()
            val scaleY = size.height / virtualHeight.toFloat()
            val corner = CornerRadius(11.dp.toPx(), 11.dp.toPx())

            drawRoundRect(color = screenColor, size = size, cornerRadius = corner)
            drawRoundRect(
                color = frameColor,
                size = size,
                cornerRadius = corner,
                style = Stroke(width = 1.5.dp.toPx())
            )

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
                handleThickness = handleThickness,
                relativeEdgePosition = swipePosition.relativePosition
            )
            val hudW = (hud.width * scaleX).coerceAtLeast(8.dp.toPx())
            val hudH = (hud.height * scaleY).coerceAtLeast(16.dp.toPx())
            val hudX = if (hud.anchor == OverlayAnchor.LEFT_TOP) {
                hud.offsetX * scaleX
            } else {
                size.width - hud.offsetX * scaleX - hudW
            }
            val hudY = hud.offsetY * scaleY
            drawRoundRect(
                color = hudColor,
                topLeft = Offset(hudX, hudY),
                size = Size(hudW, hudH),
                cornerRadius = CornerRadius(minOf(hudW, hudH) / 2f, minOf(hudW, hudH) / 2f)
            )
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
                handleThickness = handleThickness,
                relativeEdgePosition = swipePosition.relativePosition
            )
            val hw = (handle.width * scaleX).coerceIn(2.5.dp.toPx(), 8.dp.toPx())
            val hh = (handle.height * scaleY).coerceAtLeast(18.dp.toPx())
            val hx = if (handle.anchor == OverlayAnchor.LEFT_TOP) {
                handle.offsetX * scaleX
            } else {
                size.width - handle.offsetX * scaleX - hw
            }
            val hy = handle.offsetY * scaleY
            drawRoundRect(
                color = handleColor,
                topLeft = Offset(hx, hy),
                size = Size(hw, hh),
                cornerRadius = CornerRadius(hw / 2f, hw / 2f)
            )
        }
    }
}
