package com.owenlejeune.inkfin.core.domain.model

data class EpubChapter(
    val index: Int,
    val title: String,
    val body: String
)

sealed interface BookContent {
    val totalUnits: Int

    data class ImagePages(
        val pages: List<ComicPage>
    ) : BookContent {
        override val totalUnits: Int get() = pages.size
    }

    data class ReflowableEpub(
        val chapters: List<EpubChapter>
    ) : BookContent {
        override val totalUnits: Int get() = chapters.size
    }
}
