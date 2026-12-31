package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CrossSectionOverlay(
    axis: ClippingAxis,
    inverted: Boolean,
    showPip: Boolean,
    progressProvider: () -> Float,
    onSelectAxis: (ClippingAxis) -> Unit,
    onProgressChange: (Float) -> Unit,
    onToggleInvert: () -> Unit,
    onTogglePip: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = HudBg,
        border = BorderStroke(1.dp, HudTeal.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ContentCut, contentDescription = null, tint = HudTeal, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Kesit Anatomisi (Doku Koruyucu PBR)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClippingAxis.entries.forEach { ax ->
                    FilterChip(
                        selected = axis == ax,
                        onClick = { onSelectAxis(ax) },
                        label = { Text(ax.labelTr, fontSize = 11.sp) }
                    )
                }
            }
            if (axis != ClippingAxis.NONE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Slider(
                        value = progressProvider(),
                        onValueChange = onProgressChange,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = HudTeal)
                    )
                    ActionChipBtn(Icons.Default.Flip, if (inverted) "Ters ✓" else "Ters", inverted, onToggleInvert)
                    ActionChipBtn(Icons.Default.Layers, "BT/MR PiP", showPip, onTogglePip)
                }
            }
        }
    }
}

@Composable
fun RadiologyPipWindow(
    axis: ClippingAxis,
    progressProvider: () -> Float,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var offsetX by remember { mutableFloatStateOf(16f) }
    var offsetY by remember { mutableFloatStateOf(120f) }

    Surface(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = 164.dp, height = 178.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            },
        shape = RoundedCornerShape(14.dp),
        color = Color(0xEE0B0E11),
        border = BorderStroke(1.2.dp, HudTeal)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${axis.labelTr} BT/MR", color = HudTeal, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Close, contentDescription = "PiP Kapat", tint = Color.White, modifier = Modifier.size(16.dp).clickable(onClick = onClose))
            }
            Spacer(Modifier.height(4.dp))
            Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val p = progressProvider()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width * (0.28f + 0.14f * sin(p * Math.PI).toFloat())
                val ry = size.height * (0.26f + 0.12f * sin(p * Math.PI).toFloat())
                drawOval(Color(0xFF1E293B), topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2, ry * 2))
                drawOval(Color(0xFFCBD5E1), topLeft = Offset(cx - rx, cy - ry), size = Size(rx * 2, ry * 2), style = Stroke(2.5f))
                drawCircle(Color(0xFFE2E8F0), radius = 10f, center = Offset(cx, cy + ry * 0.45f))
                drawCircle(Color(0xFF0F172A), radius = 4f, center = Offset(cx, cy + ry * 0.56f))
                drawCircle(Color(0xFF94A3B8), radius = rx * 0.35f, center = Offset(cx - rx * 0.32f, cy - ry * 0.05f), style = Stroke(1.5f))
                drawCircle(Color(0xFF94A3B8), radius = rx * 0.35f, center = Offset(cx + rx * 0.32f, cy - ry * 0.05f), style = Stroke(1.5f))
            }
            Text(
                "Kesit: %${(progressProvider() * 100).toInt()}",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
