package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.data.model.ServerConfig
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val serverConfigFlow: Flow<ServerConfig>
    suspend fun authenticate(serverUrl: String, username: String, password: String): Result<ServerConfig>
    suspend fun validateSession(): Boolean
    suspend fun logout()
}
