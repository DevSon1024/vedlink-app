package com.devson.vedlink.di

import android.content.Context
import androidx.room.Room
import com.devson.vedlink.data.local.dao.*
import com.devson.vedlink.data.local.database.VedLinkDatabase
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
    fun provideVedLinkDatabase(
        @ApplicationContext context: Context
    ): VedLinkDatabase {
        return Room.databaseBuilder(
            context,
            VedLinkDatabase::class.java,
            VedLinkDatabase.DATABASE_NAME
        )
            .addMigrations(
                VedLinkDatabase.MIGRATION_1_2,
                VedLinkDatabase.MIGRATION_2_3,
                VedLinkDatabase.MIGRATION_3_4,
                VedLinkDatabase.MIGRATION_4_5,
                VedLinkDatabase.MIGRATION_5_6,
                VedLinkDatabase.MIGRATION_6_7
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideLinkDao(database: VedLinkDatabase): LinkDao {
        return database.linkDao()
    }

    @Provides
    @Singleton
    fun provideFolderDao(database: VedLinkDatabase): FolderDao {
        return database.folderDao()
    }

    @Provides
    @Singleton
    fun provideSearchTopicDao(database: VedLinkDatabase): SearchTopicDao {
        return database.searchTopicDao()
    }

    @Provides
    @Singleton
    fun provideNoteDao(database: VedLinkDatabase): NoteDao {
        return database.noteDao()
    }

    @Provides
    @Singleton
    fun provideTagDao(database: VedLinkDatabase): TagDao {
        return database.tagDao()
    }

    @Provides
    @Singleton
    fun provideAttachmentDao(database: VedLinkDatabase): AttachmentDao {
        return database.attachmentDao()
    }
}
