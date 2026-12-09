package com.owenlejeune.inkfin.core.data.usecase

import com.owenlejeune.inkfin.core.data.model.ComicPage
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepository

class LoadComicPagesUseCase(
    private val readerRepository: BookReaderRepository
) {
    suspend operator fun invoke(bookId: String, totalPages: Int): Result<List<ComicPage>> {
        return readerRepository.getComicPages(bookId, totalPages)
    }
}
