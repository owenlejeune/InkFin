package com.owenlejeune.inkfin.core.data.usecase

import com.owenlejeune.inkfin.core.data.repository.AuthRepository

class ValidateSessionUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Boolean {
        return authRepository.validateSession()
    }
}
