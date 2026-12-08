package com.owenlejeune.inkfin.core.network.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import com.owenlejeune.inkfin.core.domain.model.Book
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "books")
data class JellyfinItemDto(
    @PrimaryKey @SerialName("Id") val id: String,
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
    @Embedded @SerialName("UserData") val userData: JellyfinUserDataDto? = null,
    @Ignore @SerialName("Chapters") val chapters: List<JellyfinChapterDto>? = null,
    @SerialName("Authors") val authors: List<String>? = null,
    @SerialName("Genres") val genres: List<String>? = null,
    @SerialName("Path") val path: String? = null,
    @SerialName("Container") val container: String? = null,
    val coverUrl: String? = null,
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    // Secondary constructor for Room when creating from network/DB with ignored fields
    constructor(
        id: String,
        name: String?,
        serverId: String?,
        type: String?,
        mediaType: String?,
        collectionType: String?,
        overview: String?,
        productionYear: Int?,
        indexNumber: Int?,
        parentIndexNumber: Int?,
        seriesName: String?,
        seriesId: String?,
        pageCount: Int?,
        chapterCount: Int?,
        imageTags: Map<String, String>?,
        backdropImageTags: List<String>?,
        userData: JellyfinUserDataDto?,
        authors: List<String>?,
        genres: List<String>?,
        path: String?,
        container: String?,
        coverUrl: String?,
        lastUpdatedMs: Long
    ) : this(
        id = id,
        name = name,
        serverId = serverId,
        type = type,
        mediaType = mediaType,
        collectionType = collectionType,
        overview = overview,
        productionYear = productionYear,
        indexNumber = indexNumber,
        parentIndexNumber = parentIndexNumber,
        seriesName = seriesName,
        seriesId = seriesId,
        pageCount = pageCount,
        chapterCount = chapterCount,
        imageTags = imageTags,
        backdropImageTags = backdropImageTags,
        userData = userData,
        chapters = null,
        authors = authors,
        genres = genres,
        path = path,
        container = container,
        coverUrl = coverUrl,
        lastUpdatedMs = lastUpdatedMs
    )

    fun toDomainBook(): Book {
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
