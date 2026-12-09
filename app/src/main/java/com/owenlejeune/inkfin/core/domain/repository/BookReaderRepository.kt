package com.owenlejeune.inkfin.core.domain.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.BookContent
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import kotlinx.coroutines.flow.Flow

interface BookReaderRepository {
    fun getBookDetails(bookId: String): Flow<Result<Book>>
    suspend fun loadBookContent(
        bookId: String,
        onDownloadProgress: ((Float) -> Unit)? = null
    ): Result<BookContent>
    suspend fun getComicPages(bookId: String, totalPages: Int): Result<List<ComicPage>>
    suspend fun startReadingSession(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean = false
    ): Result<Unit>
    suspend fun saveReadingProgress(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean = false
    ): Result<Unit>
    suspend fun stopReadingSession(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean = false
    ): Result<Unit>
    suspend fun setFavorite(bookId: String, isFavorite: Boolean): Result<Unit>
}
