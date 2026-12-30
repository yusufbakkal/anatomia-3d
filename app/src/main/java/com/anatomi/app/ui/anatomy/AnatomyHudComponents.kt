package com.anatomi.app.ui.anatomy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val HudBg = Color(0xD412161B)
val HudTeal = Color(0xFF2DD4BF)
val HudGold = Color(0xFFFFD15C)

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

@Composable
fun TopFloatingToolbar(
    searchQuery: String,
    searchResults: ImmutableList<SearchResultItem>,
    annotationMode: Boolean,
    showLayersDrawer: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectSearchResult: (SearchResultItem) -> Unit,
    onToggleLayers: () -> Unit,
    onToggleAnnotation: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HudIconBtn(Icons.Default.Layers, "12 Sistem Katmanı", showLayersDrawer, onToggleLayers)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 46.dp),
                placeholder = {
                    Text(
                        "Anatomi ara (TR / EN / Latince)…",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Ara", tint = HudTeal) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Temizle", tint = Color.White)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = HudBg,
                    unfocusedContainerColor = Color(0xB812161B),
                    focusedBorderColor = HudTeal,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            HudIconBtn(Icons.Default.Create, "Çizim Modu", annotationMode, onToggleAnnotation)
            HudIconBtn(Icons.Default.Bookmark, "Yer İmleri", false, onOpenBookmarks)
            HudIconBtn(Icons.Default.Refresh, "Sıfırla", false, onReset)
            HudIconBtn(Icons.Default.Settings, "Ayarlar & Kalite", false, onOpenSettings)
        }

        if (searchQuery.trim().length >= 2) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(max = 220.dp),
                shape = RoundedCornerShape(12.dp),
                color = HudBg,
                border = BorderStroke(1.dp, HudTeal.copy(alpha = 0.45f))
            ) {
                if (searchResults.isEmpty()) {
                    Text(
                        "Eşleşen yapı bulunamadı",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(6.dp)) {
                        items(searchResults, key = { it.rawMeshName }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectSearchResult(item) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item.latinName,
                                        color = HudGold,
                                        fontStyle = FontStyle.Italic,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        "${item.turkishName} • ${item.englishName}",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    AnatomyCatalog12.byId(item.systemId).labelTr,
                                    color = HudTeal,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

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

            // Depth Layer Peel Slider (1: Yüzeysel, 2: Orta, 3: Derin)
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

            // 6 Regional Filters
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
        // Quick Dissection Command Bar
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

                // Clinical Info Tabs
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
                drawOval(Color(0xFF1E293B), topLeft = Offset(cx - rx, cy - ry), size = androidx.compose.ui.geometry.Size(rx * 2, ry * 2))
                drawOval(Color(0xFFCBD5E1), topLeft = Offset(cx - rx, cy - ry), size = androidx.compose.ui.geometry.Size(rx * 2, ry * 2), style = Stroke(2.5f))
                // Vertebral body / spinal canal schematic synchronized to slice depth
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

@Composable
fun BookmarksDialog(
    bookmarks: ImmutableList<SavedBookmarkEntity>,
    onSaveNew: (String) -> Unit,
    onRestore: (SavedBookmarkEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161C22),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Sahne Yer İmleri", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        placeholder = { Text("Yer imi adı…", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        onSaveNew(titleInput.ifBlank { "Sahne #${bookmarks.size + 1}" })
                        titleInput = ""
                    }) {
                        Text("Kaydet", color = HudTeal, fontWeight = FontWeight.Bold)
                    }
                }
                if (bookmarks.isEmpty()) {
                    Text("Henüz kayıtlı sahne yok.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onRestore(bm) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.06f)
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${bm.gender} • ${bm.activeSystemsCsv}", color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { onDelete(bm.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Sil", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat", color = HudTeal) }
        }
    )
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
