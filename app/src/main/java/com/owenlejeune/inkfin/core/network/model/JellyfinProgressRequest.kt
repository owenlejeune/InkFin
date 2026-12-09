package com.owenlejeune.inkfin.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JellyfinPlaybackStartRequest(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String = itemId,
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("IsPaused") val isPaused: Boolean = false
)

@Serializable
data class JellyfinProgressRequest(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String = itemId,
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("IsMuted") val isMuted: Boolean = false
)

@Serializable
data class JellyfinPlaybackStopRequest(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String = itemId,
    @SerialName("PositionTicks") val positionTicks: Long = 0L
)

@Serializable
data class JellyfinUpdateUserDataRequest(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long,
    @SerialName("PlayedPercentage") val playedPercentage: Double,
    @SerialName("Played") val played: Boolean
)
