package com.nell.chat.feature.chat.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.nell.chat.core.network.ApiService
import com.nell.chat.core.network.SocketManager
import com.nell.chat.feature.chat.data.repository.ChatRepositoryImpl
import com.nell.chat.feature.chat.domain.repository.ChatRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ChatModule {
    
    @Provides
    @Singleton
    fun provideSocketManager(): SocketManager {
        return SocketManager()
    }
    
    @Provides
    @Singleton
    fun provideChatRepository(
        apiService: ApiService,
        dataStore: DataStore<Preferences>,
        socketManager: SocketManager,
        @ApplicationContext context: Context
    ): ChatRepository {
        return ChatRepositoryImpl(apiService, dataStore, socketManager, context)
    }
}
