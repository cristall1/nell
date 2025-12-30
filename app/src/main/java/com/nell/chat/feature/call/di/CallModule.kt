package com.nell.chat.feature.call.di

import com.nell.chat.core.signaling.SignalingManager
import com.nell.chat.feature.call.domain.CallManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for Call/WebRTC dependencies.
 * 
 * Note: WebRTCClient is NOT provided here because it requires callbacks
 * that are set up in CallScreen composable. It's created locally.
 * 
 * SignalingManager is the global singleton that handles Socket.IO.
 * CallManager is the high-level abstraction for call management.
 */
@Module
@InstallIn(SingletonComponent::class)
object CallModule {
    
    @Provides
    @Singleton
    fun provideSignalingManager(): SignalingManager {
        return SignalingManager()
    }
    
    @Provides
    @Singleton
    fun provideCallManager(signalingManager: SignalingManager): CallManager {
        return CallManager(signalingManager)
    }
}
