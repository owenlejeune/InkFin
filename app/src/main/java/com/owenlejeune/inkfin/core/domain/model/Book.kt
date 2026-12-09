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
    val tags: List<String> = emptyList(),
    val playbackPositionTicks: Long = 0L,
    val playedPercentage: Double = 0.0,
    val isPlayed: Boolean = false,
    val isFavorite: Boolean = false,
    val libraryId: String? = null,
    val parentId: String? = null,
    val container: String? = null,
    val path: String? = null,
    val etag: String? = null,
    val isFolder: Boolean = false,
    val sortName: String? = null
) {
    val effectiveSortName: String
        get() = sortName?.takeIf { it.isNotBlank() } ?: name

    val fileExtension: String
        get() {
            val fromContainer = container?.trim()?.trimStart('.')?.lowercase()
            if (!fromContainer.isNullOrEmpty()) return fromContainer
            val cleanPath = path?.trim() ?: ""
            return if (cleanPath.contains('.')) {
                cleanPath.substringAfterLast('.', "").lowercase()
            } else {
                ""
            }
        }


    val isInProgress: Boolean
        get() = !isPlayed && (playbackPositionTicks > 0L || (playedPercentage > 0.0 && playedPercentage < 100.0))
}
