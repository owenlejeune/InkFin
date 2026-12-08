package com.owenlejeune.inkfin.core.domain.usecase

import com.owenlejeune.inkfin.core.domain.model.ComicPage
import com.owenlejeune.inkfin.core.domain.repository.BookReaderRepository

class LoadComicPagesUseCase(
    private val readerRepository: BookReaderRepository
) {
    suspend operator fun invoke(bookId: String, totalPages: Int): Result<List<ComicPage>> {
        return readerRepository.getComicPages(bookId, totalPages)
    }
}
