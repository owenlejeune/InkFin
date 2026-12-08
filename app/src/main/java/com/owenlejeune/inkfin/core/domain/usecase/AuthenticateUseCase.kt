package com.owenlejeune.inkfin.core.domain.usecase

import com.owenlejeune.inkfin.core.domain.model.ServerConfig
import com.owenlejeune.inkfin.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow

class AuthenticateUseCase(
    private val authRepository: AuthRepository
) {
    val serverConfigFlow: Flow<ServerConfig> = authRepository.serverConfigFlow

    suspend operator fun invoke(serverUrl: String, username: String, password: String): Result<ServerConfig> {
        return authRepository.authenticate(serverUrl, username, password)
    }

    suspend fun logout() {
        authRepository.logout()
    }
}
