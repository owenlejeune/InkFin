package com.owenlejeune.inkfin.core.domain.usecase

import com.owenlejeune.inkfin.core.domain.repository.BookReaderRepository

class SyncReadingProgressUseCase(
    private val readerRepository: BookReaderRepository
) {
    suspend operator fun invoke(bookId: String, currentPage: Int, totalPages: Int): Result<Unit> {
        return readerRepository.saveReadingProgress(bookId, currentPage, totalPages)
    }
}
