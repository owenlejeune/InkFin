package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BookCache {
    private val _books = MutableStateFlow<List<Book>>(emptyList())
    val books: Flow<List<Book>> = _books.asStateFlow()

    fun getById(id: String): Book? = _books.value.find { it.id == id }

    fun setBooks(books: List<Book>) {
        _books.value = books
    }

    fun upsertBook(book: Book) {
        _books.update { current ->
            val index = current.indexOfFirst { it.id == book.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, book) }
            } else {
                current
            }
        }
    }

    fun updateReadingProgress(id: String, positionTicks: Long, playedPercentage: Double) {
        _books.update { current ->
            current.map { book ->
                if (book.id == id) {
                    book.copy(
                        playbackPositionTicks = positionTicks,
                        playedPercentage = playedPercentage
                    )
                } else {
                    book
                }
            }
        }
    }
}
