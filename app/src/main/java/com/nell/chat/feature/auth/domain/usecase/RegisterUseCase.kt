package com.nell.chat.feature.auth.domain.usecase

import com.nell.chat.core.util.Resource
import com.nell.chat.feature.auth.domain.model.User
import com.nell.chat.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class RegisterUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(
        username: String,
        password: String,
        confirmPassword: String,
        displayName: String
    ): Resource<User> {
        // Validate username
        val cleanUsername = username.lowercase().trim()
        if (cleanUsername.isBlank()) {
            return Resource.Error("Имя пользователя не может быть пустым")
        }
        if (cleanUsername.length < 3) {
            return Resource.Error("Имя пользователя должно содержать минимум 3 символа")
        }
        if (cleanUsername.length > 20) {
            return Resource.Error("Имя пользователя должно содержать максимум 20 символов")
        }
        if (!cleanUsername.matches(Regex("^[a-z0-9_]+$"))) {
            return Resource.Error("Имя пользователя может содержать только буквы, цифры и _")
        }
        
        // Validate password
        if (password.length < 6) {
            return Resource.Error("Пароль должен содержать минимум 6 символов")
        }
        if (password != confirmPassword) {
            return Resource.Error("Пароли не совпадают")
        }
        
        // Validate display name
        val cleanDisplayName = displayName.trim().ifBlank { cleanUsername }
        
        // Check username availability
        val availabilityResult = authRepository.checkUsernameAvailability(cleanUsername)
        if (availabilityResult is Resource.Error) {
            return Resource.Error(availabilityResult.message ?: "Ошибка проверки имени")
        }
        if (availabilityResult.data == false) {
            return Resource.Error("Это имя пользователя уже занято")
        }
        
        return authRepository.register(cleanUsername, password, cleanDisplayName)
    }
}
