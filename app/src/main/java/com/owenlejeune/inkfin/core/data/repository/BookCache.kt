package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BookCache {
    private val _books = MutableStateFlow<List<Book>>(emptyList())
    val books: Flow<List<Book>> = _books.asStateFlow()

    private val _resumeBooks = MutableStateFlow<List<Book>>(emptyList())
    val resumeBooks: Flow<List<Book>> = _resumeBooks.asStateFlow()

    val currentBooks: List<Book> get() = _books.value
    val currentResumeBooks: List<Book> get() = _resumeBooks.value

    fun getById(id: String): Book? =
        _resumeBooks.value.find { it.id == id } ?: _books.value.find { it.id == id }

    fun setLibrarySnapshot(books: List<Book>, resumeBooks: List<Book>) {
        _resumeBooks.value = resumeBooks
        _books.value = books
    }

    fun setBooks(books: List<Book>) {
        _books.value = books
    }

    fun setResumeBooks(books: List<Book>) {
        _resumeBooks.value = books
    }

    fun upsertBook(book: Book) {
        val existing = getById(book.id)
        // Never clobber known active reading progress with a stale 0-tick remote response unless marked played
        val merged = if (existing != null && existing.isInProgress && !book.isPlayed && !book.isInProgress) {
            book.copy(
                playbackPositionTicks = existing.playbackPositionTicks,
                playedPercentage = existing.playedPercentage,
                pageCount = if (book.pageCount > 0) book.pageCount else existing.pageCount
            )
        } else {
            book
        }

        _books.update { current ->
            val index = current.indexOfFirst { it.id == merged.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, merged) }
            } else {
                current
            }
        }
        _resumeBooks.update { current ->
            val index = current.indexOfFirst { it.id == merged.id }
            when {
                merged.isInProgress && index >= 0 -> current.toMutableList().apply { set(index, merged) }
                merged.isInProgress -> listOf(merged) + current
                index >= 0 -> current.filterNot { it.id == merged.id }
                else -> current
            }
        }
    }

    fun updatePageCount(id: String, pageCount: Int) {
        if (pageCount <= 0) return
        _books.update { current ->
            current.map { if (it.id == id) it.copy(pageCount = pageCount) else it }
        }
        _resumeBooks.update { current ->
            current.map { if (it.id == id) it.copy(pageCount = pageCount) else it }
        }
    }

    fun updateReadingProgress(
        id: String,
        positionTicks: Long,
        playedPercentage: Double,
        totalPages: Int = 0,
        isPlayed: Boolean = false
    ) {
        var updatedBook: Book? = null
        _books.update { current ->
            current.map { book ->
                if (book.id == id) {
                    book.copy(
                        playbackPositionTicks = positionTicks,
                        playedPercentage = playedPercentage,
                        pageCount = if (totalPages > 0) totalPages else book.pageCount,
                        isPlayed = isPlayed
                    ).also { updatedBook = it }
                } else {
                    book
                }
            }
        }

        val candidate = updatedBook ?: _resumeBooks.value.find { it.id == id }?.let { book ->
            book.copy(
                playbackPositionTicks = positionTicks,
                playedPercentage = playedPercentage,
                pageCount = if (totalPages > 0) totalPages else book.pageCount,
                isPlayed = isPlayed
            )
        }

        if (candidate != null) {
            _resumeBooks.update { current ->
                val withoutCandidate = current.filterNot { it.id == id }
                if (candidate.isInProgress) {
                    listOf(candidate) + withoutCandidate
                } else {
                    withoutCandidate
                }
            }
        }
    }

    fun clear() {
        _books.value = emptyList()
        _resumeBooks.value = emptyList()
    }
}
