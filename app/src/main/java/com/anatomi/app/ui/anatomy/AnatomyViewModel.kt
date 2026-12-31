package com.anatomi.app.ui.anatomy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anatomi.app.core.LatinTtsManager
import com.anatomi.app.data.local.Full3DCatalogLoader
import com.anatomi.app.data.local.MeshCatalogItem
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import com.anatomi.app.data.repository.AnatomyRepository
import com.anatomi.app.domain.DissectionCommandStack
import com.anatomi.app.engine.LocalAssetProvider
import com.anatomi.app.engine.ModelAssetProvider
import com.anatomi.app.ui.detail.AnatomicalAttachmentData
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

@HiltViewModel
class AnatomyViewModel @Inject constructor(
    private val repository: AnatomyRepository,
    private val fullCatalogLoader: Full3DCatalogLoader,
    val metadataResolver: AnatomyMetadataResolver,
    private val localAssetProvider: LocalAssetProvider,
    private val ttsManager: LatinTtsManager
) : ViewModel() {

    val assetProvider: ModelAssetProvider = localAssetProvider

    private val json = Json { ignoreUnknownKeys = true }
    private val commandStack = DissectionCommandStack()
    private var fullCatalogCache: List<MeshCatalogItem> = emptyList()
    private var searchJob: Job? = null

    private val _uiState = MutableStateFlow(AnatomyUiState())
    val uiState: StateFlow<AnatomyUiState> = _uiState.asStateFlow()

    // Non-recomposition high-frequency callbacks attached by Anatomy3DViewport
    var onCameraPresetRequested: ((CameraPreset) -> Unit)? = null
    var onCameraResetRequested: (() -> Unit)? = null
    var onCameraZoomRequested: ((Float) -> Unit)? = null
    var onFocusRawMeshRequested: ((String) -> Unit)? = null
    var onCaptureSnapshotRequested: (((String?) -> Unit) -> Unit)? = null
    var onExportCameraCsv: (() -> String)? = null
    var onRestoreCameraCsv: ((String) -> Unit)? = null

    init {
        viewModelScope.launch {
            repository.initializeDatabase()
            metadataResolver.ensureLoaded()
            fullCatalogCache = fullCatalogLoader.loadAllStructures()
        }
        viewModelScope.launch {
            repository.observeJointNodes().collect { nodes ->
                val joints = nodes.mapNotNull { n ->
                    runCatching { json.decodeFromString<JointPivotConfigDto>(n.jointPivotConfigJson) }.getOrNull()
                }
                _uiState.update { it.copy(availableJoints = joints.toPersistentList()) }
            }
        }
        viewModelScope.launch {
            repository.observeSceneBookmarks().collect { list ->
                _uiState.update { it.copy(bookmarks = list.toPersistentList()) }
            }
        }
    }

    fun toggleGender() {
        _uiState.update { st ->
            val next = if (st.gender == BodyGender.MALE) BodyGender.FEMALE else BodyGender.MALE
            st.copy(
                gender = next,
                activeSystemIds = st.activeSystemIds.ifEmpty { setOf("skeleton") }.toPersistentSet(),
                selectedParts = persistentListOf(),
                activeJointConfig = null
            )
        }
    }

    fun toggleSystem(systemId: String) {
        _uiState.update { st ->
            if (systemId == "integumentary_contour" && st.gender == BodyGender.MALE && systemId !in st.activeSystemIds) {
                showNotice("Deri katmanı yalnızca Kadın modelinde mevcut")
                return@update st
            }
            val current = st.activeSystemIds
            val next = if (systemId in current) {
                if (current.size <= 1) return@update st
                (current - systemId).toPersistentSet()
            } else {
                (current + systemId).toPersistentSet()
            }
            st.copy(activeSystemIds = next)
        }
    }

    fun setRegionFilter(regionId: String?) {
        _uiState.update { it.copy(activeRegionId = if (it.activeRegionId == regionId) null else regionId) }
    }

    fun setDepthLayerLevel(level: Int) {
        _uiState.update { it.copy(depthLayerLevel = level.coerceIn(1, 3)) }
    }

    fun setQualityProfile(profile: RenderQualityProfile) {
        _uiState.update { it.copy(qualityProfile = profile) }
    }

    fun setBackgroundTheme(theme: StudioBackgroundTheme) {
        _uiState.update { it.copy(backgroundTheme = theme) }
    }

    fun toggleOrthographic() {
        _uiState.update { it.copy(isOrthographic = !it.isOrthographic) }
    }

    fun toggleMultiSelect() {
        _uiState.update { it.copy(multiSelectMode = !it.multiSelectMode) }
    }

    fun togglePins() {
        _uiState.update { it.copy(showPins = !it.showPins) }
    }

    fun toggleBoneAttachments() {
        _uiState.update { it.copy(showBoneAttachments = !it.showBoneAttachments, showPins = !it.showBoneAttachments || it.showPins) }
    }

    fun setClipAxis(axis: ClippingAxis) {
        _uiState.update {
            it.copy(
                clipAxis = axis,
                showRadiologyPip = axis != ClippingAxis.NONE && it.showRadiologyPip
            )
        }
    }

    fun toggleClipInverted() {
        _uiState.update { it.copy(clipInverted = !it.clipInverted) }
    }

    fun toggleRadiologyPip() {
        _uiState.update { it.copy(showRadiologyPip = !it.showRadiologyPip) }
    }

    fun selectJoint(config: JointPivotConfigDto?) {
        _uiState.update {
            it.copy(
                activeJointConfig = config,
                kinesiologyPlaying = config != null,
                showKinesiologyPanel = config != null
            )
        }
    }

    fun toggleKinesiologyPlaying() {
        _uiState.update { it.copy(kinesiologyPlaying = !it.kinesiologyPlaying) }
    }

    fun toggleKinesiologyLoop() {
        _uiState.update { it.copy(kinesiologyLoop = !it.kinesiologyLoop) }
    }

    fun setKinesiologySpeed(speed: Float) {
        _uiState.update { it.copy(kinesiologySpeed = speed.coerceIn(0.25f, 2.0f)) }
    }

    fun toggleKinesiologyXRayMuscles() {
        _uiState.update { it.copy(kinesiologyXRayMuscles = !it.kinesiologyXRayMuscles) }
    }

    fun toggleAnnotationMode() {
        _uiState.update { it.copy(annotationMode = !it.annotationMode) }
    }

    fun setAnnotationTool(tool: AnnotationTool) {
        _uiState.update { it.copy(annotationTool = tool) }
    }

    fun setAnnotationColor(colorHex: Long) {
        _uiState.update { it.copy(annotationColorHex = colorHex) }
    }

    fun setAnnotationStrokeWidth(width: Float) {
        _uiState.update { it.copy(annotationStrokeWidth = width.coerceIn(2f, 18f)) }
    }

    fun setShowLayersDrawer(show: Boolean) = _uiState.update { it.copy(showLayersDrawer = show) }
    fun setShowKinesiologyPanel(show: Boolean) = _uiState.update { it.copy(showKinesiologyPanel = show) }
    fun setShowClippingPanel(show: Boolean) = _uiState.update { it.copy(showClippingPanel = show) }
    fun setShowBookmarksSheet(show: Boolean) = _uiState.update { it.copy(showBookmarksSheet = show) }
    fun setShowSettingsDialog(show: Boolean) = _uiState.update { it.copy(showSettingsDialog = show) }

    fun setLoadingState(msg: String?) = _uiState.update { it.copy(loadingMessage = msg) }
    fun setErrorState(msg: String?) = _uiState.update { it.copy(errorMessage = msg) }
    fun showNotice(msg: String) {
        _uiState.update { it.copy(statusNotice = msg) }
        viewModelScope.launch {
            delay(2600)
            _uiState.update { if (it.statusNotice == msg) it.copy(statusNotice = null) else it }
        }
    }

    fun onMeshPicked(rawMeshName: String, legacySystemId: String, modernSystemId: String) {
        viewModelScope.launch {
            val roomNode = repository.findNodeByRawMesh(rawMeshName)
            val part = if (roomNode != null) {
                roomNode.toSelectedPart()
            } else {
                val resolved = metadataResolver.resolvePicked(legacySystemId, rawMeshName)
                val normId = rawMeshName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                val attachment = AnatomicalAttachmentData.forStructure(normId)
                    ?: AnatomicalAttachmentData.forStructure(resolved.latinBase.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'))
                SelectedAnatomyPart(
                    rawMeshName = rawMeshName,
                    nodeId = normId,
                    latinName = resolved.latinName,
                    turkishName = resolved.englishName,
                    englishName = resolved.englishName,
                    side = resolved.side,
                    systemId = modernSystemId,
                    regionId = resolved.regionSectionId,
                    hierarchyPath = "${resolved.systemTr} > ${resolved.regionLabel} > ${resolved.latinName}",
                    structureType = modernSystemId,
                    description = resolved.definition,
                    origin = attachment?.origo.orEmpty(),
                    insertion = attachment?.insertio.orEmpty(),
                    innervation = "",
                    bloodSupply = "",
                    action = attachment?.function.orEmpty(),
                    clinicalNotes = attachment?.bonyMarkings.orEmpty()
                )
            }
            _uiState.update { st ->
                val nextSelected = if (st.multiSelectMode) {
                    val exists = st.selectedParts.any { it.rawMeshName == part.rawMeshName }
                    if (exists) st.selectedParts.filterNot { it.rawMeshName == part.rawMeshName }
                    else st.selectedParts + part
                } else {
                    listOf(part)
                }
                st.copy(selectedParts = nextSelected.toPersistentList())
            }
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedParts = persistentListOf()) }
    }

    fun hideSelected() {
        val names = _uiState.value.selectedParts.map { it.rawMeshName }
        if (names.isEmpty()) return
        applyDissectionSnapshot(commandStack.hide(names))
        _uiState.update { it.copy(selectedParts = persistentListOf()) }
    }

    fun fadeSelected() {
        val names = _uiState.value.selectedParts.map { it.rawMeshName }
        if (names.isEmpty()) return
        applyDissectionSnapshot(commandStack.toggleFade(names))
    }

    fun toggleFadeOthers() {
        applyDissectionSnapshot(commandStack.toggleFadeOthers())
    }

    fun isolateSelected() {
        val primary = _uiState.value.selectedParts.firstOrNull() ?: return
        applyDissectionSnapshot(commandStack.toggleIsolate(primary.rawMeshName))
    }

    fun showRelatedStructures() {
        val primary = _uiState.value.selectedParts.firstOrNull() ?: return
        if (primary.relatedNodeIds.isEmpty()) {
            showNotice("Bu yapı için ilişkili düğüm kaydı bulunamadı")
            return
        }
        viewModelScope.launch {
            val related = repository.findNodesByIds(primary.relatedNodeIds)
            val neededSystems = related.map { it.systemId }.toSet()
            _uiState.update { st ->
                st.copy(
                    activeSystemIds = (st.activeSystemIds + neededSystems).toPersistentSet(),
                    selectedParts = (listOf(primary) + related.map { it.toSelectedPart() })
                        .distinctBy { it.rawMeshName }
                        .toPersistentList()
                )
            }
            showNotice("${related.size} ilişkili yapı açıldı")
        }
    }

    fun undoDissection() = applyDissectionSnapshot(commandStack.undo())
    fun redoDissection() = applyDissectionSnapshot(commandStack.redo())

    fun resetScene() {
        applyDissectionSnapshot(commandStack.reset())
        _uiState.update {
            it.copy(
                selectedParts = persistentListOf(),
                activeRegionId = null,
                depthLayerLevel = 3,
                clipAxis = ClippingAxis.NONE,
                showRadiologyPip = false,
                activeJointConfig = null,
                kinesiologyPlaying = false,
                kinesiologyXRayMuscles = false
            )
        }
        onCameraResetRequested?.invoke()
    }

    private fun applyDissectionSnapshot(snap: com.anatomi.app.domain.DissectionSnapshot) {
        _uiState.update {
            it.copy(
                hiddenMeshNames = snap.hiddenMeshNames,
                fadedMeshNames = snap.fadedMeshNames,
                isolatedMeshName = snap.isolatedMeshName,
                fadeOthers = snap.fadeOthers,
                canUndo = commandStack.canUndo,
                canRedo = commandStack.canRedo
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(searchResults = persistentListOf()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(40)
            val ftsHits = repository.searchAnatomyNodesFts(query).map { n ->
                SearchResultItem(
                    rawMeshName = n.rawMeshName,
                    nodeId = n.nodeId,
                    latinName = n.latinName,
                    turkishName = n.turkishName,
                    englishName = n.englishName,
                    systemId = n.systemId
                )
            }
            val qLower = query.trim().lowercase()
            val catalogHits = fullCatalogCache.asSequence()
                .filter {
                    it.latinName.lowercase().contains(qLower) ||
                        it.englishName.lowercase().contains(qLower)
                }
                .take(20)
                .map { item ->
                    SearchResultItem(
                        rawMeshName = item.rawName,
                        nodeId = item.rawName.lowercase().replace(" ", "_"),
                        latinName = item.latinName,
                        turkishName = item.englishName,
                        englishName = item.englishName,
                        systemId = AnatomyCatalog12.legacySystemToModern(item.systemId)
                    )
                }
                .toList()

            val merged = (ftsHits + catalogHits).distinctBy { it.rawMeshName }.take(25)
            _uiState.update { it.copy(searchResults = merged.toPersistentList()) }
        }
    }

    fun openSearchResult(item: SearchResultItem) {
        val layer = AnatomyCatalog12.byId(item.systemId)
        _uiState.update { st ->
            st.copy(
                activeSystemIds = (st.activeSystemIds + item.systemId).toPersistentSet(),
                searchQuery = "",
                searchResults = persistentListOf()
            )
        }
        onMeshPicked(item.rawMeshName, layer.legacyGlbSystem, item.systemId)
        onFocusRawMeshRequested?.invoke(item.rawMeshName)
    }

    fun saveCurrentBookmark(title: String) {
        val st = _uiState.value
        val camCsv = onExportCameraCsv?.invoke().orEmpty()
        onCaptureSnapshotRequested?.invoke { thumbPath ->
            viewModelScope.launch {
                repository.saveSceneBookmark(
                    SavedBookmarkEntity(
                        title = title.ifBlank { "Sahne Yer İmi" },
                        createdAtMs = System.currentTimeMillis(),
                        gender = st.gender.key,
                        activeSystemsCsv = st.activeSystemIds.joinToString(","),
                        hiddenNodesCsv = st.hiddenMeshNames.joinToString("|"),
                        fadedNodesCsv = st.fadedMeshNames.joinToString("|"),
                        selectedNodesCsv = st.selectedParts.joinToString("|") { it.rawMeshName },
                        clipAxis = st.clipAxis.name,
                        clipValue = 0.5f,
                        clipInverted = st.clipInverted,
                        cameraMatrixCsv = camCsv,
                        thumbnailPath = thumbPath.orEmpty()
                    )
                )
                showNotice("Sahne yer imi kaydedildi")
            }
        } ?: viewModelScope.launch {
            repository.saveSceneBookmark(
                SavedBookmarkEntity(
                    title = title.ifBlank { "Sahne Yer İmi" },
                    createdAtMs = System.currentTimeMillis(),
                    gender = st.gender.key,
                    activeSystemsCsv = st.activeSystemIds.joinToString(","),
                    hiddenNodesCsv = st.hiddenMeshNames.joinToString("|"),
                    fadedNodesCsv = st.fadedMeshNames.joinToString("|"),
                    selectedNodesCsv = st.selectedParts.joinToString("|") { it.rawMeshName },
                    clipAxis = st.clipAxis.name,
                    clipValue = 0.5f,
                    clipInverted = st.clipInverted,
                    cameraMatrixCsv = camCsv,
                    thumbnailPath = ""
                )
            )
            showNotice("Sahne yer imi kaydedildi")
        }
    }

    fun restoreBookmark(bm: SavedBookmarkEntity) {
        val systems = bm.activeSystemsCsv.split(",").filter { it.isNotBlank() }.ifEmpty { listOf("skeleton") }.toPersistentSet()
        val hidden = bm.hiddenNodesCsv.split("|").filter { it.isNotBlank() }.toPersistentSet()
        val faded = bm.fadedNodesCsv.split("|").filter { it.isNotBlank() }.toPersistentSet()
        val axis = runCatching { ClippingAxis.valueOf(bm.clipAxis) }.getOrDefault(ClippingAxis.NONE)
        val snap = commandStack.push(
            com.anatomi.app.domain.DissectionSnapshot(
                hiddenMeshNames = hidden,
                fadedMeshNames = faded
            )
        )
        applyDissectionSnapshot(snap)
        _uiState.update {
            it.copy(
                gender = if (bm.gender == "female") BodyGender.FEMALE else BodyGender.MALE,
                activeSystemIds = systems,
                clipAxis = axis,
                clipInverted = bm.clipInverted,
                showBookmarksSheet = false
            )
        }
        onRestoreCameraCsv?.invoke(bm.cameraMatrixCsv)
        showNotice("Yer imi yüklendi: ${bm.title}")
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repository.deleteSceneBookmark(id) }
    }

    fun speakText(text: String) {
        ttsManager.speak(text)
    }

    private fun AnatomyNodeEntity.toSelectedPart(): SelectedAnatomyPart {
        val rel = runCatching { json.decodeFromString<List<String>>(relatedNodeIdsJson) }.getOrDefault(emptyList())
        val pins = runCatching { json.decodeFromString<List<LandmarkPinDto>>(landmarkPinsJson) }.getOrDefault(emptyList())
        return SelectedAnatomyPart(
            rawMeshName = rawMeshName,
            nodeId = nodeId,
            latinName = latinName,
            turkishName = turkishName,
            englishName = englishName,
            side = side,
            systemId = systemId,
            regionId = regionId,
            hierarchyPath = hierarchyPath,
            structureType = structureType,
            description = description,
            origin = origin,
            insertion = insertion,
            innervation = innervation,
            bloodSupply = bloodSupply,
            action = action,
            clinicalNotes = clinicalNotes,
            relatedNodeIds = rel.toPersistentList(),
            landmarkPins = pins.toPersistentList()
        )
    }
}
