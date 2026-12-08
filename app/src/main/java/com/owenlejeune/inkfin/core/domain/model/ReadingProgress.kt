package com.owenlejeune.inkfin.core.domain.model

data class ReadingProgress(
    val bookId: String,
    val currentPage: Int,
    val totalPages: Int,
    val positionTicks: Long,
    val isCompleted: Boolean = false
)
