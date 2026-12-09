package com.owenlejeune.inkfin.core.data.model

data class CollectionItem(
    val id: String,
    val name: String,
    val unplayedCount: Int = 0,
    val coverUrl: String? = null
)
