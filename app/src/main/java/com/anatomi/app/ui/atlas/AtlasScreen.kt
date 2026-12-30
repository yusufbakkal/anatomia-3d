package com.anatomi.app.ui.atlas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.anatomi.app.core.LatinTtsManager
import com.anatomi.app.data.local.Full3DCatalogLoader
import com.anatomi.app.data.local.MeshCatalogItem
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.repository.AnatomyRepository
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import com.anatomi.app.ui.viewer3d.AnatomySceneController
import com.anatomi.app.ui.viewer3d.AnatomySceneView
import com.anatomi.app.ui.viewer3d.Nearby3DStructure
import com.anatomi.app.ui.viewer3d.Picked3DStructure
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class StudioViewMode {
    VIEWER_3D,
    BROWSER,
    ANIMATIONS
}

data class AtlasUiState(
    val dbStructures: List<AnatomyStructureEntity> = emptyList(),
    val full3DCatalog: List<MeshCatalogItem> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<MeshCatalogItem> = emptyList(),
    val activeSystems: Set<String> = setOf("iskelet"),
    val bodyGender: String = "male",
    val viewMode: StudioViewMode = StudioViewMode.VIEWER_3D,
    val fadeOthers: Boolean = false,
    val ghostOpacity: Float = 0.15f,
    val showCameraMenu: Boolean = false,
    val showAttributionDialog: Boolean = false
)

@HiltViewModel
class AtlasViewModel @Inject constructor(
    repository: AnatomyRepository,
    private val fullCatalogLoader: Full3DCatalogLoader,
    val metadataResolver: AnatomyMetadataResolver,
    private val ttsManager: LatinTtsManager
) : ViewModel() {
    val controller = AnatomySceneController()

    private val catalog = MutableStateFlow<List<MeshCatalogItem>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val activeSystems = MutableStateFlow(setOf("iskelet"))
    private val bodyGender = MutableStateFlow("male")
    private val viewMode = MutableStateFlow(StudioViewMode.VIEWER_3D)
    private val fadeOthers = MutableStateFlow(false)
    private val ghostOpacity = MutableStateFlow(0.15f)
    private val showCameraMenu = MutableStateFlow(false)
    private val showAttributionDialog = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            catalog.value = fullCatalogLoader.loadAllStructures()
        }
    }

    val uiState: StateFlow<AtlasUiState> = combine(
        combine(repository.observeAllStructures(), catalog, searchQuery) { db, cat, q -> Triple(db, cat, q) },
        combine(activeSystems, bodyGender, viewMode) { s, g, vm -> Triple(s, g, vm) },
        combine(fadeOthers, ghostOpacity, showCameraMenu, showAttributionDialog) { f, go, cm, attr ->
            listOf(f, go, cm, attr)
        }
    ) { dataTriple, navTriple, flags ->
        val (db, cat, q) = dataTriple
        val trimmed = q.trim().lowercase()
        val results = if (trimmed.length >= 2) {
            cat.filter {
                it.latinName.lowercase().contains(trimmed) ||
                    it.englishName.lowercase().contains(trimmed)
            }.take(30)
        } else {
            emptyList()
        }

        AtlasUiState(
            dbStructures = db,
            full3DCatalog = cat,
            searchQuery = q,
            searchResults = results,
            activeSystems = navTriple.first,
            bodyGender = navTriple.second,
            viewMode = navTriple.third,
            fadeOthers = flags[0] as Boolean,
            ghostOpacity = flags[1] as Float,
            showCameraMenu = flags[2] as Boolean,
            showAttributionDialog = flags[3] as Boolean
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AtlasUiState())

    fun setViewMode(mode: StudioViewMode) {
        viewMode.value = mode
    }

    fun toggleSystem(layerId: String) {
        val next = activeSystems.value.toMutableSet()
        val enable = layerId !in next
        if (enable) next.add(layerId) else if (next.size > 1) next.remove(layerId) else return
        activeSystems.value = next
    }

    fun dressNextLayer() {
        val ordered = AtlasCatalog.layersForGender(bodyGender.value).map { it.id }
        val nextLayer = ordered.firstOrNull { it !in activeSystems.value } ?: return
        activeSystems.value = activeSystems.value + nextLayer
    }

    fun peelTopLayer() {
        val ordered = AtlasCatalog.layersForGender(bodyGender.value).map { it.id }
        val current = activeSystems.value
        if (current.size <= 1) return
        val topActive = ordered.lastOrNull { it in current } ?: return
        if (topActive == "iskelet" && current.size == 1) return
        activeSystems.value = (current - topActive).ifEmpty { setOf("iskelet") }
    }

    fun toggleGender() {
        val next = if (bodyGender.value == "male") "female" else "male"
        bodyGender.value = next
        controller.clearSelection()
        if (next == "male") {
            activeSystems.value = activeSystems.value - "deri"
        }
    }

    fun toggleFadeOthers() {
        fadeOthers.value = !fadeOthers.value
    }

    fun setGhostOpacity(opacity: Float) {
        ghostOpacity.value = opacity
    }

    fun toggleCameraMenu() {
        showCameraMenu.value = !showCameraMenu.value
    }

    fun setShowAttribution(show: Boolean) {
        showAttributionDialog.value = show
    }

    fun resetAllViewState() {
        fadeOthers.value = false
        controller.resetScene()
    }

    fun openBrowserCard(card: AtlasBrowserCard) {
        val nextSystems = mutableSetOf("iskelet")
        if (card.systemId == "kas") {
            nextSystems.add("kas_deep")
            nextSystems.add("kas_superficial")
        } else {
            nextSystems.add(card.systemId)
        }
        activeSystems.value = nextSystems
        controller.openAtlasRegion(card.systemId, card.keywordRegex, card.cameraPreset)
        viewMode.value = StudioViewMode.VIEWER_3D
    }

    fun openCatalogStructure(item: MeshCatalogItem) {
        val added = if (item.systemId == "kas") setOf("kas_deep", "kas_superficial") else setOf(item.systemId)
        activeSystems.value = activeSystems.value + added
        searchQuery.value = ""
        controller.focusStructure(item.systemId, item.rawName)
        viewMode.value = StudioViewMode.VIEWER_3D
    }

    fun focusExternalStructure(systemId: String, latinQuery: String) {
        val mappedSys = when (systemId) {
            "skeletale" -> "iskelet"
            "articulare" -> "eklem"
            "musculare" -> "kas"
            "cardiovasculare" -> "dolasim"
            "nervosum", "sensuum" -> "sinir"
            "lymphoideum" -> "lenf"
            "respiratorium", "digestorium", "urinarium", "genitale", "endocrinum" -> "ic-organlar"
            else -> systemId
        }
        activeSystems.value = if (mappedSys == "kas") {
            activeSystems.value + setOf("iskelet", "kas_deep", "kas_superficial")
        } else {
            activeSystems.value + mappedSys
        }
        controller.focusStructure(mappedSys, latinQuery)
        viewMode.value = StudioViewMode.VIEWER_3D
    }

    fun updateSearch(q: String) {
        searchQuery.value = q
    }

    fun speakLatin(text: String) {
        ttsManager.speak(text)
    }

    fun findMatchingDetailId(picked: Picked3DStructure): String? {
        val la = picked.latinBase.lowercase()
        val en = picked.englishName.lowercase()
        return uiState.value.dbStructures.firstOrNull { st ->
            val stLa = st.nameLatin.lowercase()
            la.contains(stLa) || stLa.contains(la) ||
                st.synonyms.lowercase().contains(en) ||
                st.id.replace("_", " ").let { en.contains(it) || la.contains(it) }
        }?.id
    }
}

private val StudioCardBg = Color(0xFF20262C)
private val StudioOverlayBg = Color(0xD812161A)
private val StudioTeal = Color(0xFF2DD4BF)

private fun layerIconFor(id: String): ImageVector = when (id) {
    "iskelet" -> Icons.Default.AccessibilityNew
    "eklem" -> Icons.Default.Hub
    "ic-organlar" -> Icons.Default.Healing
    "dolasim" -> Icons.Default.Favorite
    "sinir" -> Icons.Default.Bolt
    "lenf" -> Icons.Default.WaterDrop
    "kas_deep", "kas_superficial" -> Icons.Default.FitnessCenter
    "cover" -> Icons.Default.Layers
    "deri" -> Icons.Default.Shield
    else -> Icons.Default.Spa
}

private fun shortLayerLabel(id: String): String = when (id) {
    "iskelet" -> "Kemik"
    "eklem" -> "Eklem"
    "ic-organlar" -> "Organ"
    "dolasim" -> "Damar"
    "sinir" -> "Sinir"
    "lenf" -> "Lenf"
    "kas_deep" -> "Derin"
    "kas_superficial" -> "Kas"
    "cover" -> "Fasya"
    "deri" -> "Deri"
    else -> id
}

@Composable
fun AtlasScreen(
    onOpenDetail: (String) -> Unit,
    onOpenMenuDrawer: () -> Unit = {},
    requestedViewMode: StudioViewMode? = null,
    onConsumeViewMode: () -> Unit = {},
    focusSystemId: String? = null,
    focusQuery: String? = null,
    onConsumeFocus: () -> Unit = {},
    viewModel: AtlasViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selected3D by viewModel.controller.selectedStructure.collectAsStateWithLifecycle()
    val loadingMessage by viewModel.controller.loadingMessage.collectAsStateWithLifecycle()
    val errorMessage by viewModel.controller.errorMessage.collectAsStateWithLifecycle()
    val isolatedRawName by viewModel.controller.isolatedRawName.collectAsStateWithLifecycle()

    LaunchedEffect(requestedViewMode) {
        if (requestedViewMode != null) {
            viewModel.setViewMode(
                if (requestedViewMode == StudioViewMode.ANIMATIONS) StudioViewMode.BROWSER else requestedViewMode
            )
            onConsumeViewMode()
        }
    }

    LaunchedEffect(focusSystemId, focusQuery) {
        if (!focusSystemId.isNullOrBlank() && !focusQuery.isNullOrBlank()) {
            viewModel.focusExternalStructure(focusSystemId, focusQuery)
            onConsumeFocus()
        }
    }

    val handleLocalBack = state.showCameraMenu ||
        state.showAttributionDialog ||
        state.viewMode != StudioViewMode.VIEWER_3D ||
        state.searchQuery.isNotBlank()

    BackHandler(enabled = handleLocalBack) {
        when {
            state.showAttributionDialog -> viewModel.setShowAttribution(false)
            state.showCameraMenu -> viewModel.toggleCameraMenu()
            state.searchQuery.isNotBlank() -> viewModel.updateSearch("")
            state.viewMode != StudioViewMode.VIEWER_3D -> viewModel.setViewMode(StudioViewMode.VIEWER_3D)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14181C))
    ) {
        // Native Jetpack Compose SceneView / Filament 3D Viewport
        AnatomySceneView(
            controller = viewModel.controller,
            metadataResolver = viewModel.metadataResolver,
            bodyGender = state.bodyGender,
            activeLayers = state.activeSystems,
            fadeOthers = state.fadeOthers,
            ghostOpacity = state.ghostOpacity,
            modifier = Modifier.fillMaxSize()
        )

        if (state.viewMode == StudioViewMode.VIEWER_3D) {
            // Top bar: Search + Reset View + Attribution Info
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolbarIconBtn(Icons.Default.GridView, "Anatomi Atlası Tarayıcısı", false) {
                        viewModel.setViewMode(StudioViewMode.BROWSER)
                    }

                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearch,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        placeholder = {
                            Text(
                                "Yapı ara (Femur, Aorta, Deltoid…)",
                                fontSize = 13.sp,
                                color = Color(0xFF9AA7B2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Yapı Ara", tint = StudioTeal)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearch("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Aramayı Temizle", tint = Color.White)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = StudioOverlayBg,
                            unfocusedContainerColor = Color(0xB812161A),
                            focusedBorderColor = StudioTeal,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )

                    ToolbarIconBtn(Icons.Default.Refresh, "Görünümü Sıfırla", false, viewModel::resetAllViewState)
                    ToolbarIconBtn(Icons.Default.Info, "Lisans ve Atıf Bilgisi", state.showAttributionDialog) {
                        viewModel.setShowAttribution(true)
                    }
                    ToolbarIconBtn(Icons.Default.MoreVert, "Menü", false, onOpenMenuDrawer)
                }

                // Live Search Results Dropdown connected directly to Full3DCatalogLoader
                if (state.searchQuery.trim().length >= 2) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .heightIn(max = 240.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = StudioOverlayBg,
                        border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.45f))
                    ) {
                        if (state.searchResults.isEmpty()) {
                            Text(
                                "Eşleşen anatomik yapı bulunamadı",
                                color = Color(0xFF9AA7B2),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(14.dp)
                            )
                        } else {
                            LazyColumn(contentPadding = PaddingValues(6.dp)) {
                                items(state.searchResults) { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.openCatalogStructure(item) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                item.latinName,
                                                color = Color(0xFFFFD15C),
                                                fontStyle = FontStyle.Italic,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                item.englishName,
                                                color = Color(0xFFCBD5E1),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            shortLayerLabel(item.systemId),
                                            color = StudioTeal,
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

            // Right-edge compact camera & undo/redo controls
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ToolbarIconBtn(Icons.Default.ZoomIn, "Yakınlaştır", false) { viewModel.controller.zoomIn() }
                ToolbarIconBtn(Icons.Default.ZoomOut, "Uzaklaştır", false) { viewModel.controller.zoomOut() }
                ToolbarIconBtn(Icons.AutoMirrored.Filled.Undo, "Gizlemeyi Geri Al", false) { viewModel.controller.undo() }
                ToolbarIconBtn(Icons.AutoMirrored.Filled.Redo, "Gizlemeyi İleri Al", false) { viewModel.controller.redo() }
                ToolbarIconBtn(Icons.Default.ViewInAr, "Kamera ve Opaklık Ayarları", state.showCameraMenu, viewModel::toggleCameraMenu)
            }

            // Camera Presets & Ghost Opacity Popover
            if (state.showCameraMenu) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 62.dp, start = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = StudioOverlayBg,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Kamera Açıları", color = StudioTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallPresetChip("Ön") { viewModel.controller.setCameraPreset("front"); viewModel.toggleCameraMenu() }
                            SmallPresetChip("Arka") { viewModel.controller.setCameraPreset("back"); viewModel.toggleCameraMenu() }
                            SmallPresetChip("Sol") { viewModel.controller.setCameraPreset("left"); viewModel.toggleCameraMenu() }
                            SmallPresetChip("Sağ") { viewModel.controller.setCameraPreset("right"); viewModel.toggleCameraMenu() }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SmallPresetChip("Baş") { viewModel.controller.setCameraPreset("head"); viewModel.toggleCameraMenu() }
                            SmallPresetChip("Gövde") { viewModel.controller.setCameraPreset("thorax"); viewModel.toggleCameraMenu() }
                            SmallPresetChip("Sıfırla") { viewModel.resetAllViewState(); viewModel.toggleCameraMenu() }
                        }
                        Text(
                            "Şeffaf Katman Opaklığı (%${(state.ghostOpacity * 100).toInt()})",
                            color = StudioTeal,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Slider(
                            value = state.ghostOpacity,
                            onValueChange = viewModel::setGhostOpacity,
                            valueRange = 0.08f..0.75f,
                            modifier = Modifier.width(210.dp),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = StudioTeal)
                        )
                    }
                }
            }

            // Loading Indicator Pill
            loadingMessage?.let { msg ->
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(14.dp),
                    color = StudioOverlayBg,
                    border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = StudioTeal
                        )
                        Text(msg, color = Color.White, fontSize = 13.sp)
                    }
                }
            }

            // Error State Banner with Retry Action
            errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE63B1414),
                    border = BorderStroke(1.dp, Color(0xFFEF4444))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("3B Model Yükleme Hatası", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(err, color = Color(0xFFFECACA), fontSize = 12.sp, textAlign = TextAlign.Center)
                        TextButton(onClick = { viewModel.controller.retryLoad() }) {
                            Text("Tekrar Dene", color = StudioTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bottom HUD: Selection Info Card OR Floating System Layer Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                selected3D?.let { picked ->
                    val detailId = viewModel.findMatchingDetailId(picked)
                    Selected3DStructureCard(
                        picked = picked,
                        fadeOthers = state.fadeOthers,
                        isIsolated = isolatedRawName == picked.rawName,
                        hasRichDetail = detailId != null,
                        onSpeak = { viewModel.speakLatin(picked.latinBase) },
                        onIsolate = { viewModel.controller.isolateSelected() },
                        onFade = viewModel::toggleFadeOthers,
                        onHide = { viewModel.controller.hideSelected() },
                        onReset = viewModel::resetAllViewState,
                        onSelectNeighbor = { nb -> viewModel.controller.focusStructure(nb.systemId, nb.rawName) },
                        onOpenDetail = { detailId?.let(onOpenDetail) },
                        onClose = { viewModel.controller.clearSelection() }
                    )
                } ?: FloatingAnatomicalLayerDock(
                    bodyGender = state.bodyGender,
                    activeSystems = state.activeSystems,
                    onToggleGender = viewModel::toggleGender,
                    onToggleLayer = viewModel::toggleSystem,
                    onPeel = viewModel::peelTopLayer,
                    onDress = viewModel::dressNextLayer
                )
            }
        }

        // Collapsible Atlas Browser Overlay
        if (state.viewMode == StudioViewMode.BROWSER) {
            AtlasBrowserOverlay(
                searchQuery = state.searchQuery,
                searchResults = state.searchResults,
                totalStructuresCount = state.full3DCatalog.size,
                onSearchChange = viewModel::updateSearch,
                onBack = { viewModel.setViewMode(StudioViewMode.VIEWER_3D) },
                onCardSelected = viewModel::openBrowserCard,
                onStructureSelected = viewModel::openCatalogStructure
            )
        }

        // CC BY-SA 4.0 / CC BY 4.0 Attribution Dialog
        if (state.showAttributionDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.setShowAttribution(false) },
                containerColor = Color(0xFF1A2026),
                titleContentColor = Color.White,
                textContentColor = Color(0xFFD5DFE6),
                title = { Text("3B Model Lisans ve Atıfları", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "• BodyParts3D © DBCLS — CC BY-SA 2.1 Japan",
                            fontSize = 12.sp
                        )
                        Text(
                            "• Z-Anatomy (Models of Human Anatomy) — CC BY-SA 4.0 (Terminologia Anatomica TA2)",
                            fontSize = 12.sp
                        )
                        Text(
                            "• Human Reference Atlas / HuBMAP Female Reference Organ Set — CC BY 4.0 (erkek iskelet kemikleriyle birleştirildiği için türev paket CC BY-SA 4.0)",
                            fontSize = 12.sp
                        )
                        Text(
                            "Not: CC BY-SA 4.0 (ShareAlike) nedeniyle bu 3B modellerin yeniden dağıtımı aynı lisans ve atıf şartlarına tabidir. Eğitim amaçlıdır; klinik tanı yerine geçmez.",
                            fontSize = 11.sp,
                            color = Color(0xFF9AA7B2)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.setShowAttribution(false) }) {
                        Text("Kapat", color = StudioTeal)
                    }
                }
            )
        }
    }
}

@Composable
private fun FloatingAnatomicalLayerDock(
    bodyGender: String,
    activeSystems: Set<String>,
    onToggleGender: () -> Unit,
    onToggleLayer: (String) -> Unit,
    onPeel: () -> Unit,
    onDress: () -> Unit
) {
    val layers = AtlasCatalog.layersForGender(bodyGender)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xC8111519),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
    ) {
        LazyRow(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "gender") {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (bodyGender == "female") Color(0xFFEC4899).copy(alpha = 0.22f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .clickable(onClick = onToggleGender),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (bodyGender == "male") Icons.Default.Male else Icons.Default.Female,
                        contentDescription = if (bodyGender == "male") "Erkek Model" else "Kadın Model",
                        tint = if (bodyGender == "female") Color(0xFFF472B6) else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            items(layers, key = { it.id }) { layer ->
                val active = layer.id in activeSystems
                Surface(
                    modifier = Modifier
                        .size(width = 48.dp, height = 50.dp)
                        .clickable { onToggleLayer(layer.id) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) layer.color.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f),
                    border = BorderStroke(
                        width = if (active) 1.4.dp else 0.7.dp,
                        color = if (active) layer.color.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            layerIconFor(layer.id),
                            contentDescription = layer.labelTr,
                            tint = if (active) layer.color else Color.White.copy(alpha = 0.34f),
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            shortLayerLabel(layer.id),
                            color = if (active) Color.White else Color.White.copy(alpha = 0.38f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }

            item(key = "step_controls") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 23.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable(onClick = onDress),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Sonraki Katmanı Aç", tint = StudioTeal, modifier = Modifier.size(15.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 23.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .clickable(onClick = onPeel),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Üst Katmanı Kapat", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) StudioTeal.copy(alpha = 0.28f) else Color(0x8812161A))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = desc,
            tint = if (active) StudioTeal else Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun SmallPresetChip(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun Selected3DStructureCard(
    picked: Picked3DStructure,
    fadeOthers: Boolean,
    isIsolated: Boolean,
    hasRichDetail: Boolean,
    onSpeak: () -> Unit,
    onIsolate: () -> Unit,
    onFade: () -> Unit,
    onHide: () -> Unit,
    onReset: () -> Unit,
    onSelectNeighbor: (Nearby3DStructure) -> Unit,
    onOpenDetail: () -> Unit,
    onClose: () -> Unit
) {
    var expandedExtra by remember(picked.rawName) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item { SelectionActionTile(Icons.Default.VisibilityOff, "Gizle", false, onHide) }
            item { SelectionActionTile(Icons.Default.CenterFocusStrong, "İzole Et", isIsolated, onIsolate) }
            item { SelectionActionTile(Icons.Default.Opacity, "Şeffaf Yap", fadeOthers, onFade) }
            item { SelectionActionTile(Icons.Default.Refresh, "Sıfırla", false, onReset) }
            if (hasRichDetail) {
                item { SelectionActionTile(Icons.Default.Info, "Detay", false, onOpenDetail) }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = StudioOverlayBg,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedExtra = !expandedExtra },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Seçimi Kapat", tint = Color(0xFF9AA7B2), modifier = Modifier.size(18.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            picked.englishName + if (picked.side.isNotBlank()) " (${picked.side})" else "",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            picked.latinName,
                            color = Color(0xFFFFD15C),
                            fontStyle = FontStyle.Italic,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onSpeak, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Latince Seslendir", tint = StudioTeal)
                    }
                }

                if (expandedExtra && (picked.definition.isNotBlank() || picked.neighbors.isNotEmpty())) {
                    if (picked.definition.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            picked.definition,
                            color = Color(0xFFD5DFE6),
                            fontSize = 12.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (picked.neighbors.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            item {
                                Text(
                                    "İlişkili:",
                                    color = Color(0xFF9AA7B2),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 5.dp, end = 2.dp)
                                )
                            }
                            items(picked.neighbors) { nb ->
                                SmallPresetChip(nb.latinName) { onSelectNeighbor(nb) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionActionTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (active) StudioTeal.copy(alpha = 0.25f) else Color(0xC812161A),
        border = BorderStroke(1.dp, if (active) StudioTeal else Color.White.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) StudioTeal else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                color = if (active) StudioTeal else Color(0xFFD5DFE6),
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AtlasBrowserOverlay(
    searchQuery: String,
    searchResults: List<MeshCatalogItem>,
    totalStructuresCount: Int,
    onSearchChange: (String) -> Unit,
    onBack: () -> Unit,
    onCardSelected: (AtlasBrowserCard) -> Unit,
    onStructureSelected: (MeshCatalogItem) -> Unit
) {
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF15191D))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.clickable(onClick = onBack),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF232B31)
            ) {
                Text(
                    "Geri",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "Ana Sayfa  >  Anatomi Atlası",
                color = Color(0xFF9AA7B2),
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(8.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF1E252B)
        ) {
            Text(
                "ATLAS OF ANATOMY • $totalStructuresCount 3B YAPI",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("3B yapı ara (Femur, Deltoideus, Aorta, Vagus…)", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Ara") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Temizle")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(Modifier.height(8.dp))

        if (searchQuery.trim().length >= 2) {
            Text(
                "Bulunan 3B yapılar (${searchResults.size})",
                color = StudioTeal,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(searchResults) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStructureSelected(item) },
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = StudioCardBg)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    item.latinName + if (item.side.isNotBlank()) " (${item.side})" else "",
                                    color = Color(0xFFFFD15C),
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    item.englishName,
                                    color = Color(0xFF9AA7B2),
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                item.systemId.uppercase(),
                                color = StudioTeal,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(AtlasCatalog.browserSections, key = { it.id }) { section ->
                    val expanded = expandedMap[section.id] ?: true
                    Column {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedMap[section.id] = !expanded },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1F262C)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(section.accentColor)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        section.titleLatin,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    )
                                    Text(
                                        section.titleTr,
                                        color = Color(0xFF9AA7B2),
                                        fontSize = 11.sp
                                    )
                                }
                                Icon(
                                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expanded) "Daralt" else "Genişlet",
                                    tint = Color(0xFF9AA7B2)
                                )
                            }
                        }

                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            section.cards.chunked(2).forEach { rowCards ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowCards.forEach { card ->
                                        BrowserGridCard(
                                            card = card,
                                            onClick = { onCardSelected(card) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowCards.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserGridCard(
    card: AtlasBrowserCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(112.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = StudioCardBg),
        border = BorderStroke(1.dp, card.accentHex.copy(alpha = 0.28f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(card.accentHex.copy(alpha = 0.22f), Color(0xFF1A2126))
                    )
                )
        ) {
            Icon(
                Icons.Default.ViewInAr,
                contentDescription = null,
                tint = card.accentHex.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(24.dp)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.44f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    card.titleLatin,
                    color = Color.White,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    card.titleTr,
                    color = Color(0xFFB7C5D0),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
