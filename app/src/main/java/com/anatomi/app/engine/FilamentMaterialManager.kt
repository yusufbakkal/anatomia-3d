package com.anatomi.app.engine

import android.util.Log
import com.anatomi.app.ui.viewer3d.TissueMaterialSpec
import com.google.android.filament.Engine
import com.google.android.filament.Material
import com.google.android.filament.MaterialInstance
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer

class FilamentMaterialManager(
    private val engine: Engine,
    private val ubershaderProvider: UbershaderProvider
) {
    private val tissuePool = HashMap<String, MaterialInstance>()
    private val originalEntityMaterials = HashMap<Int, List<MaterialInstance>>()
    private val clippingEntityMaterials = HashMap<Int, MaterialInstance>()

    private var customClippingMaterial: Material? = null
    private var customXRayMaterial: Material? = null
    private var customHighlightMaterial: Material? = null

    private var highlightInstance: MaterialInstance? = null
    private var xrayInstance: MaterialInstance? = null
    private var xrayIsCustomShader = false

    val hasCompiledClippingShader: Boolean
        get() = customClippingMaterial != null

    fun loadOptionalCompiledShaders(
        clippingBuf: ByteBuffer?,
        xrayBuf: ByteBuffer?,
        highlightBuf: ByteBuffer?
    ) {
        clippingBuf?.let { buf ->
            runCatching {
                customClippingMaterial = Material.Builder().payload(buf, buf.remaining()).build(engine)
                Log.i("FilamentMaterial", "Loaded compiled clipping_pbr.filamat")
            }.onFailure { Log.w("FilamentMaterial", "Failed to load clipping_pbr.filamat, using fallback") }
        } ?: Log.i("FilamentMaterial", "clipping_pbr.filamat not present; using centroid clipping fallback")

        xrayBuf?.let { buf ->
            runCatching {
                customXRayMaterial = Material.Builder().payload(buf, buf.remaining()).build(engine)
                if (!xrayIsCustomShader) {
                    xrayInstance = null
                }
                Log.i("FilamentMaterial", "Loaded compiled xray_fade.filamat")
            }.onFailure { Log.w("FilamentMaterial", "Failed to load xray_fade.filamat, using ubershader fallback") }
        } ?: Log.i("FilamentMaterial", "xray_fade.filamat not present; using ubershader translucent fallback")

        highlightBuf?.let { buf ->
            runCatching {
                customHighlightMaterial = Material.Builder().payload(buf, buf.remaining()).build(engine)
                highlightInstance = null
                Log.i("FilamentMaterial", "Loaded compiled highlight_pbr.filamat")
            }.onFailure { Log.w("FilamentMaterial", "Failed to load highlight_pbr.filamat, using ubershader fallback") }
        } ?: Log.i("FilamentMaterial", "highlight_pbr.filamat not present; using ubershader emissive fallback")
    }

    fun getHighlightMaterial(): MaterialInstance {
        highlightInstance?.let { return it }
        val created = customHighlightMaterial?.createInstance()?.apply {
            setParameter("baseColorFactor", 1.0f, 0.82f, 0.36f, 1.0f)
            setParameter("emissiveColor", 0.55f, 0.38f, 0.05f)
            setParameter("rimIntensity", 0.85f)
        } ?: run {
            val key = MaterialProvider.MaterialKey().apply {
                doubleSided = true
                unlit = false
            }
            ubershaderProvider.createMaterialInstance(key, IntArray(8), null, "highlight")?.apply {
                setParameter("baseColorFactor", 1.0f, 0.82f, 0.36f, 1.0f)
                setParameter("emissiveFactor", 0.42f, 0.28f, 0.0f)
                setParameter("roughnessFactor", 0.28f)
                setParameter("metallicFactor", 0.12f)
            } ?: error("Filament highlight material oluşturulamadı")
        }
        highlightInstance = created
        return created
    }

    fun getXRayMaterial(opacity: Float = 0.18f): MaterialInstance {
        val inst = xrayInstance ?: run {
            val custom = customXRayMaterial
            val created = if (custom != null && custom.hasParameter("opacity")) {
                xrayIsCustomShader = true
                custom.createInstance().apply {
                    if (custom.hasParameter("tintColor")) setParameter("tintColor", 0.52f, 0.62f, 0.72f, opacity)
                    if (custom.hasParameter("rimColor")) setParameter("rimColor", 0.18f, 0.83f, 0.75f)
                    if (custom.hasParameter("rimPower")) setParameter("rimPower", 2.4f)
                    setParameter("opacity", opacity)
                }
            } else {
                xrayIsCustomShader = false
                val key = MaterialProvider.MaterialKey().apply {
                    doubleSided = true
                    alphaMode = 2 // BLEND
                }
                ubershaderProvider.createMaterialInstance(key, IntArray(8), null, "xray")?.apply {
                    setParameter("baseColorFactor", 0.55f, 0.64f, 0.72f, opacity)
                    setParameter("roughnessFactor", 0.65f)
                    setParameter("metallicFactor", 0.0f)
                } ?: error("Filament xray material oluşturulamadı")
            }
            xrayInstance = created
            created
        }
        runCatching {
            if (inst.material.hasParameter("opacity")) {
                inst.setParameter("opacity", opacity.coerceIn(0.08f, 0.55f))
            } else if (inst.material.hasParameter("baseColorFactor")) {
                inst.setParameter("baseColorFactor", 0.55f, 0.64f, 0.72f, opacity.coerceIn(0.08f, 0.65f))
            }
        }
        return inst
    }

    fun getOrCreateTissueMaterial(spec: TissueMaterialSpec): MaterialInstance {
        val isTranslucent = spec.color.alpha < 0.99f
        val cacheKey = "${spec.color.value}_${spec.roughness}_${spec.metallic}_$isTranslucent"
        return tissuePool.getOrPut(cacheKey) {
            val key = MaterialProvider.MaterialKey().apply {
                doubleSided = true
                alphaMode = if (isTranslucent) 2 else 0
            }
            ubershaderProvider.createMaterialInstance(key, IntArray(8), null, cacheKey)?.apply {
                setParameter("baseColorFactor", spec.color.red, spec.color.green, spec.color.blue, spec.color.alpha)
                setParameter("roughnessFactor", spec.roughness)
                setParameter("metallicFactor", spec.metallic)
            } ?: error("Filament tissue material oluşturulamadı: $cacheKey")
        }
    }

    fun cacheOriginalMaterials(entity: Int) {
        if (originalEntityMaterials.containsKey(entity)) return
        val rm = engine.renderableManager
        val ri = rm.getInstance(entity)
        if (ri == 0) return
        val count = rm.getPrimitiveCount(ri)
        val list = ArrayList<MaterialInstance>(count)
        for (i in 0 until count) {
            list.add(rm.getMaterialInstanceAt(ri, i))
        }
        originalEntityMaterials[entity] = list
    }

    fun applyMaterialToEntity(entity: Int, material: MaterialInstance) {
        val rm = engine.renderableManager
        val ri = rm.getInstance(entity)
        if (ri == 0) return
        val count = rm.getPrimitiveCount(ri)
        for (i in 0 until count) {
            rm.setMaterialInstanceAt(ri, i, material)
        }
    }

    fun getOrCreateClippingMaterialForEntity(entity: Int, spec: TissueMaterialSpec): MaterialInstance? {
        val mat = customClippingMaterial ?: return null
        return clippingEntityMaterials.getOrPut(entity) {
            mat.createInstance().apply {
                setParameter("clipEnabled", 1.0f)
                setParameter("baseColorFactor", spec.color.red, spec.color.green, spec.color.blue, 1.0f)
                setParameter("roughnessFactor", spec.roughness)
                setParameter("metallicFactor", spec.metallic)
                setParameter("hasBaseColorMap", 0.0f)
                setParameter("hasNormalMap", 0.0f)
                setParameter("hasMetallicRoughnessMap", 0.0f)
                setParameter("hasOcclusionMap", 0.0f)
                setParameter("cutCapColor", spec.color.red * 0.72f, spec.color.green * 0.55f, spec.color.blue * 0.55f)
            }
        }
    }

    fun updateAllClippingPlanes(nx: Float, ny: Float, nz: Float, d: Float, enabled: Boolean) {
        val en = if (enabled) 1.0f else 0.0f
        clippingEntityMaterials.values.forEach { inst ->
            inst.setParameter("clipEnabled", en)
            inst.setParameter("clipPlane", nx, ny, nz, d)
        }
    }

    fun destroy() {
        tissuePool.values.forEach { runCatching { engine.destroyMaterialInstance(it) } }
        tissuePool.clear()
        clippingEntityMaterials.values.forEach { runCatching { engine.destroyMaterialInstance(it) } }
        clippingEntityMaterials.clear()
        highlightInstance?.let { runCatching { engine.destroyMaterialInstance(it) } }
        xrayInstance?.let { runCatching { engine.destroyMaterialInstance(it) } }
        customClippingMaterial?.let { runCatching { engine.destroyMaterial(it) } }
        customXRayMaterial?.let { runCatching { engine.destroyMaterial(it) } }
        customHighlightMaterial?.let { runCatching { engine.destroyMaterial(it) } }
        originalEntityMaterials.clear()
    }
}
