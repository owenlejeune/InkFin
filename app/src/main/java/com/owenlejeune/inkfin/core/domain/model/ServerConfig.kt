package com.owenlejeune.inkfin.core.domain.model

data class ServerConfig(
    val serverUrl: String = "",
    val username: String = "",
    val token: String? = null,
    val userId: String? = null
)
