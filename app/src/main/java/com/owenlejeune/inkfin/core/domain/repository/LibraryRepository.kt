package com.owenlejeune.inkfin.core.domain.repository

import com.owenlejeune.inkfin.core.domain.model.AuthorPerson
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.CollectionItem
import com.owenlejeune.inkfin.core.domain.model.FolderItem
import com.owenlejeune.inkfin.core.domain.model.Library
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    fun getLibraries(): Flow<Result<List<Library>>>
    fun getBooks(libraryId: String? = null, query: String? = null): Flow<List<Book>>
    fun getContinueReadingBooks(libraryId: String? = null): Flow<List<Book>>
    suspend fun getAuthors(libraryId: String? = null): Result<List<AuthorPerson>>
    suspend fun getFolderItems(libraryId: String? = null, parentFolderId: String? = null): Result<List<FolderItem>>
    suspend fun getCollections(libraryId: String? = null): Result<List<CollectionItem>>
    suspend fun refreshBooks(libraryId: String? = null, query: String? = null): Result<Unit>
    suspend fun refreshContinueReading(libraryId: String? = null): Result<Unit>
}
