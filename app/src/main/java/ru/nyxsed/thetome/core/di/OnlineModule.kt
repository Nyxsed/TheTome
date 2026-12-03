package ru.nyxsed.thetome.core.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import ru.nyxsed.thetome.core.data.AndroidRoleCardFactory
import ru.nyxsed.thetome.core.data.remote.OkHttpOnlineRoomRepository
import ru.nyxsed.thetome.core.data.repository.OnlineSettingsRepositoryImpl
import ru.nyxsed.thetome.core.domain.online.OnlineSession
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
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

    @Provides
    fun provideRoleCardFactory(impl: AndroidRoleCardFactory): RoleCardFactory = impl

    // Created on first use and lives as long as the app: screens come and go, the connection stays
    @Provides
    @Singleton
    fun provideOnlineSession(
        games: GameStateRepository,
        rooms: OnlineRoomRepository,
        settings: OnlineSettingsRepository,
        cards: RoleCardFactory,
    ): OnlineSession = OnlineSession(games, rooms, settings, cards, CoroutineScope(SupervisorJob() + Dispatchers.Default))
}
