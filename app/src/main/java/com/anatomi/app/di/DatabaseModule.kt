package com.anatomi.app.di

import android.content.Context
import androidx.room.Room
import com.anatomi.app.data.local.AnatomiDatabase
import com.anatomi.app.data.local.dao.AnatomyDao
import com.anatomi.app.data.local.dao.AnatomyNodeDao
import com.anatomi.app.data.local.dao.StudyDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AnatomiDatabase =
        Room.databaseBuilder(
            context,
            AnatomiDatabase::class.java,
            "anatomi.db"
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideAnatomyDao(database: AnatomiDatabase): AnatomyDao = database.anatomyDao()

    @Provides
    fun provideStudyDao(database: AnatomiDatabase): StudyDao = database.studyDao()

    @Provides
    fun provideAnatomyNodeDao(database: AnatomiDatabase): AnatomyNodeDao = database.anatomyNodeDao()
}
