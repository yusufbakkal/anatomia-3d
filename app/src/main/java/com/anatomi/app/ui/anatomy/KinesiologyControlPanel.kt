package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import kotlinx.collections.immutable.ImmutableList

@Composable
fun KinesiologyControlPanel(
    availableJoints: ImmutableList<JointPivotConfigDto>,
    activeJoint: JointPivotConfigDto?,
    playing: Boolean,
    loop: Boolean,
    speed: Float,
    xrayMuscles: Boolean,
    progressProvider: () -> Float,
    onProgressChange: (Float) -> Unit,
    onSelectJoint: (JointPivotConfigDto?) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLoop: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleXRayMuscles: () -> Unit,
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
                Text(
                    activeJoint?.let { "${it.jointNameTr} • ${it.motionName}" } ?: "Eklem Kinezyolojisi Seçin",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(availableJoints, key = { it.jointId }) { j ->
                    FilterChip(
                        selected = activeJoint?.jointId == j.jointId,
                        onClick = { onSelectJoint(if (activeJoint?.jointId == j.jointId) null else j) },
                        label = { Text(j.jointNameTr, fontSize = 11.sp) }
                    )
                }
            }

            if (activeJoint != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onTogglePlay) {
                        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Oynat/Duraklat", tint = HudTeal)
                    }
                    Slider(
                        value = progressProvider(),
                        onValueChange = onProgressChange,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = HudTeal)
                    )
                    IconButton(onClick = onToggleLoop) {
                        Icon(Icons.Default.Loop, contentDescription = "Döngü", tint = if (loop) HudTeal else Color.Gray)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(0.25f, 0.5f, 1.0f, 2.0f).forEach { sp ->
                        Surface(
                            modifier = Modifier.clickable { onSpeedChange(sp) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (speed == sp) HudTeal.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f)
                        ) {
                            Text("${sp}x", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    ActionChipBtn(Icons.Default.Opacity, "Kas X-Ray", xrayMuscles, onToggleXRayMuscles)
                }
            }
        }
    }
}
