package com.example.autoclicker.di

import android.content.Context
import androidx.room.Room
import com.example.autoclicker.data.local.AppDatabase
import com.example.autoclicker.data.local.AutoClickConfigDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "auto_click.db",
    ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideAutoClickConfigDao(database: AppDatabase): AutoClickConfigDao =
        database.autoClickConfigDao()

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}

