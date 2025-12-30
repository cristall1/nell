package com.nell.chat.feature.auth.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.nell.chat.core.network.ApiService
import com.nell.chat.feature.auth.data.repository.AuthRepositoryImpl
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AuthModule {
    
    @Provides
    @Singleton
    fun provideAuthRepository(
        apiService: ApiService,
        dataStore: DataStore<Preferences>
    ): AuthRepository {
        return AuthRepositoryImpl(apiService, dataStore)
    }
}
