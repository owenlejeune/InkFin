package com.owenlejeune.inkfin.core.domain.model

data class Library(
    val id: String,
    val name: String,
    val collectionType: String? = null
)
