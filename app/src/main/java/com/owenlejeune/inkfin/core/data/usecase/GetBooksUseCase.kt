package com.owenlejeune.inkfin.core.data.usecase

import com.owenlejeune.inkfin.core.data.model.Book
import com.owenlejeune.inkfin.core.data.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow

class GetBooksUseCase(
    private val libraryRepository: LibraryRepository
) {
    operator fun invoke(libraryId: String? = null, query: String? = null): Flow<List<Book>> {
        return libraryRepository.getBooks(libraryId, query)
    }

    fun continueReading(libraryId: String? = null): Flow<List<Book>> {
        return libraryRepository.getContinueReadingBooks(libraryId)
    }

    suspend fun refresh(libraryId: String? = null, query: String? = null): Result<Unit> {
        return libraryRepository.refreshBooks(libraryId, query)
    }

    suspend fun refreshContinueReading(libraryId: String? = null): Result<Unit> {
        return libraryRepository.refreshContinueReading(libraryId)
    }
}
