package com.anatomi.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "anatomy_systems")
data class AnatomySystemEntity(
    @PrimaryKey val id: String,
    val nameLatin: String,
    val nameTr: String,
    val description: String,
    val colorHex: String,
    val sortOrder: Int
)

@Entity(
    tableName = "anatomy_structures",
    foreignKeys = [
        ForeignKey(
            entity = AnatomySystemEntity::class,
            parentColumns = ["id"],
            childColumns = ["systemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("systemId"), Index("region"), Index("nameLatin")]
)
data class AnatomyStructureEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "structure_relations",
    primaryKeys = ["sourceId", "targetId", "relationType"],
    indices = [Index("sourceId"), Index("targetId")]
)
data class StructureRelationEntity(
    val sourceId: String,
    val targetId: String,
    val relationType: String,
    val note: String = ""
)

@Entity(
    tableName = "flashcard_progress",
    foreignKeys = [
        ForeignKey(
            entity = AnatomyStructureEntity::class,
            parentColumns = ["id"],
            childColumns = ["structureId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FlashcardProgressEntity(
    @PrimaryKey val structureId: String,
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val nextReviewAt: Long = 0L,
    val lastRating: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "deck_items",
    primaryKeys = ["deckId", "structureId"],
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AnatomyStructureEntity::class,
            parentColumns = ["id"],
            childColumns = ["structureId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId"), Index("structureId")]
)
data class DeckItemEntity(
    val deckId: String,
    val structureId: String
)

@Entity(tableName = "user_notes")
data class UserNoteEntity(
    @PrimaryKey val structureId: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val structureId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quiz_sessions")
data class QuizSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val systemFilter: String?,
    val totalQuestions: Int,
    val correctAnswers: Int,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "quiz_answers",
    foreignKeys = [
        ForeignKey(
            entity = QuizSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId"), Index("structureId")]
)
data class QuizAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val structureId: String,
    val isCorrect: Boolean,
    val userAnswer: String,
    val correctAnswer: String
)
