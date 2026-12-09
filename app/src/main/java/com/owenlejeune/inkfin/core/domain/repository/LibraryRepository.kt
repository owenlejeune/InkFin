package com.owenlejeune.inkfin.core.domain.repository

import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.Library
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    fun getLibraries(): Flow<Result<List<Library>>>
    fun getBooks(libraryId: String? = null, query: String? = null): Flow<List<Book>>
    fun getContinueReadingBooks(libraryId: String? = null): Flow<List<Book>>
    suspend fun refreshBooks(libraryId: String? = null, query: String? = null): Result<Unit>
    suspend fun refreshContinueReading(libraryId: String? = null): Result<Unit>
}
