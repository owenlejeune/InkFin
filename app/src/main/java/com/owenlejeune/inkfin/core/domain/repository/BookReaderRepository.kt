package com.owenlejeune.inkfin.core.domain.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import kotlinx.coroutines.flow.Flow

interface BookReaderRepository {
    fun getBookDetails(bookId: String): Flow<Result<Book>>
    suspend fun getComicPages(bookId: String, totalPages: Int): Result<List<ComicPage>>
    suspend fun saveReadingProgress(bookId: String, currentPage: Int, totalPages: Int): Result<Unit>
}
