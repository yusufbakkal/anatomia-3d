package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableSet
import kotlin.math.roundToInt

@Composable
fun SystemLayersDrawer(
    gender: BodyGender,
    activeSystems: ImmutableSet<String>,
    activeRegionId: String?,
    depthLayerLevel: Int,
    onToggleGender: () -> Unit,
    onToggleSystem: (String) -> Unit,
    onSelectRegion: (String?) -> Unit,
    onDepthChange: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(276.dp)
            .fillMaxHeight(),
        shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
        color = Color(0xEC111519),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Anatomik Katmanlar (12)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleGender, modifier = Modifier.size(36.dp)) {
                    Icon(
                        if (gender == BodyGender.MALE) Icons.Default.Male else Icons.Default.Female,
                        contentDescription = gender.labelTr,
                        tint = if (gender == BodyGender.FEMALE) Color(0xFFF472B6) else HudTeal
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                }
            }

            Column {
                val depthLabel = when (depthLayerLevel) {
                    1 -> "Derin Katmanlar"
                    2 -> "Orta + Derin"
                    else -> "Tüm Katmanlar (Yüzeysel Dahil)"
                }
                Text("Kas Soyma Derinliği: $depthLabel", color = HudTeal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(
                    value = depthLayerLevel.toFloat(),
                    onValueChange = { onDepthChange(it.roundToInt()) },
                    valueRange = 1f..3f,
                    steps = 1,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = HudTeal)
                )
            }

            Text("Bölgesel Filtre (6)", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AnatomyCatalog12.regions, key = { it.id }) { reg ->
                    FilterChip(
                        selected = activeRegionId == reg.id,
                        onClick = { onSelectRegion(reg.id) },
                        label = { Text(reg.labelTr, fontSize = 11.sp) }
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(AnatomyCatalog12.systems, key = { it.id }) { sys ->
                    val active = sys.id in activeSystems
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleSystem(sys.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) sys.accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.04f),
                        border = BorderStroke(1.dp, if (active) sys.accentColor else Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(sys.accentColor)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sys.labelTr, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(sys.labelLatin, color = Color(0xFF94A3B8), fontSize = 10.sp, fontStyle = FontStyle.Italic)
                            }
                            Text(if (active) "AÇIK" else "KAPALI", color = if (active) HudTeal else Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
