package com.anatomi.app.engine

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import com.google.android.filament.Scene
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset

class AssetCacheManager(
    private val maxCachedAssets: Int = 6
) : ComponentCallbacks2 {

    private val lruMap = LinkedHashMap<String, FilamentAsset>(8, 0.75f, true)
    private val activeKeys = HashSet<String>()
    private var sceneRef: Scene? = null
    private var assetLoaderRef: AssetLoader? = null

    fun attach(scene: Scene, assetLoader: AssetLoader) {
        sceneRef = scene
        assetLoaderRef = assetLoader
    }

    fun get(key: String): FilamentAsset? = lruMap[key]

    fun put(key: String, asset: FilamentAsset, isActive: Boolean = true) {
        lruMap[key] = asset
        if (isActive) activeKeys.add(key)
        evictIfNeeded()
    }

    fun markActive(key: String, active: Boolean) {
        if (active) activeKeys.add(key) else activeKeys.remove(key)
    }

    fun evictInactive(keepCount: Int = 2) {
        val scene = sceneRef ?: return
        val loader = assetLoaderRef ?: return
        val inactive = lruMap.keys.filter { it !in activeKeys }
        val toRemove = (inactive.size - keepCount).coerceAtLeast(0)
        for (i in 0 until toRemove) {
            val k = inactive[i]
            val asset = lruMap.remove(k) ?: continue
            runCatching {
                scene.removeEntities(asset.entities)
                loader.destroyAsset(asset)
            }
        }
    }

    private fun evictIfNeeded() {
        if (lruMap.size <= maxCachedAssets) return
        evictInactive(keepCount = maxCachedAssets - activeKeys.size)
    }

    fun clearAll() {
        val scene = sceneRef
        val loader = assetLoaderRef
        lruMap.values.forEach { asset ->
            runCatching {
                scene?.removeEntities(asset.entities)
                loader?.destroyAsset(asset)
            }
        }
        lruMap.clear()
        activeKeys.clear()
        sceneRef = null
        assetLoaderRef = null
    }

    override fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> evictInactive(keepCount = 0)
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> evictInactive(keepCount = 1)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Deprecated("Deprecated in Android API")
    override fun onLowMemory() {
        evictInactive(keepCount = 0)
    }
}
