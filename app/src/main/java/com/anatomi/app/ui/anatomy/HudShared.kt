package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val HudBg = Color(0xD412161B)
val HudTeal = Color(0xFF2DD4BF)
val HudGold = Color(0xFFFFD15C)

@Composable
fun HudIconBtn(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) HudTeal.copy(alpha = 0.28f) else Color(0x9412161B))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (active) HudTeal else Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun ActionChipBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.heightIn(min = 42.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) HudTeal.copy(alpha = 0.25f) else HudBg,
        border = BorderStroke(1.dp, if (active) HudTeal else Color.White.copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) HudTeal else Color.White, modifier = Modifier.size(16.dp))
            Text(label, color = if (active) HudTeal else Color.White, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
fun SettingsAndAttributionDialog(
    quality: RenderQualityProfile,
    backgroundTheme: StudioBackgroundTheme,
    isOrthographic: Boolean,
    onQualityChange: (RenderQualityProfile) -> Unit,
    onBackgroundChange: (StudioBackgroundTheme) -> Unit,
    onToggleOrtho: () -> Unit,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161C22),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Render Kalitesi & Lisans", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("GPU Kalite Profili (LOD / MSAA / SSAO / Dinamik Çözünürlük)", color = HudTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(RenderQualityProfile.entries) { p ->
                        FilterChip(selected = quality == p, onClick = { onQualityChange(p) }, label = { Text(p.labelTr, fontSize = 11.sp) })
                    }
                }
                Text("Arka Plan Teması", color = HudTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudioBackgroundTheme.entries) { bg ->
                        FilterChip(selected = backgroundTheme == bg, onClick = { onBackgroundChange(bg) }, label = { Text(bg.labelTr, fontSize = 11.sp) })
                    }
                }
                FilterChip(
                    selected = isOrthographic,
                    onClick = onToggleOrtho,
                    label = { Text(if (isOrthographic) "Kamera: Ortografik" else "Kamera: Perspektif", fontSize = 11.sp) }
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Text("3B Model ve Motor Atıfları (15 GLB paketli)", color = HudTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AttributionLinkRow("• BodyParts3D © DBCLS (CC BY-SA 2.1 JP)") {
                        runCatching { uriHandler.openUri("https://lifesciencedb.jp/bp3d/") }
                    }
                    AttributionLinkRow("• Z-Anatomy TA2 Atlas (CC BY-SA 4.0)") {
                        runCatching { uriHandler.openUri("https://github.com/Z-Anatomy/Models-of-human-anatomy") }
                    }
                    AttributionLinkRow("• HuBMAP Female Reference Atlas (CC BY 4.0 / birleşik CC BY-SA 4.0)") {
                        runCatching { uriHandler.openUri("https://humanatlas.io/3d-reference-library") }
                    }
                    AttributionLinkRow("• SceneView 2.3.0 & Google Filament 1.56.0 (Apache 2.0)") {
                        runCatching { uriHandler.openUri("https://github.com/google/filament") }
                    }
                }
                Text(
                    "Türev 3B modeller ShareAlike (CC BY-SA 4.0) kapsamındadır. Eğitim amaçlıdır; klinik tanı yerine geçmez.",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tamam", color = HudTeal) }
        }
    )
}

@Composable
private fun AttributionLinkRow(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = HudGold,
        fontSize = 11.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    )
}
