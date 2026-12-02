package ru.nyxsed.thetome.core.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.nyxsed.thetome.core.data.repository.AppSettingsRepositoryImpl
import ru.nyxsed.thetome.core.data.repository.GameStateRepositoryImpl
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindGameStateRepository(
        impl : GameStateRepositoryImpl
    ) : GameStateRepository

    @Binds
    abstract fun bindAppSettingsRepository(
        impl: AppSettingsRepositoryImpl
    ): AppSettingsRepository
}