package com.anatomi.app.data.repository

import com.anatomi.app.data.local.SeedLoader
import com.anatomi.app.data.local.dao.AnatomyDao
import com.anatomi.app.data.local.dao.StudyDao
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.local.entity.AnatomySystemEntity
import com.anatomi.app.data.local.entity.BookmarkEntity
import com.anatomi.app.data.local.entity.DeckEntity
import com.anatomi.app.data.local.entity.DeckItemEntity
import com.anatomi.app.data.local.entity.FlashcardProgressEntity
import com.anatomi.app.data.local.entity.QuizAnswerEntity
import com.anatomi.app.data.local.entity.QuizSessionEntity
import com.anatomi.app.data.local.entity.StructureRelationEntity
import com.anatomi.app.data.local.entity.UserNoteEntity
import com.anatomi.app.data.preferences.PreferencesRepository
import com.anatomi.app.domain.ReviewRating
import com.anatomi.app.domain.Sm2Scheduler
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AnatomyRepository @Inject constructor(
    private val anatomyDao: AnatomyDao,
    private val studyDao: StudyDao,
    private val seedLoader: SeedLoader,
    private val preferencesRepository: PreferencesRepository
) {
    suspend fun initializeDatabase() {
        seedLoader.ensureSeeded()
    }

    fun observeSystems(): Flow<List<AnatomySystemEntity>> = anatomyDao.observeSystems()
    fun observeAllStructures(): Flow<List<AnatomyStructureEntity>> = anatomyDao.observeAllStructures()
    fun observeStructuresBySystem(systemId: String): Flow<List<AnatomyStructureEntity>> =
        anatomyDao.observeStructuresBySystem(systemId)
    fun observeStructureById(id: String): Flow<AnatomyStructureEntity?> =
        anatomyDao.observeStructureById(id)
    fun searchStructures(query: String): Flow<List<AnatomyStructureEntity>> =
        anatomyDao.searchStructures(query)
    fun observeRelatedStructures(sourceId: String): Flow<List<AnatomyStructureEntity>> =
        anatomyDao.observeRelatedStructures(sourceId)
    fun observeRelationsForStructure(sourceId: String): Flow<List<StructureRelationEntity>> =
        anatomyDao.observeRelationsForStructure(sourceId)

    suspend fun getAllStructures(): List<AnatomyStructureEntity> = anatomyDao.getAllStructures()
    suspend fun getStructureById(id: String): AnatomyStructureEntity? = anatomyDao.getStructureById(id)

    // Flashcards & SM-2
    fun observeAllFlashcardProgress(): Flow<List<FlashcardProgressEntity>> =
        studyDao.observeAllProgress()

    suspend fun submitFlashcardReview(structureId: String, rating: ReviewRating) {
        val current = studyDao.getProgress(structureId)
        val updated = Sm2Scheduler.schedule(structureId, current, rating)
        studyDao.upsertProgress(updated)
        preferencesRepository.recordStudyActivity(1)
    }

    // Decks
    fun observeDecks(): Flow<List<DeckEntity>> = studyDao.observeDecks()
    fun observeDeckItems(deckId: String): Flow<List<DeckItemEntity>> = studyDao.observeDeckItems(deckId)
    suspend fun getDeckStructureIds(deckId: String): List<String> = studyDao.getDeckStructureIds(deckId)

    suspend fun createCustomDeck(name: String, description: String): String {
        val id = "custom_${UUID.randomUUID()}"
        studyDao.upsertDeck(
            DeckEntity(
                id = id,
                name = name.trim(),
                description = description.trim(),
                isBuiltIn = false
            )
        )
        return id
    }

    suspend fun addStructureToDeck(deckId: String, structureId: String) {
        studyDao.insertDeckItem(DeckItemEntity(deckId = deckId, structureId = structureId))
    }

    suspend fun removeStructureFromDeck(deckId: String, structureId: String) {
        studyDao.removeDeckItem(deckId = deckId, structureId = structureId)
    }

    suspend fun deleteCustomDeck(deckId: String) {
        studyDao.deleteCustomDeck(deckId)
    }

    // Notes & Bookmarks
    fun observeNote(structureId: String): Flow<UserNoteEntity?> = studyDao.observeNote(structureId)
    suspend fun saveNote(structureId: String, content: String) {
        studyDao.upsertNote(
            UserNoteEntity(
                structureId = structureId,
                content = content,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun observeBookmarks(): Flow<List<BookmarkEntity>> = studyDao.observeBookmarks()
    fun observeIsBookmarked(structureId: String): Flow<Boolean> = studyDao.observeIsBookmarked(structureId)
    suspend fun toggleBookmark(structureId: String, currentlyBookmarked: Boolean) {
        if (currentlyBookmarked) {
            studyDao.removeBookmark(structureId)
        } else {
            studyDao.addBookmark(BookmarkEntity(structureId = structureId))
        }
    }

    // Quiz Sessions
    fun observeQuizSessions(): Flow<List<QuizSessionEntity>> = studyDao.observeQuizSessions()
    fun observeWrongStructureIds(): Flow<List<String>> = studyDao.observeWrongStructureIds()

    suspend fun saveQuizResult(
        mode: String,
        systemFilter: String?,
        totalQuestions: Int,
        correctAnswers: Int,
        durationSeconds: Int,
        answers: List<QuizAnswerEntity>
    ) {
        val sessionId = studyDao.insertQuizSession(
            QuizSessionEntity(
                mode = mode,
                systemFilter = systemFilter,
                totalQuestions = totalQuestions,
                correctAnswers = correctAnswers,
                durationSeconds = durationSeconds
            )
        )
        studyDao.insertQuizAnswers(answers.map { it.copy(sessionId = sessionId) })
        preferencesRepository.recordStudyActivity(totalQuestions)
    }
}
