package com.anatomi.app.data.local

import android.content.Context
import com.anatomi.app.data.local.dao.AnatomyDao
import com.anatomi.app.data.local.dao.StudyDao
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.local.entity.AnatomySystemEntity
import com.anatomi.app.data.local.entity.DeckEntity
import com.anatomi.app.data.local.entity.DeckItemEntity
import com.anatomi.app.data.local.entity.StructureRelationEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SeedPayload(
    val systems: List<SeedSystem>,
    val structures: List<SeedStructure>,
    val relations: List<SeedRelation>
)

@Serializable
private data class SeedSystem(
    val id: String,
    val nameLatin: String,
    val nameTr: String,
    val description: String,
    val colorHex: String,
    val sortOrder: Int
)

@Serializable
private data class SeedStructure(
    val id: String,
    val systemId: String,
    val region: String,
    val nameLatin: String,
    val nameTr: String,
    val synonyms: String = "",
    val description: String,
    val etymology: String = "",
    val bloodSupply: String = "",
    val innervation: String = "",
    val clinicalNote: String = "",
    val layerOrder: Int = 1,
    val atlasX: Float = 0.5f,
    val atlasY: Float = 0.5f
)

@Serializable
private data class SeedRelation(
    val sourceId: String,
    val targetId: String,
    val relationType: String,
    val note: String = ""
)

@Singleton
class SeedLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val anatomyDao: AnatomyDao,
    private val studyDao: StudyDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (anatomyDao.getSystemCount() > 0) return@withContext

        val raw = context.assets.open("anatomy_seed.json").bufferedReader().use { it.readText() }
        val payload = json.decodeFromString<SeedPayload>(raw)

        anatomyDao.insertSystems(
            payload.systems.map {
                AnatomySystemEntity(
                    id = it.id,
                    nameLatin = it.nameLatin,
                    nameTr = it.nameTr,
                    description = it.description,
                    colorHex = it.colorHex,
                    sortOrder = it.sortOrder
                )
            }
        )

        anatomyDao.insertStructures(
            payload.structures.map {
                AnatomyStructureEntity(
                    id = it.id,
                    systemId = it.systemId,
                    region = it.region,
                    nameLatin = it.nameLatin,
                    nameTr = it.nameTr,
                    synonyms = it.synonyms,
                    description = it.description,
                    etymology = it.etymology,
                    bloodSupply = it.bloodSupply,
                    innervation = it.innervation,
                    clinicalNote = it.clinicalNote,
                    layerOrder = it.layerOrder,
                    atlasX = it.atlasX,
                    atlasY = it.atlasY
                )
            }
        )

        // Insert bidirectional relations so related structures show cleanly on both sides
        val relations = buildList {
            payload.relations.forEach { rel ->
                add(
                    StructureRelationEntity(
                        sourceId = rel.sourceId,
                        targetId = rel.targetId,
                        relationType = rel.relationType,
                        note = rel.note
                    )
                )
                add(
                    StructureRelationEntity(
                        sourceId = rel.targetId,
                        targetId = rel.sourceId,
                        relationType = rel.relationType,
                        note = rel.note
                    )
                )
            }
        }
        anatomyDao.insertRelations(relations)

        // Create built-in decks for each system
        payload.systems.forEach { sys ->
            val deckId = "deck_${sys.id}"
            studyDao.upsertDeck(
                DeckEntity(
                    id = deckId,
                    name = sys.nameLatin,
                    description = "${sys.nameTr} temel yapıları",
                    isBuiltIn = true
                )
            )
            payload.structures
                .filter { it.systemId == sys.id }
                .forEach { st ->
                    studyDao.insertDeckItem(DeckItemEntity(deckId = deckId, structureId = st.id))
                }
        }
    }
}
