package com.anatomi.app.ui.viewer3d

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Skybox
import com.google.android.filament.gltfio.MaterialProvider
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.Scene
import io.github.sceneview.environment.Environment
import io.github.sceneview.math.Position
import io.github.sceneview.math.Scale
import io.github.sceneview.node.LightNode
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberCameraManipulator
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironment
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.max

data class SceneCameraCommand(
    val id: Long = System.nanoTime(),
    val preset: String? = null,
    val zoomFactor: Float? = null,
    val reset: Boolean = false
)

data class SceneFocusCommand(
    val id: Long = System.nanoTime(),
    val systemId: String,
    val query: String,
    val keywordRegex: String? = null,
    val cameraPreset: String? = null
)

class AnatomySceneController {
    private val _selectedStructure = MutableStateFlow<Picked3DStructure?>(null)
    val selectedStructure: StateFlow<Picked3DStructure?> = _selectedStructure

    private val _loadingMessage = MutableStateFlow<String?>(null)
    val loadingMessage: StateFlow<String?> = _loadingMessage

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _loadedMeshCount = MutableStateFlow(0)
    val loadedMeshCount: StateFlow<Int> = _loadedMeshCount

    private val _hiddenRawNames = MutableStateFlow<Set<String>>(emptySet())
    val hiddenRawNames: StateFlow<Set<String>> = _hiddenRawNames

    private val _isolatedRawName = MutableStateFlow<String?>(null)
    val isolatedRawName: StateFlow<String?> = _isolatedRawName

    private val _cameraCommand = MutableStateFlow<SceneCameraCommand?>(null)
    val cameraCommand: StateFlow<SceneCameraCommand?> = _cameraCommand

    private val _focusCommand = MutableStateFlow<SceneFocusCommand?>(null)
    val focusCommand: StateFlow<SceneFocusCommand?> = _focusCommand

    private val _retryTick = MutableStateFlow(0)
    val retryTick: StateFlow<Int> = _retryTick

    private val undoStack = ArrayDeque<Set<String>>()
    private val redoStack = ArrayDeque<Set<String>>()

    internal fun setLoading(msg: String?) {
        _loadingMessage.value = msg
    }

    internal fun setError(msg: String?) {
        _errorMessage.value = msg
    }

    internal fun updateLoadedMeshCount(count: Int) {
        _loadedMeshCount.value = count
    }

    internal fun onStructurePicked(picked: Picked3DStructure?) {
        _selectedStructure.value = picked
    }

    fun clearSelection() {
        _selectedStructure.value = null
    }

    fun hideSelected() {
        val sel = _selectedStructure.value ?: return
        undoStack.addLast(_hiddenRawNames.value)
        redoStack.clear()
        _hiddenRawNames.value = _hiddenRawNames.value + sel.rawName
        if (_isolatedRawName.value == sel.rawName) _isolatedRawName.value = null
        _selectedStructure.value = null
    }

    fun isolateSelected() {
        val sel = _selectedStructure.value ?: return
        _isolatedRawName.value = if (_isolatedRawName.value == sel.rawName) null else sel.rawName
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_hiddenRawNames.value)
        _hiddenRawNames.value = undoStack.removeLast()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_hiddenRawNames.value)
        _hiddenRawNames.value = redoStack.removeLast()
    }

    fun resetScene() {
        undoStack.clear()
        redoStack.clear()
        _hiddenRawNames.value = emptySet()
        _isolatedRawName.value = null
        _selectedStructure.value = null
        _cameraCommand.value = SceneCameraCommand(reset = true, preset = "front")
    }

    fun setCameraPreset(preset: String) {
        _cameraCommand.value = SceneCameraCommand(preset = preset)
    }

    fun zoomIn() {
        _cameraCommand.value = SceneCameraCommand(zoomFactor = 0.78f)
    }

    fun zoomOut() {
        _cameraCommand.value = SceneCameraCommand(zoomFactor = 1.28f)
    }

    fun focusStructure(systemId: String, query: String) {
        _focusCommand.value = SceneFocusCommand(systemId = systemId, query = query)
    }

    fun openAtlasRegion(systemId: String, keywordRegex: String, preset: String) {
        _focusCommand.value = SceneFocusCommand(
            systemId = systemId,
            query = "",
            keywordRegex = keywordRegex,
            cameraPreset = preset
        )
    }

    fun retryLoad() {
        _errorMessage.value = null
        _retryTick.value += 1
    }

    internal fun consumeCameraCommand() {
        _cameraCommand.value = null
    }

    internal fun consumeFocusCommand() {
        _focusCommand.value = null
    }
}

private data class GenderTransform(
    val scale: Float,
    val offset: Float3
)

private data class PartRecord(
    val entity: Int,
    val rawName: String,
    val gender: String,
    val systemId: String,
    val subLayer: String,
    val renderableNode: ModelNode.RenderableNode,
    val baseMaterial: MaterialInstance
)

private data class LoadedSystemBundle(
    val gender: String,
    val systemId: String,
    val modelNode: ModelNode,
    val parts: List<PartRecord>
)

private const val TARGET_BODY_HEIGHT = 2.35f
private val HOME_CAMERA_POS = Position(0f, 0.12f, 3.65f)
private val HOME_TARGET_POS = Position(0f, 0.0f, 0f)

@Composable
fun AnatomySceneView(
    controller: AnatomySceneController,
    metadataResolver: AnatomyMetadataResolver,
    bodyGender: String,
    activeLayers: Set<String>,
    fadeOthers: Boolean,
    ghostOpacity: Float,
    modifier: Modifier = Modifier
) {
    val engine = rememberEngine()
    val view = rememberView(engine)
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val childNodes = rememberNodes()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val cameraNode = rememberCameraNode(engine) {
        position = HOME_CAMERA_POS
        lookAt(HOME_TARGET_POS)
    }

    val cameraManipulator = rememberCameraManipulator(
        orbitHomePosition = HOME_CAMERA_POS,
        targetPosition = HOME_TARGET_POS
    )

    // Studio IndirectLight (3-band spherical harmonics) + dark charcoal studio Skybox
    val environment = rememberEnvironment(environmentLoader) {
        val shBands = floatArrayOf(
            0.34f, 0.36f, 0.39f,
            0.04f, 0.05f, 0.06f,
            0.16f, 0.17f, 0.19f,
            0.02f, 0.02f, 0.03f,
            0.01f, 0.01f, 0.01f,
            0.03f, 0.03f, 0.04f,
            -0.02f, -0.02f, -0.01f,
            0.02f, 0.02f, 0.02f,
            0.03f, 0.02f, 0.02f
        )
        val indirectLight = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(28_000f)
            .build(engine)
        val skybox = Skybox.Builder()
            .color(0.022f, 0.028f, 0.034f, 1.0f)
            .build(engine)
        Environment(indirectLight = indirectLight, skybox = skybox)
    }

    // Key directional studio light
    val mainLightNode = rememberMainLightNode(engine) {
        intensity = 95_000f
        position = Position(2.2f, 3.6f, 4.2f)
        lookAt(HOME_TARGET_POS)
    }

    // Cool rim & warm fill lights for anatomical depth
    val rimLightNode = remember(engine) {
        LightNode(engine, LightManager.Type.DIRECTIONAL) {
            color(0.72f, 0.85f, 1.0f)
            intensity(45_000f)
            direction(0.6f, -0.4f, 0.7f)
        }
    }
    val fillLightNode = remember(engine) {
        LightNode(engine, LightManager.Type.DIRECTIONAL) {
            color(1.0f, 0.92f, 0.84f)
            intensity(30_000f)
            direction(0.8f, -0.2f, -0.6f)
        }
    }

    // Material pools managed strictly on Filament lifecycle (never mutating shared glTF materials)
    // Uses Filament gltfio Ubershader so KHR_mesh_quantization & EXT_meshopt_compression render cleanly!
    val tissueMaterialPool = remember(materialLoader) { HashMap<String, MaterialInstance>() }
    val highlightMaterial = remember(materialLoader) {
        val key = MaterialProvider.MaterialKey().apply {
            doubleSided = true
            unlit = false
        }
        materialLoader.createUbershaderInstance(key)?.apply {
            setParameter("baseColorFactor", 1.0f, 0.82f, 0.36f, 1.0f)
            setParameter("emissiveFactor", 0.42f, 0.28f, 0.0f)
            setParameter("roughnessFactor", 0.30f)
            setParameter("metallicFactor", 0.12f)
        } ?: materialLoader.createColorInstance(Color(0xFFFFD15C), 0.12f, 0.30f, 0.5f)
    }
    var ghostMaterial by remember(materialLoader) {
        val key = MaterialProvider.MaterialKey().apply {
            doubleSided = true
            alphaMode = 2 // BLEND
        }
        mutableStateOf(
            materialLoader.createUbershaderInstance(key)?.apply {
                setParameter("baseColorFactor", 0.55f, 0.62f, 0.68f, ghostOpacity.coerceIn(0.08f, 0.8f))
                setParameter("roughnessFactor", 0.72f)
                setParameter("metallicFactor", 0.0f)
            } ?: materialLoader.createColorInstance(
                Color(0.55f, 0.62f, 0.68f, ghostOpacity.coerceIn(0.08f, 0.8f)),
                0.0f,
                0.72f,
                0.2f
            )
        )
    }

    // Update ghost material safely when opacity slider changes
    LaunchedEffect(ghostOpacity) {
        runCatching {
            ghostMaterial.setParameter("baseColorFactor", 0.55f, 0.62f, 0.68f, ghostOpacity.coerceIn(0.08f, 0.8f))
        }
    }

    // Loaded systems keyed by "$gender:$glbSystemId"
    val loadedBundles = remember { mutableStateMapOf<String, LoadedSystemBundle>() }
    val entityToPart = remember { HashMap<Int, PartRecord>(4096) }
    val genderTransforms = remember { HashMap<String, GenderTransform>() }
    var sceneRevision by remember { mutableStateOf(0) }

    val selectedStructure by controller.selectedStructure.collectAsStateWithLifecycle()
    val hiddenRawNames by controller.hiddenRawNames.collectAsStateWithLifecycle()
    val isolatedRawName by controller.isolatedRawName.collectAsStateWithLifecycle()
    val cameraCommand by controller.cameraCommand.collectAsStateWithLifecycle()
    val focusCommand by controller.focusCommand.collectAsStateWithLifecycle()
    val retryTick by controller.retryTick.collectAsStateWithLifecycle()

    // Ensure rim & fill lights are attached once
    LaunchedEffect(Unit) {
        if (rimLightNode !in childNodes) childNodes.add(rimLightNode)
        if (fillLightNode !in childNodes) childNodes.add(fillLightNode)
        metadataResolver.ensureLoaded()
    }

    fun getOrCreateTissueMaterial(spec: TissueMaterialSpec): MaterialInstance {
        val isTranslucent = spec.color.alpha < 0.99f
        val key = "${spec.color.value}_${spec.roughness}_${spec.metallic}_$isTranslucent"
        return tissueMaterialPool.getOrPut(key) {
            val matKey = MaterialProvider.MaterialKey().apply {
                doubleSided = true
                alphaMode = if (isTranslucent) 2 else 0 // 2 = BLEND, 0 = OPAQUE
            }
            materialLoader.createUbershaderInstance(matKey)?.apply {
                setParameter(
                    "baseColorFactor",
                    spec.color.red,
                    spec.color.green,
                    spec.color.blue,
                    spec.color.alpha
                )
                setParameter("roughnessFactor", spec.roughness)
                setParameter("metallicFactor", spec.metallic)
            } ?: materialLoader.createColorInstance(spec.color, spec.metallic, spec.roughness, spec.reflectance)
        }
    }

    suspend fun ensureSystemLoaded(gender: String, glbSystemId: String): LoadedSystemBundle? {
        val key = "$gender:$glbSystemId"
        loadedBundles[key]?.let { return it }

        // Always normalize gender coordinates against iskelet first so all systems align accurately
        if (glbSystemId != "iskelet" && !genderTransforms.containsKey(gender)) {
            ensureSystemLoaded(gender, "iskelet")
        }

        val assetPath = "models/$gender/$glbSystemId.glb"
        controller.setLoading("$glbSystemId yükleniyor…")
        return try {
            val instance = modelLoader.loadModelInstance(assetPath)
                ?: throw IllegalStateException("GLB yüklenemedi: $assetPath")

            val modelNode = ModelNode(
                modelInstance = instance,
                autoAnimate = false,
                scaleToUnits = null,
                centerOrigin = null
            )

            val transform = genderTransforms.getOrPut(gender) {
                val size = modelNode.size
                val center = modelNode.center
                val maxDim = max(size.x, max(size.y, size.z)).coerceAtLeast(0.001f)
                // KHR_mesh_quantization reports raw INT16 bounding box extents (>100) in gltfio;
                // use verified real-world body dimensions (male: 1.70m Y[0..1.70], female: 1.60m Y[-0.80..0.80])
                val (scale, offset) = if (maxDim > 50f) {
                    if (gender == "female") {
                        1.45f to Float3(0f, 0f, 0f)
                    } else {
                        1.38f to Float3(0f, -0.85f * 1.38f, 0f)
                    }
                } else {
                    val s = TARGET_BODY_HEIGHT / maxDim
                    s to Float3(-center.x * s, -center.y * s, -center.z * s)
                }
                Log.i(
                    "AnatomyScene",
                    "Loaded $assetPath renderables=${modelNode.renderableNodes.size} rawSize=$size center=$center -> scale=$scale offset=$offset"
                )
                GenderTransform(scale = scale, offset = offset)
            }

            modelNode.scale = Scale(transform.scale)
            modelNode.position = Position(transform.offset.x, transform.offset.y, transform.offset.z)
            modelNode.isShadowCaster = false
            modelNode.isShadowReceiver = false

            val parts = ArrayList<PartRecord>(modelNode.renderableNodes.size)
            for (rNode in modelNode.renderableNodes) {
                val rawName = rNode.name?.takeIf { it.isNotBlank() } ?: "Structure_${rNode.entity}"
                val subLayer = AnatomyMetadataResolver.classifySubLayer(glbSystemId, rawName)
                val spec = AnatomyMetadataResolver.resolveTissueMaterial(glbSystemId, subLayer, rawName)
                val baseMat = getOrCreateTissueMaterial(spec)
                rNode.setMaterialInstances(baseMat)
                val record = PartRecord(
                    entity = rNode.entity,
                    rawName = rawName,
                    gender = gender,
                    systemId = glbSystemId,
                    subLayer = subLayer,
                    renderableNode = rNode,
                    baseMaterial = baseMat
                )
                parts.add(record)
                entityToPart[rNode.entity] = record
            }

            val bundle = LoadedSystemBundle(
                gender = gender,
                systemId = glbSystemId,
                modelNode = modelNode,
                parts = parts
            )
            loadedBundles[key] = bundle
            childNodes.add(modelNode)
            controller.setError(null)
            controller.updateLoadedMeshCount(loadedBundles.values.sumOf { it.parts.size })
            sceneRevision++
            bundle
        } catch (t: Throwable) {
            controller.setError("3B model yüklenemedi ($assetPath): ${t.localizedMessage ?: "Bilinmeyen hata"}")
            null
        } finally {
            controller.setLoading(null)
        }
    }

    // Lazy-load only required GLB files for current gender & active layers
    LaunchedEffect(bodyGender, activeLayers, retryTick) {
        val neededGlbSystems = activeLayers
            .map { AnatomyMetadataResolver.glbSystemForLayer(it) }
            .toMutableSet()
            .apply { add("iskelet") }

        for (sys in neededGlbSystems) {
            ensureSystemLoaded(bodyGender, sys)
        }
        sceneRevision++
    }

    // Apply visibility, isolation, selection highlight, and 15% opacity ghosting cleanly
    LaunchedEffect(
        sceneRevision,
        bodyGender,
        activeLayers,
        selectedStructure,
        hiddenRawNames,
        isolatedRawName,
        fadeOthers,
        ghostMaterial
    ) {
        val selectedRaw = selectedStructure?.rawName
        for (bundle in loadedBundles.values) {
            val isCurrentGender = bundle.gender == bodyGender
            bundle.modelNode.isVisible = isCurrentGender
            if (!isCurrentGender) continue

            for (part in bundle.parts) {
                val layerActive = part.subLayer in activeLayers || part.systemId in activeLayers
                val hidden = part.rawName in hiddenRawNames
                val isolatedOut = isolatedRawName != null && part.rawName != isolatedRawName
                val visible = layerActive && !hidden && !isolatedOut
                part.renderableNode.isVisible = visible
                if (!visible) continue

                val targetMat = when {
                    selectedRaw != null && part.rawName == selectedRaw -> highlightMaterial
                    fadeOthers && selectedRaw != null && part.rawName != selectedRaw -> ghostMaterial
                    else -> part.baseMaterial
                }
                part.renderableNode.setMaterialInstances(targetMat)
            }
        }
    }

    // Handle camera presets & zoom commands
    LaunchedEffect(cameraCommand) {
        val cmd = cameraCommand ?: return@LaunchedEffect
        val target = when (cmd.preset) {
            "head" -> Position(0f, 0.92f, 0f)
            "thorax" -> Position(0f, 0.35f, 0f)
            "upper_limb" -> Position(0.45f, 0.25f, 0f)
            "lower_limb" -> Position(0f, -0.55f, 0f)
            else -> HOME_TARGET_POS
        }
        when {
            cmd.zoomFactor != null -> {
                val dir = cameraNode.position - HOME_TARGET_POS
                val nextDist = (kotlin.math.sqrt(dir.x * dir.x + dir.y * dir.y + dir.z * dir.z) * cmd.zoomFactor)
                    .coerceIn(0.6f, 7.5f)
                val norm = kotlin.math.sqrt(dir.x * dir.x + dir.y * dir.y + dir.z * dir.z).coerceAtLeast(0.001f)
                cameraNode.position = Position(
                    HOME_TARGET_POS.x + dir.x / norm * nextDist,
                    HOME_TARGET_POS.y + dir.y / norm * nextDist,
                    HOME_TARGET_POS.z + dir.z / norm * nextDist
                )
                cameraNode.lookAt(HOME_TARGET_POS)
            }
            cmd.preset != null || cmd.reset -> {
                val pos = when (cmd.preset) {
                    "back" -> Position(0f, 0.12f, -3.65f)
                    "left" -> Position(-3.65f, 0.12f, 0f)
                    "right" -> Position(3.65f, 0.12f, 0f)
                    "head" -> Position(0f, 0.95f, 1.35f)
                    "thorax" -> Position(0f, 0.35f, 1.95f)
                    "upper_limb" -> Position(0.9f, 0.35f, 2.2f)
                    "lower_limb" -> Position(0f, -0.55f, 2.35f)
                    else -> HOME_CAMERA_POS
                }
                cameraNode.position = pos
                cameraNode.lookAt(target)
            }
        }
        controller.consumeCameraCommand()
    }

    // Handle search / atlas browser focus commands
    LaunchedEffect(focusCommand) {
        val cmd = focusCommand ?: return@LaunchedEffect
        val glbSys = AnatomyMetadataResolver.glbSystemForLayer(cmd.systemId)
        val bundle = ensureSystemLoaded(bodyGender, glbSys)
        if (bundle != null) {
            if (cmd.query.isNotBlank()) {
                val q = cmd.query.trim().lowercase()
                val match = bundle.parts.firstOrNull { it.rawName.equals(cmd.query, ignoreCase = true) }
                    ?: bundle.parts.firstOrNull { it.rawName.lowercase().contains(q) }
                if (match != null) {
                    metadataResolver.ensureLoaded()
                    val neighbors = bundle.parts
                        .asSequence()
                        .filter { it.rawName != match.rawName }
                        .take(5)
                        .map {
                            val resolved = metadataResolver.resolvePicked(it.systemId, it.rawName)
                            Nearby3DStructure(it.rawName, resolved.latinName, it.systemId)
                        }
                        .toList()
                    controller.onStructurePicked(metadataResolver.resolvePicked(match.systemId, match.rawName, neighbors))
                }
            }
            if (!cmd.cameraPreset.isNullOrBlank()) {
                controller.setCameraPreset(cmd.cameraPreset)
            }
        }
        controller.consumeFocusCommand()
    }

    // Clean up custom Filament resources safely when composable leaves composition
    DisposableEffect(engine) {
        onDispose {
            childNodes.clear()
            loadedBundles.values.forEach { bundle ->
                runCatching { bundle.modelNode.destroy() }
            }
            loadedBundles.clear()
            entityToPart.clear()
            tissueMaterialPool.values.forEach { mat ->
                runCatching { materialLoader.destroyMaterialInstance(mat) }
            }
            tissueMaterialPool.clear()
            runCatching { materialLoader.destroyMaterialInstance(highlightMaterial) }
            runCatching { materialLoader.destroyMaterialInstance(ghostMaterial) }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            view = view,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            environmentLoader = environmentLoader,
            environment = environment,
            mainLightNode = mainLightNode,
            cameraNode = cameraNode,
            cameraManipulator = cameraManipulator,
            childNodes = childNodes,
            isOpaque = true,
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { motionEvent, _ ->
                    val vp = view.viewport
                    if (vp.width > 0 && vp.height > 0) {
                        val pickX = motionEvent.x.toInt().coerceIn(0, vp.width - 1)
                        val pickY = (vp.height - motionEvent.y.toInt()).coerceIn(0, vp.height - 1)
                        view.pick(pickX, pickY, mainHandler) { pickResult ->
                            val part = entityToPart[pickResult.renderable]
                            if (part != null && part.renderableNode.isVisible) {
                                val bundle = loadedBundles["${part.gender}:${part.systemId}"]
                                val neighbors = bundle?.parts
                                    ?.asSequence()
                                    ?.filter { it.rawName != part.rawName && it.renderableNode.isVisible }
                                    ?.take(5)
                                    ?.map {
                                        val r = metadataResolver.resolvePicked(it.systemId, it.rawName)
                                        Nearby3DStructure(it.rawName, r.latinName, it.systemId)
                                    }
                                    ?.toList()
                                    .orEmpty()
                                controller.onStructurePicked(
                                    metadataResolver.resolvePicked(part.systemId, part.rawName, neighbors)
                                )
                            } else {
                                controller.clearSelection()
                            }
                        }
                    }
                }
            )
        )
    }
}
