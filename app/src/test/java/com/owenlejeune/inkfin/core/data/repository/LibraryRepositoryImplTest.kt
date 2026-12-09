package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.client.model.JellyfinItemDto
import com.owenlejeune.inkfin.core.client.model.JellyfinMediaSourceDto
import com.owenlejeune.inkfin.core.data.model.Book
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRepositoryImplTest {

    @Test
    fun filterBookLibraries_keepsOnlyBooksAndComics() {
        val items = listOf(
            JellyfinItemDto(id = "1", name = "Movies", collectionType = "movies"),
            JellyfinItemDto(id = "2", name = "My Books", collectionType = "books"),
            JellyfinItemDto(id = "3", name = "Comics Library", collectionType = "comics"),
            JellyfinItemDto(id = "4", name = "TV Shows", collectionType = "tvshows"),
            JellyfinItemDto(id = "5", name = "Graphic Novels", collectionType = null)
        )

        val filtered = items.filter { LibraryRepositoryImpl.isBookCollectionView(it) }

        assertEquals(3, filtered.size)
        assertEquals(listOf("2", "3", "5"), filtered.map { it.id })
    }

    @Test
    fun filterBookItems_filtersOutFoldersAndNonBookMedia_andReadsMediaSources() {
        val items = listOf(
            JellyfinItemDto(id = "1", name = "Inception", type = "Movie", path = "/movies/Inception.mkv"),
            JellyfinItemDto(id = "2", name = "Dune", type = "Book", container = "epub", path = "/books/Dune.epub"),
            JellyfinItemDto(id = "3", name = "Breaking Bad", type = "Series", path = "/tv/Breaking Bad"),
            JellyfinItemDto(id = "4", name = "The Hobbit Audiobook", type = "AudioBook", container = "m4b"),
            JellyfinItemDto(id = "5", name = "Watchmen #1", type = "Book", container = "cbz", path = "/comics/Watchmen.cbz"),
            JellyfinItemDto(id = "6", name = "Family Photo", type = "Photo", path = "/photos/pic.jpg"),
            JellyfinItemDto(id = "7", name = "Marvel Folder", type = "Folder", isFolder = true, path = "/comics/Marvel"),
            JellyfinItemDto(
                id = "8",
                name = "MediaSource PDF",
                mediaSources = listOf(JellyfinMediaSourceDto(container = "pdf", path = "/books/Guide.pdf"))
            )
        )

        val filtered = items.filter { LibraryRepositoryImpl.isSupportedBookItem(it) }

        assertEquals(3, filtered.size)
        assertEquals(listOf("2", "5", "8"), filtered.map { it.id })
    }
}
