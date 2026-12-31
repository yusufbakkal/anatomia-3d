package com.anatomi.app.engine

import android.content.Context
import com.anatomi.app.ui.anatomy.AnatomyCatalog12
import com.anatomi.app.ui.anatomy.BodyGender
import com.google.android.play.core.assetpacks.AssetPackManager
import com.google.android.play.core.assetpacks.AssetPackManagerFactory
import com.google.android.play.core.assetpacks.AssetPackState
import com.google.android.play.core.assetpacks.AssetPackStateUpdateListener
import com.google.android.play.core.assetpacks.model.AssetPackStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

enum class ModelLod { LOD1, LOD0 }

sealed interface AssetDownloadState {
    data object Ready : AssetDownloadState
    data class Downloading(val progress: Float) : AssetDownloadState
    data class Failed(val message: String) : AssetDownloadState
}

data class ResolvedModelBytes(
    val buffer: ByteBuffer,
    val sourcePath: String,
    val lod: ModelLod
)

interface ModelAssetProvider {
    fun observePackAvailability(systemId: String, lod: ModelLod = ModelLod.LOD1): Flow<AssetDownloadState>
    suspend fun readModelBuffer(gender: BodyGender, systemId: String, lod: ModelLod = ModelLod.LOD1): ResolvedModelBytes
    suspend fun readOptionalMaterialBytes(fileName: String): ByteBuffer?
    suspend fun readOptionalEnvironmentBytes(fileName: String): ByteBuffer?
}

@Singleton
class LocalAssetProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : ModelAssetProvider {

    override fun observePackAvailability(systemId: String, lod: ModelLod): Flow<AssetDownloadState> =
        flowOf(AssetDownloadState.Ready)

    override suspend fun readModelBuffer(
        gender: BodyGender,
        systemId: String,
        lod: ModelLod
    ): ResolvedModelBytes = withContext(Dispatchers.IO) {
        val layer = AnatomyCatalog12.byId(systemId)
        val candidates = buildList {
            val lodSuffix = if (lod == ModelLod.LOD0) "_lod0.glb" else "_lod1.glb"
            val baseName = if (systemId == "reproductive") {
                "reproductive_${gender.key}"
            } else {
                layer.glbFileName.removeSuffix(".glb")
            }
            add("models/${gender.key}/$baseName$lodSuffix")
            add("models/${gender.key}/$baseName.glb")
            add("models/${gender.key}/${layer.legacyGlbSystem}.glb")
        }

        val assetPath = candidates.firstOrNull { assetExists(it) }
            ?: throw IllegalStateException(
                if (systemId == "integumentary_contour" && gender == BodyGender.MALE) {
                    "Erkek modelde deri katmanı mevcut değil; Kadın modeline geçin."
                } else {
                    "3B model varlığı bulunamadı: ${candidates.joinToString()}"
                }
            )

        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        val direct = ByteBuffer.allocateDirect(bytes.size)
        direct.put(bytes)
        direct.flip()
        ResolvedModelBytes(
            buffer = direct,
            sourcePath = assetPath,
            lod = if (assetPath.contains("_lod0")) ModelLod.LOD0 else ModelLod.LOD1
        )
    }

    override suspend fun readOptionalMaterialBytes(fileName: String): ByteBuffer? = readOptionalAsset("materials/$fileName")

    override suspend fun readOptionalEnvironmentBytes(fileName: String): ByteBuffer? = readOptionalAsset("environments/$fileName")

    private suspend fun readOptionalAsset(path: String): ByteBuffer? = withContext(Dispatchers.IO) {
        if (!assetExists(path)) return@withContext null
        val bytes = context.assets.open(path).use { it.readBytes() }
        ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            flip()
        }
    }

    private fun assetExists(path: String): Boolean = runCatching {
        context.assets.open(path).close()
        true
    }.getOrDefault(false)
}

@Singleton
class PlayAssetPackProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localFallback: LocalAssetProvider
) : ModelAssetProvider {

    private val manager: AssetPackManager by lazy { AssetPackManagerFactory.getInstance(context) }

    private fun packNameFor(systemId: String, lod: ModelLod): String = when {
        lod == ModelLod.LOD0 -> "asset_pack_hd"
        systemId == "skeleton" -> "asset_pack_core"
        else -> "asset_pack_systems"
    }

    override fun observePackAvailability(systemId: String, lod: ModelLod): Flow<AssetDownloadState> {
        val packName = packNameFor(systemId, lod)
        if (manager.getPackLocation(packName) != null) {
            return flowOf(AssetDownloadState.Ready)
        }
        // In debug/local builds where PAD packs aren't bundled via Play Store, fall back seamlessly
        return callbackFlow {
            val listener = AssetPackStateUpdateListener { state: AssetPackState ->
                if (state.name() != packName) return@AssetPackStateUpdateListener
                when (state.status()) {
                    AssetPackStatus.COMPLETED -> {
                        trySend(AssetDownloadState.Ready)
                        close()
                    }
                    AssetPackStatus.DOWNLOADING, AssetPackStatus.TRANSFERRING -> {
                        val total = state.totalBytesToDownload().coerceAtLeast(1L)
                        trySend(AssetDownloadState.Downloading(state.bytesDownloaded().toFloat() / total))
                    }
                    AssetPackStatus.FAILED, AssetPackStatus.CANCELED -> {
                        trySend(AssetDownloadState.Ready) // Fall back to local assets gracefully
                        close()
                    }
                    else -> Unit
                }
            }
            manager.registerListener(listener)
            runCatching { manager.fetch(listOf(packName)) }.onFailure {
                trySend(AssetDownloadState.Ready)
                close()
            }
            awaitClose { manager.unregisterListener(listener) }
        }
    }

    override suspend fun readModelBuffer(
        gender: BodyGender,
        systemId: String,
        lod: ModelLod
    ): ResolvedModelBytes = withContext(Dispatchers.IO) {
        val packName = packNameFor(systemId, lod)
        val packAssetsPath = manager.getPackLocation(packName)?.assetsPath()
        if (packAssetsPath != null) {
            val layer = AnatomyCatalog12.byId(systemId)
            val lodSuffix = if (lod == ModelLod.LOD0) "_lod0.glb" else "_lod1.glb"
            val baseName = if (systemId == "reproductive") "reproductive_${gender.key}" else layer.glbFileName.removeSuffix(".glb")
            val candidates = listOf(
                File(packAssetsPath, "models/${gender.key}/$baseName$lodSuffix"),
                File(packAssetsPath, "models/${gender.key}/$baseName.glb")
            )
            val found = candidates.firstOrNull { it.exists() && it.length() > 0L }
            if (found != null) {
                val bytes = found.readBytes()
                val direct = ByteBuffer.allocateDirect(bytes.size)
                direct.put(bytes)
                direct.flip()
                return@withContext ResolvedModelBytes(direct, found.absolutePath, lod)
            }
        }
        localFallback.readModelBuffer(gender, systemId, lod)
    }

    override suspend fun readOptionalMaterialBytes(fileName: String): ByteBuffer? =
        localFallback.readOptionalMaterialBytes(fileName)

    override suspend fun readOptionalEnvironmentBytes(fileName: String): ByteBuffer? =
        localFallback.readOptionalEnvironmentBytes(fileName)
}
