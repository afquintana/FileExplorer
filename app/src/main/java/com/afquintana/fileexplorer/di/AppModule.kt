package com.afquintana.fileexplorer.di

import android.content.Context
import android.content.SharedPreferences
import com.afquintana.fileexplorer.data.repository.SafFileExplorerRepository
import com.afquintana.fileexplorer.domain.repository.FileExplorerRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindFileExplorerRepository(
        repository: SafFileExplorerRepository,
    ): FileExplorerRepository
}

@Module
@InstallIn(SingletonComponent::class)
object PreferencesModule {
    @Provides
    @Singleton
    fun provideSharedPreferences(
        @ApplicationContext context: Context,
    ): SharedPreferences {
        return context.getSharedPreferences("file_explorer_preferences", Context.MODE_PRIVATE)
    }
}
