package com.anatomi.app.engine

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.ui.anatomy.AnatomyCatalog12
import com.anatomi.app.ui.anatomy.BodyGender
import com.anatomi.app.ui.anatomy.CameraPreset
import com.anatomi.app.ui.anatomy.ClippingAxis
import com.anatomi.app.ui.anatomy.ProjectedPin
import com.anatomi.app.ui.anatomy.RenderQualityProfile
import com.anatomi.app.ui.anatomy.StudioBackgroundTheme
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Scene
import com.google.android.filament.View
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LoadedEntityPart(
    val entity: Int,
    val rawName: String,
    val gender: BodyGender,
    val legacyGlbSystem: String,
    val modernSystemId: String,
    val subLayer: String,
    val depthLayer: Int,
    val worldCenterY: Float,
    val worldCenterX: Float,
    val worldCenterZ: Float
)

private data class LoadedGlbRecord(
    val key: String,
    val gender: BodyGender,
    val legacyGlbSystem: String,
    val asset: FilamentAsset,
    val parts: List<LoadedEntityPart>
)

class AnatomySceneController(
    private val context: Context,
    private val engine: Engine,
    private val view: View,
    private val scene: Scene,
    private val camera: Camera,
    private val assetProvider: ModelAssetProvider
) {
    private val ubershaderProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, ubershaderProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)

    val cacheManager = AssetCacheManager(maxCachedAssets = 8)
    val qualityController = RenderQualityController(engine, view, scene)
    val materialManager = FilamentMaterialManager(engine, ubershaderProvider)
    val pickingManager = PickingManager(view)
    val cameraController = AnatomyCameraController(camera)
    val kinesiologyController = HybridKinesiologyController(engine)
    val clippingController = ClippingPlaneController()
    val pinProjectionManager = PinProjectionManager()
    val boneAttachmentController = BoneAttachmentLayerController()

    private val loadedRecords = HashMap<String, LoadedGlbRecord>()
    private val entityToPart = HashMap<Int, LoadedEntityPart>(4096)
    private val lightEntities = ArrayList<Int>(3)
    private var indirectLight: IndirectLight? = null
    private var attachedToMemoryCallbacks = false

    // High-frequency 60/120Hz mutable state (read directly without triggering Compose recomposition)
    @Volatile var clipAxis: ClippingAxis = ClippingAxis.NONE
    @Volatile var clipProgress01: Float = 0.5f
    @Volatile var clipInverted: Boolean = false
    @Volatile var kinesiologyPlaying: Boolean = false
    @Volatile var kinesiologyLoop: Boolean = true
    @Volatile var kinesiologySpeed: Float = 1.0f
    @Volatile var kinesiologyProgress01: Float = 0.25f

    private var lastFrameNs: Long = 0L

    init {
        cacheManager.attach(scene, assetLoader)
        setupStudioLighting()
        qualityController.applyProfile(RenderQualityProfile.HIGH)
        qualityController.applyBackground(StudioBackgroundTheme.STUDIO_DARK)
        context.applicationContext.registerComponentCallbacks(cacheManager)
        attachedToMemoryCallbacks = true
    }

    private fun setupStudioLighting() {
        val shBands = floatArrayOf(
            0.36f, 0.38f, 0.42f,
            0.04f, 0.05f, 0.06f,
            0.18f, 0.19f, 0.21f,
            0.02f, 0.02f, 0.03f,
            0.01f, 0.01f, 0.01f,
            0.03f, 0.03f, 0.04f,
            -0.02f, -0.02f, -0.01f,
            0.02f, 0.02f, 0.02f,
            0.03f, 0.02f, 0.02f
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(32_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        fun addDirLight(r: Float, g: Float, b: Float, intensity: Float, dx: Float, dy: Float, dz: Float) {
            val e = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(r, g, b)
                .intensity(intensity)
                .direction(dx, dy, dz)
                .castShadows(false)
                .build(engine, e)
            scene.addEntity(e)
            lightEntities.add(e)
        }

        // 3-point medical studio lighting: Key + Warm Fill + Cool Rim
        addDirLight(1.0f, 0.97f, 0.92f, 95_000f, -0.45f, -0.55f, -0.70f)
        addDirLight(1.0f, 0.91f, 0.84f, 38_000f, 0.72f, -0.20f, -0.66f)
        addDirLight(0.68f, 0.84f, 1.0f, 52_000f, 0.40f, -0.35f, 0.84f)
    }

    suspend fun initOptionalCompiledShaders() {
        val clip = assetProvider.readOptionalMaterialBytes("clipping_pbr.filamat")
        val xray = assetProvider.readOptionalMaterialBytes("xray_fade.filamat")
        val hi = assetProvider.readOptionalMaterialBytes("highlight_pbr.filamat")
        withContext(Dispatchers.Main.immediate) {
            materialManager.loadOptionalCompiledShaders(clip, xray, hi)
        }
    }

    suspend fun ensureSystemLoaded(
        gender: BodyGender,
        modernSystemId: String,
        lod: ModelLod = ModelLod.LOD1
    ): Boolean {
        val layer = AnatomyCatalog12.byId(modernSystemId)
        val key = "${gender.key}:${layer.legacyGlbSystem}"
        if (loadedRecords.containsKey(key)) {
            cacheManager.markActive(key, true)
            return true
        }

        // Read GLB bytes on Dispatchers.IO; instantiate FilamentAsset on Main Thread
        val resolved = assetProvider.readModelBuffer(gender, modernSystemId, lod)
        return withContext(Dispatchers.Main.immediate) {
            if (loadedRecords.containsKey(key)) return@withContext true
            val asset = assetLoader.createAsset(resolved.buffer)
                ?: throw IllegalStateException("Filament AssetLoader GLB ayrıştıramadı: ${resolved.sourcePath}")

            resourceLoader.loadResources(asset)
            asset.releaseSourceData()

            // Verified real-world body alignment (male: 1.70m Y[0..1.70], female: 1.60m Y[-0.80..0.80])
            val bodyScale = if (gender == BodyGender.FEMALE) 1.45f else 1.38f
            val bodyOffsetY = if (gender == BodyGender.FEMALE) 0f else -0.85f * bodyScale
            val rootMat = FloatArray(16)
            Matrix.setIdentityM(rootMat, 0)
            Matrix.translateM(rootMat, 0, 0f, bodyOffsetY, 0f)
            Matrix.scaleM(rootMat, 0, bodyScale, bodyScale, bodyScale)

            val tm = engine.transformManager
            val rootTi = tm.getInstance(asset.root)
            if (rootTi != 0) {
                tm.setTransform(rootTi, rootMat)
            }

            scene.addEntities(asset.entities)

            val rm = engine.renderableManager
            val parts = ArrayList<LoadedEntityPart>(asset.renderableEntities.size)
            val worldMat = FloatArray(16)
            for (entity in asset.renderableEntities) {
                val ri = rm.getInstance(entity)
                if (ri == 0) continue
                rm.setCastShadows(ri, false)
                rm.setReceiveShadows(ri, false)

                val rawName = asset.getName(entity)?.takeIf { it.isNotBlank() } ?: "Structure_$entity"
                val subLayer = AnatomyMetadataResolver.classifySubLayer(layer.legacyGlbSystem, rawName)
                val mappedModern = mapMeshToModernSystem(layer.legacyGlbSystem, subLayer, rawName)
                val depth = when (subLayer) {
                    "cover", "deri" -> 1
                    "kas_superficial" -> 1
                    "kas_deep" -> 2
                    else -> 3
                }

                val ti = tm.getInstance(entity)
                var wx = 0f
                var wy = 0f
                var wz = 0f
                if (ti != 0) {
                    tm.getWorldTransform(ti, worldMat)
                    wx = worldMat[12]
                    wy = worldMat[13]
                    wz = worldMat[14]
                }

                materialManager.cacheOriginalMaterials(entity)
                val spec = AnatomyMetadataResolver.resolveTissueMaterial(layer.legacyGlbSystem, subLayer, rawName)
                val matInst = materialManager.getOrCreateTissueMaterial(spec)
                materialManager.applyMaterialToEntity(entity, matInst)

                val part = LoadedEntityPart(
                    entity = entity,
                    rawName = rawName,
                    gender = gender,
                    legacyGlbSystem = layer.legacyGlbSystem,
                    modernSystemId = mappedModern,
                    subLayer = subLayer,
                    depthLayer = depth,
                    worldCenterX = wx,
                    worldCenterY = wy,
                    worldCenterZ = wz
                )
                parts.add(part)
                entityToPart[entity] = part
            }

            val record = LoadedGlbRecord(
                key = key,
                gender = gender,
                legacyGlbSystem = layer.legacyGlbSystem,
                asset = asset,
                parts = parts
            )
            loadedRecords[key] = record
            cacheManager.put(key, asset, isActive = true)
            Log.i("AnatomyScene", "Filament loaded ${resolved.sourcePath} entities=${parts.size} scale=$bodyScale")
            true
        }
    }

    private fun mapMeshToModernSystem(legacy: String, subLayer: String, rawName: String): String {
        val lower = rawName.lowercase()
        return when (legacy) {
            "iskelet" -> "skeleton"
            "eklem" -> "joints_ligaments"
            "kas" -> "muscles"
            "dolasim" -> if (Regex("vein|vena|venous|sinus|azygos|jugular|saphen|cava").containsMatchIn(lower)) "veins" else "arteries"
            "lenf" -> "lymphatics"
            "sinir" -> when {
                Regex("brain|cereb|gyrus|lobe|cortex|pons|medulla|spinal cord|thalam|hippocamp").containsMatchIn(lower) -> "cns"
                Regex("eye|lens|cornea|sclera|retina|cochlea|ear|olfactory|tongue").containsMatchIn(lower) -> "sensory"
                else -> "pns"
            }
            "ic-organlar" -> if (Regex("uterus|ovary|testis|prostate|placenta|vagina|penis|scrot|epididym|seminal|fallopian").containsMatchIn(lower)) "reproductive" else "visceral"
            "deri" -> "integumentary_contour"
            else -> AnatomyCatalog12.legacySystemToModern(legacy)
        }
    }

    fun applySceneVisibilityAndMaterials(
        gender: BodyGender,
        activeSystemIds: Set<String>,
        activeRegionId: String?,
        depthLayerLevel: Int,
        selectedRawNames: Set<String>,
        hiddenMeshNames: Set<String>,
        fadedMeshNames: Set<String>,
        isolatedMeshName: String?,
        fadeOthers: Boolean,
        kinesiologyXRayMuscles: Boolean
    ) {
        val rm = engine.renderableManager
        val eq = clippingController.computePlane(clipAxis, clipProgress01, clipInverted)
        if (materialManager.hasCompiledClippingShader) {
            materialManager.updateAllClippingPlanes(eq.nx, eq.ny, eq.nz, eq.d, eq.enabled)
        }

        val highlightMat = materialManager.getHighlightMaterial()
        val xrayMat = materialManager.getXRayMaterial(0.18f)

        for (record in loadedRecords.values) {
            val sameGender = record.gender == gender
            for (part in record.parts) {
                val ri = rm.getInstance(part.entity)
                if (ri == 0) continue

                val systemVisible = sameGender && (
                    part.modernSystemId in activeSystemIds ||
                        (part.legacyGlbSystem == "dolasim" && ("arteries" in activeSystemIds && "veins" in activeSystemIds))
                    )
                val regionOk = activeRegionId == null || matchesRegion(part.worldCenterY, activeRegionId)
                val depthOk = part.legacyGlbSystem != "kas" || part.depthLayer >= (4 - depthLayerLevel)
                val notHidden = part.rawName !in hiddenMeshNames
                val notIsolatedOut = isolatedMeshName == null || part.rawName == isolatedMeshName
                val notClipped = !eq.enabled || materialManager.hasCompiledClippingShader ||
                    !clippingController.isWorldPointClipped(part.worldCenterX, part.worldCenterY, part.worldCenterZ, eq)

                val visible = systemVisible && regionOk && depthOk && notHidden && notIsolatedOut && notClipped
                rm.setLayerMask(ri, 0xFF, if (visible) 0xFF else 0x00)
                if (!visible) continue

                val isSelected = part.rawName in selectedRawNames
                val isFaded = part.rawName in fadedMeshNames ||
                    (fadeOthers && selectedRawNames.isNotEmpty() && !isSelected) ||
                    (kinesiologyXRayMuscles && part.modernSystemId == "muscles")

                val spec = AnatomyMetadataResolver.resolveTissueMaterial(part.legacyGlbSystem, part.subLayer, part.rawName)
                val targetMat = when {
                    isSelected -> highlightMat
                    isFaded -> xrayMat
                    eq.enabled && materialManager.hasCompiledClippingShader ->
                        materialManager.getOrCreateClippingMaterialForEntity(part.entity, spec)
                            ?: materialManager.getOrCreateTissueMaterial(spec)
                    else -> materialManager.getOrCreateTissueMaterial(spec)
                }
                materialManager.applyMaterialToEntity(part.entity, targetMat)
            }
        }
    }

    private fun matchesRegion(worldY: Float, regionId: String): Boolean = when (regionId) {
        "head_neck" -> worldY > 0.62f
        "thorax" -> worldY in 0.12f..0.70f
        "abdomen_pelvis" -> worldY in -0.35f..0.25f
        "spine_back" -> worldY in -0.25f..0.80f
        "upper_limb" -> worldY in -0.20f..0.75f
        "lower_limb" -> worldY < 0.05f
        else -> true
    }

    fun bindKinesiologyJoint(gender: BodyGender, config: JointPivotConfigDto?) {
        val skelRecord = loadedRecords["${gender.key}:iskelet"]
        if (config == null || skelRecord == null) {
            kinesiologyController.restoreAllTransforms()
            return
        }
        val entityNames = skelRecord.parts.associate { it.entity to it.rawName }
        kinesiologyController.bindJoint(config, skelRecord.asset, entityNames)
        kinesiologyController.applyProgress(kinesiologyProgress01)
    }

    fun findPartByEntity(entityId: Int): LoadedEntityPart? = entityToPart[entityId]

    fun focusPartByRawName(gender: BodyGender, rawName: String): LoadedEntityPart? {
        val part = loadedRecords.values
            .asSequence()
            .filter { it.gender == gender }
            .flatMap { it.parts.asSequence() }
            .firstOrNull { it.rawName.equals(rawName, ignoreCase = true) }
            ?: loadedRecords.values
                .asSequence()
                .filter { it.gender == gender }
                .flatMap { it.parts.asSequence() }
                .firstOrNull { it.rawName.contains(rawName, ignoreCase = true) }
        if (part != null) {
            cameraController.focusTarget(part.worldCenterX, part.worldCenterY, part.worldCenterZ, 1.35f)
        }
        return part
    }

    fun projectPins(gender: BodyGender, pins: List<LandmarkPinDto>): List<ProjectedPin> {
        val scale = if (gender == BodyGender.FEMALE) 1.45f else 1.38f
        val offsetY = if (gender == BodyGender.FEMALE) 0f else -0.85f * scale
        return pinProjectionManager.projectPins(pins, scale, offsetY, camera, view)
    }

    fun onFrame(frameTimeNanos: Long) {
        val dtSec = if (lastFrameNs == 0L) 0.016f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000.0).toFloat()
        lastFrameNs = frameTimeNanos

        cameraController.stepFrame(dtSec)

        if (kinesiologyPlaying) {
            var next = kinesiologyProgress01 + dtSec * 0.28f * kinesiologySpeed
            if (next > 1f) {
                if (kinesiologyLoop) next -= 1f else {
                    next = 1f
                    kinesiologyPlaying = false
                }
            }
            kinesiologyProgress01 = next
            kinesiologyController.applyProgress(next)
        }
    }

    fun destroy() {
        if (attachedToMemoryCallbacks) {
            runCatching { context.applicationContext.unregisterComponentCallbacks(cacheManager) }
            attachedToMemoryCallbacks = false
        }
        kinesiologyController.restoreAllTransforms()
        cacheManager.clearAll()
        loadedRecords.clear()
        entityToPart.clear()
        lightEntities.forEach { e ->
            runCatching {
                scene.removeEntity(e)
                engine.destroyEntity(e)
                EntityManager.get().destroy(e)
            }
        }
        lightEntities.clear()
        indirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        materialManager.destroy()
        qualityController.destroy()
        runCatching { resourceLoader.destroy() }
        runCatching { assetLoader.destroy() }
        runCatching { ubershaderProvider.destroy() }
    }
}
