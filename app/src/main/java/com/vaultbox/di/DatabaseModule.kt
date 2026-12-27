package com.vaultbox.di

import android.content.Context
import androidx.room.Room
import com.vaultbox.data.db.VaultDatabase
import com.vaultbox.data.db.dao.AttachmentDao
import com.vaultbox.data.db.dao.FolderDao
import com.vaultbox.data.db.dao.IdeaDao
import com.vaultbox.data.db.dao.IdeaLinkDao
import com.vaultbox.data.db.dao.ProjectDao
import com.vaultbox.data.db.dao.TagDao
import com.vaultbox.data.db.migration.Migrations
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
    fun provideDatabase(@ApplicationContext context: Context): VaultDatabase =
        Room.databaseBuilder(context, VaultDatabase::class.java, VaultDatabase.NAME)
            .addMigrations(*Migrations.ALL)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .addCallback(VaultDatabase.INBOX_SEED_CALLBACK)
            .build()

    @Provides fun provideProjectDao(db: VaultDatabase): ProjectDao = db.projectDao()
    @Provides fun provideFolderDao(db: VaultDatabase): FolderDao = db.folderDao()
    @Provides fun provideIdeaDao(db: VaultDatabase): IdeaDao = db.ideaDao()
    @Provides fun provideIdeaLinkDao(db: VaultDatabase): IdeaLinkDao = db.ideaLinkDao()
    @Provides fun provideTagDao(db: VaultDatabase): TagDao = db.tagDao()
    @Provides fun provideAttachmentDao(db: VaultDatabase): AttachmentDao = db.attachmentDao()
}
