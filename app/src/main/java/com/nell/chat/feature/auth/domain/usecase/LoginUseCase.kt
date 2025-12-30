package com.nell.chat.feature.auth.domain.usecase

import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.model.User
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(key: String): Resource<User> {
        if (key.isBlank() || key.length < 6) {
            return Resource.Error("Ключ должен быть не короче 6 символов")
        }
        
        return authRepository.loginWithKey(key.trim())
    }
}
