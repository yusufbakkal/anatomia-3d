package com.anatomi.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.anatomi.app.data.local.dao.AnatomyDao
import com.anatomi.app.data.local.dao.AnatomyNodeDao
import com.anatomi.app.data.local.dao.StudyDao
import com.anatomi.app.data.local.entity.AnatomyNodeEntity
import com.anatomi.app.data.local.entity.AnatomyNodeFtsEntity
import com.anatomi.app.data.local.entity.AnatomyStructureEntity
import com.anatomi.app.data.local.entity.AnatomySystemEntity
import com.anatomi.app.data.local.entity.BookmarkEntity
import com.anatomi.app.data.local.entity.DeckEntity
import com.anatomi.app.data.local.entity.DeckItemEntity
import com.anatomi.app.data.local.entity.FlashcardProgressEntity
import com.anatomi.app.data.local.entity.QuizAnswerEntity
import com.anatomi.app.data.local.entity.QuizSessionEntity
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import com.anatomi.app.data.local.entity.StructureRelationEntity
import com.anatomi.app.data.local.entity.UserNoteEntity

@Database(
    entities = [
        AnatomySystemEntity::class,
        AnatomyStructureEntity::class,
        StructureRelationEntity::class,
        FlashcardProgressEntity::class,
        DeckEntity::class,
        DeckItemEntity::class,
        UserNoteEntity::class,
        BookmarkEntity::class,
        QuizSessionEntity::class,
        QuizAnswerEntity::class,
        AnatomyNodeEntity::class,
        AnatomyNodeFtsEntity::class,
        SavedBookmarkEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class AnatomiDatabase : RoomDatabase() {
    abstract fun anatomyDao(): AnatomyDao
    abstract fun studyDao(): StudyDao
    abstract fun anatomyNodeDao(): AnatomyNodeDao
}
