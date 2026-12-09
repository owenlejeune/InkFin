package com.owenlejeune.inkfin.core.data.model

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

    val displayAuthor: String
        get() = if (authors.isNotEmpty()) {
            authors.joinToString(", ")
        } else {
            seriesName ?: ""
        }

    val progressFraction: Float
        get() = when {
            playedPercentage > 0.0 -> (playedPercentage / 100.0).toFloat().coerceIn(0.04f, 1f)
            playbackPositionTicks > 0L -> 0.05f
            else -> 0f
        }

    val displayProgressPercent: Int
        get() = if (playedPercentage > 0.0) {
            playedPercentage.toInt().coerceIn(1, 100)
        } else if (playbackPositionTicks > 0L) {
            1
        } else {
            0
        }
}
