package com.owenlejeune.inkfin.core.network.model

import com.owenlejeune.inkfin.core.domain.model.Book
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JellyfinItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String? = null,
    @SerialName("ServerId") val serverId: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("MediaType") val mediaType: String? = null,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("PageCount") val pageCount: Int? = null,
    @SerialName("ChapterCount") val chapterCount: Int? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String>? = null,
    @SerialName("BackdropImageTags") val backdropImageTags: List<String>? = null,
    @SerialName("UserData") val userData: JellyfinUserDataDto? = null,
    @SerialName("Chapters") val chapters: List<JellyfinChapterDto>? = null,
    @SerialName("Authors") val authors: List<String>? = null,
    @SerialName("Genres") val genres: List<String>? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("Container") val container: String? = null
) {
    fun toDomainBook(coverUrl: String? = null): Book {
        return Book(
            id = id,
            name = name ?: "Unknown Book",
            overview = overview,
            seriesName = seriesName,
            pageCount = pageCount ?: chapterCount ?: 1,
            coverUrl = coverUrl,
            authors = authors ?: emptyList(),
            genres = genres ?: emptyList(),
            playbackPositionTicks = userData?.playbackPositionTicks ?: 0L,
            playedPercentage = userData?.playedPercentage ?: 0.0,
            isFavorite = userData?.isFavorite ?: false
        )
    }
}
