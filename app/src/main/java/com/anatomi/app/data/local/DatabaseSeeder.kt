package com.anatomi.app.data.local

import android.content.Context
import android.util.Log
import com.anatomi.app.data.local.dao.AnatomyNodeDao
import com.anatomi.app.data.local.entity.AnatomyMetadataDto
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import com.anatomi.app.ui.anatomy.AnatomyCatalog12
import com.anatomi.app.ui.detail.AnatomicalAttachmentData
import com.anatomi.app.ui.viewer3d.AnatomyMetadataResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DatabaseSeeder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val anatomyNodeDao: AnatomyNodeDao,
    private val metadataResolver: AnatomyMetadataResolver
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfEmpty() = withContext(Dispatchers.IO) {
        // Re-seed if DB only has the small curated sample (< 100 rows) so full lexicon+definitions are indexed
        val existingCount = anatomyNodeDao.countNodes()
        if (existingCount > 100) {
            Log.i("DatabaseSeeder", "Room FTS4 already indexed: $existingCount nodes")
            return@withContext
        }

        metadataResolver.ensureLoaded()
        val entities = ArrayList<AnatomyNodeEntity>(3500)
        val seenRawNames = HashSet<String>(4096)

        // 1. Curated high-detail entries (Turkish clinical notes, landmark pins, joint pivot configs)
        runCatching {
            val rawText = context.assets.open("data/anatomy_metadata.json")
                .bufferedReader()
                .use { it.readText() }
            val dtos = json.decodeFromString<List<AnatomyMetadataDto>>(rawText)
            for (dto in dtos) {
                seenRawNames.add(dto.rawMeshName.lowercase())
                val attachment = AnatomicalAttachmentData.forStructure(dto.nodeId)
                entities.add(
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
                        origin = dto.origin.ifBlank { attachment?.origo.orEmpty() },
                        insertion = dto.insertion.ifBlank { attachment?.insertio.orEmpty() },
                        innervation = dto.innervation,
                        bloodSupply = dto.bloodSupply,
                        action = dto.action.ifBlank { attachment?.function.orEmpty() },
                        clinicalNotes = dto.clinicalNotes,
                        relatedNodeIdsJson = json.encodeToString(dto.relatedNodeIds),
                        landmarkPinsJson = json.encodeToString(dto.landmarkPins),
                        jointPivotConfigJson = dto.jointPivotConfig?.let { json.encodeToString(it) } ?: ""
                    )
                )
            }
        }

        // 2. Full real catalog from human.json + lexicon.json + definitions.json (male + female)
        runCatching {
            val humanText = context.assets.open("data/human.json").bufferedReader().use { it.readText() }
            val humanObj = JSONObject(humanText)
            for (genderKey in listOf("male", "female")) {
                val gObj = humanObj.optJSONObject(genderKey) ?: continue
                val sysKeys = gObj.keys()
                while (sysKeys.hasNext()) {
                    val legacySys = sysKeys.next()
                    val namesArr = gObj.optJSONObject(legacySys)?.optJSONArray("names") ?: continue
                    val modernSys = AnatomyCatalog12.legacySystemToModern(legacySys)
                    for (i in 0 until namesArr.length()) {
                        val rawName = namesArr.optString(i)
                        if (rawName.isBlank()) continue
                        if (!seenRawNames.add(rawName.lowercase())) continue

                        val resolved = metadataResolver.resolvePicked(legacySys, rawName)
                        val nodeId = rawName.lowercase()
                            .replace(Regex("[^a-z0-9]+"), "_")
                            .trim('_')
                            .ifBlank { "node_${genderKey}_${legacySys}_$i" }
                        val attachment = AnatomicalAttachmentData.forStructure(nodeId)
                            ?: AnatomicalAttachmentData.forStructure(resolved.latinBase.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_'))

                        val subLayer = AnatomyMetadataResolver.classifySubLayer(legacySys, rawName)
                        val depth = when (subLayer) {
                            "cover", "deri", "kas_superficial" -> 1
                            "kas_deep" -> 2
                            else -> 3
                        }

                        entities.add(
                            AnatomyNodeEntity(
                                nodeId = "${genderKey}_$nodeId",
                                rawMeshName = rawName,
                                side = resolved.side.ifBlank { "median" },
                                latinName = resolved.latinName,
                                turkishName = resolved.englishName,
                                englishName = resolved.englishName,
                                systemId = modernSys,
                                regionId = resolved.regionSectionId,
                                depthLayer = depth,
                                parentGroupId = legacySys,
                                hierarchyPath = "${resolved.systemTr} > ${resolved.regionLabel} > ${resolved.latinName}",
                                structureType = modernSys,
                                description = resolved.definition,
                                origin = attachment?.origo.orEmpty(),
                                insertion = attachment?.insertio.orEmpty(),
                                innervation = "",
                                bloodSupply = "",
                                action = attachment?.function.orEmpty(),
                                clinicalNotes = attachment?.bonyMarkings.orEmpty(),
                                relatedNodeIdsJson = "[]",
                                landmarkPinsJson = "[]",
                                jointPivotConfigJson = ""
                            )
                        )
                    }
                }
            }
        }

        if (entities.isNotEmpty()) {
            anatomyNodeDao.insertAll(entities)
            Log.i("DatabaseSeeder", "Indexed ${entities.size} unified anatomy nodes into Room FTS4")
        }
    }
}
