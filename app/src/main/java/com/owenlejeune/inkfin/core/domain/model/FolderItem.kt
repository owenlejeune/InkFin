package com.owenlejeune.inkfin.core.domain.model

data class FolderItem(
    val id: String,
    val name: String,
    val isFolder: Boolean,
    val unplayedCount: Int = 0,
    val coverUrl: String? = null,
    val book: Book? = null
)
