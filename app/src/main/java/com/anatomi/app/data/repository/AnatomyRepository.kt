package com.anatomi.app.data.repository

import com.anatomi.app.data.local.DatabaseSeeder
import com.anatomi.app.data.local.SeedLoader
import com.anatomi.app.data.local.dao.AnatomyDao
import com.anatomi.app.data.local.dao.AnatomyNodeDao
import com.anatomi.app.data.local.dao.StudyDao
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.local.entity.AnatomySystemEntity
import com.anatomi.app.data.local.entity.BookmarkEntity
import com.anatomi.app.data.local.entity.DeckEntity
import com.anatomi.app.data.local.entity.DeckItemEntity
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import com.anatomi.app.data.local.entity.StructureRelationEntity
import com.anatomi.app.data.local.entity.UserNoteEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnatomyRepository @Inject constructor(
    private val anatomyDao: AnatomyDao,
    private val studyDao: StudyDao,
    private val anatomyNodeDao: AnatomyNodeDao,
    private val seedLoader: SeedLoader,
    private val databaseSeeder: DatabaseSeeder
) {
    suspend fun initializeDatabase() {
        seedLoader.ensureSeeded()
        databaseSeeder.seedIfEmpty()
    }

    fun observeSystems(): Flow<List<AnatomySystemEntity>> = anatomyDao.observeSystems()
    fun observeAllStructures(): Flow<List<AnatomyStructureEntity>> = anatomyDao.observeAllStructures()
    fun observeStructureById(id: String): Flow<AnatomyStructureEntity?> =
        anatomyDao.observeStructureById(id)
    fun observeRelatedStructures(sourceId: String): Flow<List<AnatomyStructureEntity>> =
        anatomyDao.observeRelatedStructures(sourceId)
    fun observeRelationsForStructure(sourceId: String): Flow<List<StructureRelationEntity>> =
        anatomyDao.observeRelationsForStructure(sourceId)
    suspend fun getStructureById(id: String): AnatomyStructureEntity? = anatomyDao.getStructureById(id)

    // 3D Node Metadata & FTS4 Search
    fun observeAllAnatomyNodes(): Flow<List<AnatomyNodeEntity>> = anatomyNodeDao.observeAllNodes()
    fun observeJointNodes(): Flow<List<AnatomyNodeEntity>> = anatomyNodeDao.observeJointNodes()
    suspend fun findNodeByRawMesh(rawName: String): AnatomyNodeEntity? = anatomyNodeDao.findByRawMeshName(rawName)
    suspend fun findNodeById(nodeId: String): AnatomyNodeEntity? = anatomyNodeDao.findById(nodeId)
    suspend fun findNodesByIds(ids: List<String>): List<AnatomyNodeEntity> =
        if (ids.isEmpty()) emptyList() else anatomyNodeDao.findByIds(ids)

    suspend fun searchAnatomyNodesFts(rawQuery: String): List<AnatomyNodeEntity> {
        val tokens = rawQuery.trim()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val ftsQuery = tokens.joinToString(" ") { "${it}*" }
        return anatomyNodeDao.searchFts(ftsQuery)
    }

    // Scene Bookmarks
    fun observeSceneBookmarks(): Flow<List<SavedBookmarkEntity>> = anatomyNodeDao.observeBookmarks()
    suspend fun saveSceneBookmark(bookmark: SavedBookmarkEntity): Long = anatomyNodeDao.insertBookmark(bookmark)
    suspend fun deleteSceneBookmark(id: Long) = anatomyNodeDao.deleteBookmark(id)

    // Structure Notes, Bookmarks & Custom Lists (for StructureDetailScreen)
    fun observeDecks(): Flow<List<DeckEntity>> = studyDao.observeDecks()
    suspend fun createCustomDeck(name: String, description: String): String {
        val id = "custom_${UUID.randomUUID()}"
        studyDao.upsertDeck(DeckEntity(id = id, name = name.trim(), description = description.trim(), isBuiltIn = false))
        return id
    }
    suspend fun addStructureToDeck(deckId: String, structureId: String) {
        studyDao.insertDeckItem(DeckItemEntity(deckId = deckId, structureId = structureId))
    }
    fun observeNote(structureId: String): Flow<UserNoteEntity?> = studyDao.observeNote(structureId)
    suspend fun saveNote(structureId: String, content: String) {
        studyDao.upsertNote(UserNoteEntity(structureId = structureId, content = content, updatedAt = System.currentTimeMillis()))
    }
    fun observeIsBookmarked(structureId: String): Flow<Boolean> = studyDao.observeIsBookmarked(structureId)
    suspend fun toggleBookmark(structureId: String, currentlyBookmarked: Boolean) {
        if (currentlyBookmarked) studyDao.removeBookmark(structureId)
        else studyDao.addBookmark(BookmarkEntity(structureId = structureId))
    }
}
