package ru.nyxsed.thetome.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import ru.nyxsed.thetome.core.data.remote.OkHttpOnlineRoomRepository
import ru.nyxsed.thetome.core.data.repository.OnlineSettingsRepositoryImpl
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object OnlineModule {

    @Provides
    @Singleton
    fun provideOnlineRoomRepository(): OnlineRoomRepository = OkHttpOnlineRoomRepository(
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            // notices a dead WebSocket, e.g. after Wi-Fi is lost
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    )

    @Provides
    fun provideOnlineSettingsRepository(impl: OnlineSettingsRepositoryImpl): OnlineSettingsRepository = impl
}
