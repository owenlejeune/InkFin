package com.owenlejeune.inkfin.core.network.model

import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.ReadingProgress
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JellyfinItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String? = null,
    @SerialName("SortName") val sortName: String? = null,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("ParentId") val parentId: String? = null,
    @SerialName("Etag") val etag: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("IsFolder") val isFolder: Boolean? = null,
    @SerialName("MediaType") val mediaType: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("CommunityRating") val communityRating: Float? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("PageCount") val pageCount: Int? = null,
    @SerialName("ChapterCount") val chapterCount: Int? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String>? = null,
    @SerialName("BackdropImageTags") val backdropImageTags: List<String>? = null,
    @SerialName("UserData") val userData: JellyfinUserDataDto? = null,
    @SerialName("Chapters") val chapters: List<JellyfinChapterDto>? = null,
    @SerialName("Authors") val authors: List<String>? = null,
    @SerialName("Genres") val genres: List<String>? = null,
    @SerialName("Tags") val tags: List<String>? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("MediaSources") val mediaSources: List<JellyfinMediaSourceDto>? = null
) {
    val resolvedPath: String?
        get() = path ?: mediaSources?.firstOrNull()?.path

    val resolvedContainer: String?
        get() = container ?: mediaSources?.firstOrNull()?.container

    val resolvedEtag: String?
        get() = etag ?: mediaSources?.firstOrNull()?.etag

    fun toDomainBook(coverUrl: String? = null, libraryId: String? = null): Book {
        val rawCount = pageCount ?: chapterCount ?: childCount ?: chapters?.size ?: 0
        val positionTicks = userData?.playbackPositionTicks ?: 0L
        val explicitPercentage = userData?.playedPercentage
        val computedPercentage = when {
            explicitPercentage != null && explicitPercentage > 0.0 -> explicitPercentage
            userData?.played == true -> 100.0
            positionTicks > 0L && rawCount > 1 -> {
                val page = ReadingProgress.ticksToPage(positionTicks, rawCount)
                ((page + 1).toDouble() / rawCount.toDouble() * 100.0).coerceIn(0.0, 100.0)
            }
            positionTicks > 0L && (resolvedContainer?.equals("epub", ignoreCase = true) == true ||
                    resolvedPath?.endsWith(".epub", ignoreCase = true) == true) -> {
                (positionTicks.toDouble() / ReadingProgress.EPUB_DURATION_TICKS.toDouble() * 100.0)
                    .coerceIn(0.0, 100.0)
            }
            else -> 0.0
        }

        return Book(
            id = id,
            name = name ?: "Unknown Book",
            overview = overview,
            seriesName = seriesName,
            pageCount = rawCount,
            coverUrl = coverUrl,
            authors = authors ?: emptyList(),
            genres = genres ?: emptyList(),
            tags = tags ?: emptyList(),
            playbackPositionTicks = positionTicks,
            playedPercentage = computedPercentage,
            isPlayed = userData?.played ?: false,
            isFavorite = userData?.isFavorite ?: false,
            libraryId = libraryId ?: parentId,
            parentId = parentId,
            container = resolvedContainer,
            path = resolvedPath,
            etag = resolvedEtag,
            isFolder = isFolder == true || type.equals("Folder", ignoreCase = true) || type.equals("BoxSet", ignoreCase = true),
            sortName = sortName
        )
    }
}
