package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.client.JellyfinApiService
import com.owenlejeune.inkfin.core.client.JellyfinConfig
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.model.ServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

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

    override suspend fun validateSession(): Boolean {
        val serverConfig = preferencesRepository.serverConfigFlow.first()
        val token = serverConfig.token
        val userId = serverConfig.userId
        val serverUrl = serverConfig.serverUrl

        if (token.isNullOrEmpty() || userId.isNullOrEmpty() || serverUrl.isBlank()) {
            return false
        }

        val config = JellyfinConfig(
            serverUrl = serverUrl,
            accessToken = token,
            userId = userId
        )

        return runCatching {
            apiService.getUserLibraries(config)
        }.isSuccess
    }

    override suspend fun logout() {
        preferencesRepository.clearAuth()
    }
}
