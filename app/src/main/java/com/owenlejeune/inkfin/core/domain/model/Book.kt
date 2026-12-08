package com.owenlejeune.inkfin.core.domain.model

data class Book(
    val id: String,
    val name: String,
    val overview: String? = null,
    val seriesName: String? = null,
    val pageCount: Int = 0,
    val coverUrl: String? = null,
    val authors: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val playbackPositionTicks: Long = 0L,
    val playedPercentage: Double = 0.0,
    val isFavorite: Boolean = false
)
