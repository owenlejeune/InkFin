package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.data.database.BookDao
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.Library
import com.owenlejeune.inkfin.core.domain.repository.LibraryRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class LibraryRepositoryImpl(
    private val apiService: JellyfinApiService,
    private val bookDao: BookDao,
    private val preferencesRepository: UserPreferencesRepository
) : LibraryRepository {

    override fun getLibraries(): Flow<Result<List<Library>>> = flow {
        val serverConfig = preferencesRepository.serverConfigFlow.first()
        if (serverConfig.token.isNullOrEmpty() || serverConfig.userId.isNullOrEmpty()) {
            emit(Result.failure(IllegalStateException("Not authenticated")))
            return@flow
        }

        val config = JellyfinConfig(
            serverUrl = serverConfig.serverUrl,
            accessToken = serverConfig.token,
            userId = serverConfig.userId
        )

        val result = runCatching {
            val response = apiService.getUserLibraries(config)
            val bookCollectionTypes = setOf("books", "comics", "book", "comic")

            response.items
                .filter { dto ->
                    val type = dto.collectionType?.lowercase()
                    if (type != null) {
                        type in bookCollectionTypes
                    } else {
                        val nameLower = dto.name?.lowercase() ?: ""
                        nameLower.contains("book") ||
                                nameLower.contains("comic") ||
                                nameLower.contains("manga") ||
                                nameLower.contains("novel") ||
                                nameLower.contains("read")
                    }
                }
                .map { dto ->
                    Library(
                        id = dto.id,
                        name = dto.name ?: "Library",
                        collectionType = dto.collectionType
                    )
                }
        }
        emit(result)
    }

    override fun getBooks(libraryId: String?, query: String?): Flow<List<Book>> {
        return bookDao.getAllBooks().map { items ->
            items.map { it.toDomainBook() }
                .filter { book ->
                    query.isNullOrEmpty() || book.name.contains(query, ignoreCase = true) ||
                            (book.seriesName?.contains(query, ignoreCase = true) == true)
                }
        }
    }

    override suspend fun refreshBooks(libraryId: String?, query: String?): Result<Unit> {
        return runCatching {
            val serverConfig = preferencesRepository.serverConfigFlow.first()
            if (serverConfig.token.isNullOrEmpty() || serverConfig.userId.isNullOrEmpty()) {
                throw IllegalStateException("Not authenticated")
            }

            val config = JellyfinConfig(
                serverUrl = serverConfig.serverUrl,
                accessToken = serverConfig.token,
                userId = serverConfig.userId
            )

            val itemsResponse = apiService.getLibraryItems(
                config = config,
                parentId = libraryId,
                includeItemTypes = "Book",
                searchTerm = query
            )

            val supportedContainers = setOf("epub", "mobi", "pdf", "cbz", "cbr", "zip", "rar", "azw3", "fb2")

            val itemsWithCovers = itemsResponse.items
                .filter { dto ->
                    val container = dto.container?.lowercase()
                    val path = dto.path?.lowercase() ?: ""
                    when {
                        container != null -> container in supportedContainers
                        path.contains(".") -> path.substringAfterLast('.', "") in supportedContainers
                        else -> true
                    }
                }
                .map { dto ->
                    val primaryTag = dto.imageTags?.get("Primary")
                    val coverUrl = if (primaryTag != null) {
                        apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
                    } else null

                    dto.copy(coverUrl = coverUrl)
                }

            bookDao.insertBooks(itemsWithCovers)
        }
    }
}
