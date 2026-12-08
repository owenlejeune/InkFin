package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.domain.model.ServerConfig
import com.owenlejeune.inkfin.core.domain.repository.AuthRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import kotlinx.coroutines.flow.Flow

class AuthRepositoryImpl(
    private val apiService: JellyfinApiService,
    private val preferencesRepository: UserPreferencesRepository
) : AuthRepository {

    override val serverConfigFlow: Flow<ServerConfig> = preferencesRepository.serverConfigFlow

    override suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String
    ): Result<ServerConfig> {
        return runCatching {
            val tempConfig = JellyfinConfig(serverUrl = serverUrl)
            val authResponse = apiService.authenticate(tempConfig, username, password)
            val token = authResponse.accessToken ?: throw IllegalStateException("Server returned null access token")
            val userId = authResponse.user?.id ?: throw IllegalStateException("Server returned null user ID")

            val formattedUrl = tempConfig.getFormattedServerUrl()
            preferencesRepository.saveServerConfig(
                serverUrl = formattedUrl,
                username = username,
                token = token,
                userId = userId
            )

            ServerConfig(
                serverUrl = formattedUrl,
                username = username,
                token = token,
                userId = userId
            )
        }
    }

    override suspend fun logout() {
        preferencesRepository.clearAuth()
    }
}
