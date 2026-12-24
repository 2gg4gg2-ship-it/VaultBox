package com.vaultbox.app.di

import android.content.Context
import com.vaultbox.app.data.local.db.VaultBoxDatabase
import com.vaultbox.app.data.local.dao.IdeaDao
import com.vaultbox.app.data.local.dao.ProjectDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Singleton
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VaultBoxDatabase =
        VaultBoxDatabase.build(context)

    @Provides
    fun provideProjectDao(db: VaultBoxDatabase): ProjectDao = db.projectDao()

    @Provides
    fun provideIdeaDao(db: VaultBoxDatabase): IdeaDao = db.ideaDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
}
