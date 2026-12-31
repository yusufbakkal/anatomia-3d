package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DrawStroke(
    val tool: AnnotationTool,
    val color: Color,
    val width: Float,
    val points: List<Offset>
)

@Composable
fun AnnotationCanvasOverlay(
    tool: AnnotationTool,
    colorHex: Long,
    strokeWidth: Float,
    onSelectTool: (AnnotationTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tool, colorHex, strokeWidth) {
                    detectDragGestures(
                        onDragStart = { start -> activePoints = listOf(start) },
                        onDrag = { change, _ ->
                            change.consume()
                            activePoints = activePoints + change.position
                        },
                        onDragEnd = {
                            if (activePoints.size >= 2) {
                                if (tool == AnnotationTool.ERASER) {
                                    if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                                } else {
                                    strokes.add(DrawStroke(tool, Color(colorHex), strokeWidth, activePoints))
                                }
                            }
                            activePoints = emptyList()
                        }
                    )
                }
        ) {
            fun drawOne(s: DrawStroke) {
                if (s.points.size < 2) return
                if (s.tool == AnnotationTool.ARROW) {
                    val start = s.points.first()
                    val end = s.points.last()
                    drawLine(s.color, start, end, strokeWidth = s.width, cap = StrokeCap.Round)
                    drawCircle(s.color, radius = s.width * 1.4f, center = end)
                } else {
                    val path = Path().apply {
                        moveTo(s.points.first().x, s.points.first().y)
                        for (i in 1 until s.points.size) lineTo(s.points[i].x, s.points[i].y)
                    }
                    drawPath(path, s.color, style = Stroke(width = s.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            strokes.forEach { drawOne(it) }
            if (activePoints.size >= 2 && tool != AnnotationTool.ERASER) {
                drawOne(DrawStroke(tool, Color(colorHex), strokeWidth, activePoints))
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            shape = RoundedCornerShape(16.dp),
            color = HudBg,
            border = BorderStroke(1.dp, HudTeal)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0xFF2DD4BF, 0xFFFFD15C, 0xFFEF4444, 0xFFFFFFFF).forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(if (colorHex == hex) 24.dp else 18.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .clickable { onSelectColor(hex) }
                    )
                }
                AnnotationTool.entries.filter { it != AnnotationTool.TEXT }.forEach { t ->
                    Surface(
                        modifier = Modifier.clickable { onSelectTool(t) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (tool == t) HudTeal.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f)
                    ) {
                        Text(t.labelTr, color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                TextButton(onClick = { strokes.clear() }) { Text("Temizle", color = Color(0xFFFCA5A5), fontSize = 11.sp) }
                TextButton(onClick = onExit) { Text("Bitti", color = HudTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
