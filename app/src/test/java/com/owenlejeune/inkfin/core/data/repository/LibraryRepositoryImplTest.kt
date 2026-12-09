package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import com.owenlejeune.inkfin.core.network.model.JellyfinMediaSourceDto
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

    @Test
    fun bookCache_promotesInProgressToResumeAndRemovesWhenCompleted() = runBlocking {
        val cache = BookCache()
        val book1 = Book(id = "b1", name = "Saga Vol. 1", pageCount = 20)
        val book2 = Book(id = "b2", name = "Dune", pageCount = 50)
        cache.setBooks(listOf(book1, book2))

        cache.updateReadingProgress(
            id = "b1",
            positionTicks = 50_000L,
            playedPercentage = 30.0,
            totalPages = 20,
            isPlayed = false
        )

        val resumeAfterStart = cache.resumeBooks.first()
        assertEquals(1, resumeAfterStart.size)
        assertEquals("b1", resumeAfterStart.first().id)
        assertTrue(resumeAfterStart.first().isInProgress)

        cache.updateReadingProgress(
            id = "b1",
            positionTicks = 190_000L,
            playedPercentage = 100.0,
            totalPages = 20,
            isPlayed = true
        )

        val resumeAfterFinish = cache.resumeBooks.first()
        assertTrue(resumeAfterFinish.isEmpty())
        assertFalse(cache.getById("b1")!!.isInProgress)
    }

    @Test
    fun bookCache_upsertDoesNotClobberInProgressBookWithStaleZeroTicks() = runBlocking {
        val cache = BookCache()
        val inProgressBook = Book(
            id = "b1",
            name = "Saga Vol. 1",
            pageCount = 24,
            playbackPositionTicks = 60_000L,
            playedPercentage = 29.0,
            isPlayed = false
        )
        cache.setLibrarySnapshot(books = listOf(inProgressBook), resumeBooks = listOf(inProgressBook))

        // Simulate a stale server response returning 0 ticks before remote UserData catches up
        val staleRemoteBook = inProgressBook.copy(
            playbackPositionTicks = 0L,
            playedPercentage = 0.0,
            isPlayed = false
        )
        cache.upsertBook(staleRemoteBook)

        val resumeAfterUpsert = cache.resumeBooks.first()
        assertEquals(1, resumeAfterUpsert.size)
        assertEquals(60_000L, resumeAfterUpsert.first().playbackPositionTicks)
        assertEquals(29.0, resumeAfterUpsert.first().playedPercentage, 0.01)
    }
}
