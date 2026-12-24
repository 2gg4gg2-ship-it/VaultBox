package com.vaultbox.app.di

import android.content.Context
import androidx.room.Room
import com.vaultbox.app.data.local.MIGRATION_1_2
import com.vaultbox.app.data.local.VaultBoxDatabase
import com.vaultbox.app.data.local.dao.FolderDao
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ItemDao
import com.vaultbox.app.data.local.dao.ProjectDao
import com.vaultbox.app.data.local.dao.SearchDao
import com.vaultbox.app.data.local.dao.TagDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VaultBoxDatabase =
        Room.databaseBuilder(context, VaultBoxDatabase::class.java, VaultBoxDatabase.NAME)
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides fun provideProjectDao(db: VaultBoxDatabase): ProjectDao = db.projectDao()
    @Provides fun provideFolderDao(db: VaultBoxDatabase): FolderDao = db.folderDao()
    @Provides fun provideIdeaDao(db: VaultBoxDatabase): IdeaDao = db.ideaDao()
    @Provides fun provideItemDao(db: VaultBoxDatabase): ItemDao = db.itemDao()
    @Provides fun provideTagDao(db: VaultBoxDatabase): TagDao = db.tagDao()
    @Provides fun provideSearchDao(db: VaultBoxDatabase): SearchDao = db.searchDao()

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}
