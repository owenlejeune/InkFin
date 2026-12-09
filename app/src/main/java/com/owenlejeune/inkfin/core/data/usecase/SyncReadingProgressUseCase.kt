package com.owenlejeune.inkfin.core.data.usecase

import com.owenlejeune.inkfin.core.data.repository.BookReaderRepository

class SyncReadingProgressUseCase(
    private val readerRepository: BookReaderRepository
) {
    suspend operator fun invoke(bookId: String, currentPage: Int, totalPages: Int): Result<Unit> {
        return readerRepository.saveReadingProgress(bookId, currentPage, totalPages)
    }
}
