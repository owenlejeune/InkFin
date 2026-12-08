package com.owenlejeune.inkfin.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JellyfinAuthResponse(
    @SerialName("AccessToken") val accessToken: String? = null,
    @SerialName("User") val user: JellyfinUserDto? = null,
    @SerialName("ServerId") val serverId: String? = null
)
