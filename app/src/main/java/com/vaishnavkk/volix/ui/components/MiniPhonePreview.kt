package com.vaishnavkk.volix.ui.components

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
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.ScreenBounds

/**
 * Miniature phone mockup visualizing the locked edge handle and tight Compact/Standard
 * liquid-glass pill placement without manual offset controls.
 */
@Composable
fun MiniPhonePreview(
    edgeSide: EdgeSide,
    hudMode: HudMode,
    hudShape: HudShape,
    handleOpacity: Float,
    handleColorArgb: Long,
    modifier: Modifier = Modifier
) {
    val frameColor = MaterialTheme.colorScheme.outline
    val screenColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val hudColor = Color(0xFF161925).copy(alpha = 0.85f)
    val handleColor = Color(handleColorArgb).copy(alpha = handleOpacity.coerceIn(0.22f, 1f))

    val virtualWidth = 390
    val virtualHeight = 820
    val boxWidth = 98.dp
    val boxHeight = 186.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = boxWidth, height = boxHeight)) {
            val scaleX = size.width / virtualWidth.toFloat()
            val scaleY = size.height / virtualHeight.toFloat()
            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())

            drawRoundRect(color = screenColor, size = size, cornerRadius = corner)
            drawRoundRect(color = frameColor, size = size, cornerRadius = corner, style = Stroke(width = 2.dp.toPx()))

            val bounds = ScreenBounds(widthPx = virtualWidth, heightPx = virtualHeight)
            val hud = OrientationPositionCalculator.calculateHudRect(
                bounds = bounds,
                density = 1f,
                mode = hudMode,
                edgeSide = edgeSide,
                hudShape = hudShape
            )
            val hudW = hud.width * scaleX
            val hudH = hud.height * scaleY
            val hudX = when (hud.anchor) {
                OverlayAnchor.START_CENTER_VERTICAL -> hud.offsetX * scaleX
                OverlayAnchor.END_CENTER_VERTICAL -> size.width - hud.offsetX * scaleX - hudW
                else -> (size.width - hudW) / 2f
            }
            val hudY = (size.height - hudH) / 2f
            drawRoundRect(
                color = hudColor,
                topLeft = Offset(hudX, hudY),
                size = Size(hudW, hudH),
                cornerRadius = CornerRadius(minOf(hudW, hudH) / 2f, minOf(hudW, hudH) / 2f)
            )

            val handle = OrientationPositionCalculator.calculateHandleRect(
                bounds = bounds,
                density = 1f,
                mode = hudMode,
                edgeSide = edgeSide
            )
            val hw = (handle.width * scaleX).coerceAtLeast(4.dp.toPx())
            val hh = (handle.height * scaleY).coerceAtLeast(18.dp.toPx())
            val hx = if (handle.anchor == OverlayAnchor.START_CENTER_VERTICAL) 0f else size.width - hw
            val hy = (size.height - hh) / 2f
            drawRoundRect(
                color = handleColor,
                topLeft = Offset(hx, hy),
                size = Size(hw, hh),
                cornerRadius = CornerRadius(hw / 2f, hw / 2f)
            )
        }
    }
}
