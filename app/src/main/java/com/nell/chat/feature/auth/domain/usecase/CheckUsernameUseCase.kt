package com.nell.chat.feature.auth.domain.usecase

import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import kotlinx.coroutines.delay
import javax.inject.Inject

class CheckUsernameUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(username: String): Resource<Boolean> {
        val cleanUsername = username.lowercase().trim()
        
        // Validate format first
        if (cleanUsername.length < 3) {
            return Resource.Error("Минимум 3 символа")
        }
        if (cleanUsername.length > 20) {
            return Resource.Error("Максимум 20 символов")
        }
        if (!cleanUsername.matches(Regex("^[a-z0-9_]+$"))) {
            return Resource.Error("Только буквы, цифры и _")
        }
        
        // Debounce - add small delay for real-time check
        delay(300)
        
        return authRepository.checkUsernameAvailability(cleanUsername)
    }
}
