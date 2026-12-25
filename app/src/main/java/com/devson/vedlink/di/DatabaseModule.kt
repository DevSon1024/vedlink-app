package com.devson.vedlink.di

import android.content.Context
import androidx.room.Room
import com.devson.vedlink.data.local.dao.FolderDao
import com.devson.vedlink.data.local.dao.LinkDao
import com.devson.vedlink.data.local.dao.NoteDao
import com.devson.vedlink.data.local.dao.TagDao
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
            .addMigrations(VedLinkDatabase.MIGRATION_7_8)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideLinkDao(database: VedLinkDatabase): LinkDao = database.linkDao()

    @Provides
    @Singleton
    fun provideFolderDao(database: VedLinkDatabase): FolderDao = database.folderDao()

    @Provides
    @Singleton
    fun provideTagDao(database: VedLinkDatabase): TagDao = database.tagDao()

    @Provides
    @Singleton
    fun provideNoteDao(database: VedLinkDatabase): NoteDao = database.noteDao()
}
