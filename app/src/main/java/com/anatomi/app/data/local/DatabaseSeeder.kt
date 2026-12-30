package com.anatomi.app.data.local

import android.content.Context
import com.anatomi.app.data.local.dao.AnatomyNodeDao
import com.anatomi.app.data.local.entity.AnatomyMetadataDto
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DatabaseSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val anatomyNodeDao: AnatomyNodeDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfEmpty() = withContext(Dispatchers.IO) {
        if (anatomyNodeDao.countNodes() > 0) return@withContext
        val rawText = context.assets.open("data/anatomy_metadata.json")
            .bufferedReader()
            .use { it.readText() }
        val dtos = json.decodeFromString<List<AnatomyMetadataDto>>(rawText)
        val entities = dtos.map { dto ->
            AnatomyNodeEntity(
                nodeId = dto.nodeId,
                rawMeshName = dto.rawMeshName,
                side = dto.side,
                latinName = dto.latinName,
                turkishName = dto.turkishName,
                englishName = dto.englishName,
                systemId = dto.systemId,
                regionId = dto.regionId,
                depthLayer = dto.depthLayer,
                parentGroupId = dto.parentGroupId,
                hierarchyPath = dto.hierarchyPath,
                structureType = dto.structureType,
                description = dto.description,
                origin = dto.origin,
                insertion = dto.insertion,
                innervation = dto.innervation,
                bloodSupply = dto.bloodSupply,
                action = dto.action,
                clinicalNotes = dto.clinicalNotes,
                relatedNodeIdsJson = json.encodeToString(dto.relatedNodeIds),
                landmarkPinsJson = json.encodeToString(dto.landmarkPins),
                jointPivotConfigJson = dto.jointPivotConfig?.let { json.encodeToString(it) } ?: ""
            )
        }
        anatomyNodeDao.insertAll(entities)
    }
}
