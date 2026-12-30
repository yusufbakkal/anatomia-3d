package com.anatomi.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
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
import kotlinx.coroutines.flow.Flow

@Dao
interface AnatomyDao {
    @Query("SELECT * FROM anatomy_systems ORDER BY sortOrder ASC")
    fun observeSystems(): Flow<List<AnatomySystemEntity>>

    @Query("SELECT COUNT(*) FROM anatomy_systems")
    suspend fun getSystemCount(): Int

    @Query("SELECT * FROM anatomy_structures ORDER BY nameLatin ASC")
    fun observeAllStructures(): Flow<List<AnatomyStructureEntity>>

    @Query("SELECT * FROM anatomy_structures WHERE systemId = :systemId ORDER BY nameLatin ASC")
    fun observeStructuresBySystem(systemId: String): Flow<List<AnatomyStructureEntity>>

    @Query("SELECT * FROM anatomy_structures WHERE id = :id")
    fun observeStructureById(id: String): Flow<AnatomyStructureEntity?>

    @Query("SELECT * FROM anatomy_structures WHERE id = :id")
    suspend fun getStructureById(id: String): AnatomyStructureEntity?

    @Query("SELECT * FROM anatomy_structures ORDER BY nameLatin ASC")
    suspend fun getAllStructures(): List<AnatomyStructureEntity>

    @Query(
        """
        SELECT * FROM anatomy_structures
        WHERE nameLatin LIKE '%' || :query || '%'
           OR nameTr LIKE '%' || :query || '%'
           OR synonyms LIKE '%' || :query || '%'
           OR region LIKE '%' || :query || '%'
        ORDER BY nameLatin ASC
        """
    )
    fun searchStructures(query: String): Flow<List<AnatomyStructureEntity>>

    @Query(
        """
        SELECT s.* FROM anatomy_structures s
        INNER JOIN structure_relations r ON s.id = r.targetId
        WHERE r.sourceId = :sourceId
        ORDER BY s.nameLatin ASC
        """
    )
    fun observeRelatedStructures(sourceId: String): Flow<List<AnatomyStructureEntity>>

    @Query("SELECT * FROM structure_relations WHERE sourceId = :sourceId")
    fun observeRelationsForStructure(sourceId: String): Flow<List<StructureRelationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSystems(systems: List<AnatomySystemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStructures(structures: List<AnatomyStructureEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRelations(relations: List<StructureRelationEntity>)
}

@Dao
interface StudyDao {
    // Flashcards
    @Query("SELECT * FROM flashcard_progress")
    fun observeAllProgress(): Flow<List<FlashcardProgressEntity>>

    @Query("SELECT * FROM flashcard_progress WHERE structureId = :structureId")
    suspend fun getProgress(structureId: String): FlashcardProgressEntity?

    @Upsert
    suspend fun upsertProgress(progress: FlashcardProgressEntity)

    // Decks
    @Query("SELECT * FROM decks ORDER BY isBuiltIn DESC, createdAt ASC")
    fun observeDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM deck_items WHERE deckId = :deckId")
    fun observeDeckItems(deckId: String): Flow<List<DeckItemEntity>>

    @Query("SELECT structureId FROM deck_items WHERE deckId = :deckId")
    suspend fun getDeckStructureIds(deckId: String): List<String>

    @Upsert
    suspend fun upsertDeck(deck: DeckEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDeckItem(item: DeckItemEntity)

    @Query("DELETE FROM deck_items WHERE deckId = :deckId AND structureId = :structureId")
    suspend fun removeDeckItem(deckId: String, structureId: String)

    @Query("DELETE FROM decks WHERE id = :deckId AND isBuiltIn = 0")
    suspend fun deleteCustomDeck(deckId: String)

    // Notes & Bookmarks
    @Query("SELECT * FROM user_notes WHERE structureId = :structureId")
    fun observeNote(structureId: String): Flow<UserNoteEntity?>

    @Upsert
    suspend fun upsertNote(note: UserNoteEntity)

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE structureId = :structureId)")
    fun observeIsBookmarked(structureId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE structureId = :structureId")
    suspend fun removeBookmark(structureId: String)

    // Quizzes
    @Query("SELECT * FROM quiz_sessions ORDER BY completedAt DESC LIMIT 50")
    fun observeQuizSessions(): Flow<List<QuizSessionEntity>>

    @Insert
    suspend fun insertQuizSession(session: QuizSessionEntity): Long

    @Insert
    suspend fun insertQuizAnswers(answers: List<QuizAnswerEntity>)

    @Query(
        """
        SELECT DISTINCT structureId FROM quiz_answers
        WHERE isCorrect = 0
        ORDER BY id DESC
        LIMIT 30
        """
    )
    fun observeWrongStructureIds(): Flow<List<String>>
}
