package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList

@Composable
fun DissectionAndInfoSheet(
    selectedParts: ImmutableList<SelectedAnatomyPart>,
    fadeOthers: Boolean,
    isolatedMeshName: String?,
    multiSelectMode: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onHide: () -> Unit,
    onFade: () -> Unit,
    onFadeOthers: () -> Unit,
    onIsolate: () -> Unit,
    onShowRelated: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onReset: () -> Unit,
    onSpeak: (String) -> Unit,
    onClose: () -> Unit
) {
    val primary = selectedParts.firstOrNull() ?: return
    var activeTab by remember(primary.rawMeshName) { mutableIntStateOf(0) }
    val tabs = listOf("Özet", "Origo/Ins", "Damar/Sinir", "Klinik")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { ActionChipBtn(Icons.Default.VisibilityOff, "Gizle", false, onHide) }
            item { ActionChipBtn(Icons.Default.Opacity, "X-Ray", false, onFade) }
            item { ActionChipBtn(Icons.Default.Opacity, "Diğer. Soldur", fadeOthers, onFadeOthers) }
            item { ActionChipBtn(Icons.Default.CenterFocusStrong, "İzole", isolatedMeshName == primary.rawMeshName, onIsolate) }
            item { ActionChipBtn(Icons.Default.AccountTree, "İlişkili", false, onShowRelated) }
            item { ActionChipBtn(Icons.Default.PushPin, if (multiSelectMode) "Çoklu ✓" else "Çoklu", multiSelectMode, onToggleMultiSelect) }
            if (canUndo) item { ActionChipBtn(Icons.AutoMirrored.Filled.Undo, "Geri", false, onUndo) }
            if (canRedo) item { ActionChipBtn(Icons.AutoMirrored.Filled.Redo, "İleri", false, onRedo) }
            item { ActionChipBtn(Icons.Default.Refresh, "Sıfırla", false, onReset) }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = HudBg,
            border = BorderStroke(1.dp, HudTeal.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (primary.hierarchyPath.isNotBlank()) {
                            Text(
                                primary.hierarchyPath,
                                color = HudTeal,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            primary.turkishName + if (selectedParts.size > 1) " (+${selectedParts.size - 1})" else "",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${primary.latinName} • ${primary.englishName}",
                            color = HudGold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onSpeak(primary.latinName) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Latince Telaffuz", tint = HudTeal)
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tabs.forEachIndexed { idx, lbl ->
                        Surface(
                            modifier = Modifier.clickable { activeTab = idx },
                            shape = RoundedCornerShape(8.dp),
                            color = if (activeTab == idx) HudTeal.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f)
                        ) {
                            Text(
                                lbl,
                                color = if (activeTab == idx) HudTeal else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val bodyText = when (activeTab) {
                    0 -> primary.description.ifBlank { "Anatomik yapı: ${primary.latinName}" }
                    1 -> buildString {
                        if (primary.origin.isNotBlank()) append("Origo: ${primary.origin}\n")
                        if (primary.insertion.isNotBlank()) append("Insertio: ${primary.insertion}\n")
                        if (primary.action.isNotBlank()) append("Fonksiyon: ${primary.action}")
                    }.ifBlank { "Bu yapı için origo/insertio kaydı yok." }
                    2 -> buildString {
                        if (primary.innervation.isNotBlank()) append("İnervasyon: ${primary.innervation}\n")
                        if (primary.bloodSupply.isNotBlank()) append("Kanlanma: ${primary.bloodSupply}")
                    }.ifBlank { "Damar/sinir beslenme verisi tanımlanmamış." }
                    else -> primary.clinicalNotes.ifBlank { "Klinik not eklenmemiş." }
                }
                Text(bodyText, color = Color(0xFFE2E8F0), fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
