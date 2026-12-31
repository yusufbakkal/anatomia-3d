package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OrientationGizmo(
    yawProvider: () -> Float,
    pitchProvider: () -> Float,
    onSelectPreset: (CameraPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var presetIndex by remember { mutableIntStateOf(0) }
    val presets = remember { CameraPreset.entries }

    Surface(
        modifier = modifier
            .size(64.dp)
            .clickable {
                presetIndex = (presetIndex + 1) % presets.size
                onSelectPreset(presets[presetIndex])
            },
        shape = RoundedCornerShape(14.dp),
        color = HudBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val yaw = yawProvider()
                val pitch = pitchProvider()
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.36f
                val cyaw = cos(yaw)
                val syaw = sin(yaw)
                val cp = cos(pitch)
                val sp = sin(pitch)

                fun proj(x: Float, y: Float, z: Float): Offset {
                    val rx = x * cyaw - z * syaw
                    val rz = x * syaw + z * cyaw
                    val ry = y * cp - rz * sp
                    return Offset(cx + rx * r, cy - ry * r)
                }

                val o = proj(0f, 0f, 0f)
                val xAxis = proj(1f, 0f, 0f)
                val yAxis = proj(0f, 1f, 0f)
                val zAxis = proj(0f, 0f, 1f)

                drawLine(Color(0xFFEF4444), o, xAxis, strokeWidth = 3f, cap = StrokeCap.Round)
                drawLine(Color(0xFF22C55E), o, yAxis, strokeWidth = 3f, cap = StrokeCap.Round)
                drawLine(Color(0xFF3B82F6), o, zAxis, strokeWidth = 3f, cap = StrokeCap.Round)
                drawCircle(Color(0xFFEF4444), radius = 4f, center = xAxis)
                drawCircle(Color(0xFF22C55E), radius = 4f, center = yAxis)
                drawCircle(Color(0xFF3B82F6), radius = 4f, center = zAxis)
            }
            Text(
                presets[presetIndex].labelTr,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 8.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            )
        }
    }
}
