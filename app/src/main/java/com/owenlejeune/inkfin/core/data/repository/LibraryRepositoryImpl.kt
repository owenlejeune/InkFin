package com.owenlejeune.inkfin.core.data.repository

import android.util.Log
import com.owenlejeune.inkfin.core.data.datastore.LocalBookProgress
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.Library
import com.owenlejeune.inkfin.core.domain.model.ReadingProgress
import com.owenlejeune.inkfin.core.domain.repository.LibraryRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import com.owenlejeune.inkfin.core.network.model.JellyfinItemDto
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import com.owenlejeune.inkfin.core.domain.model.AuthorPerson
import com.owenlejeune.inkfin.core.domain.model.CollectionItem
import com.owenlejeune.inkfin.core.domain.model.FolderItem

class LibraryRepositoryImpl(
    private val apiService: JellyfinApiService,
    private val bookCache: BookCache,
    private val preferencesRepository: UserPreferencesRepository
) : LibraryRepository {

    companion object {
        val BOOK_COLLECTION_TYPES = setOf("books", "comics", "book", "comic")

        val SUPPORTED_BOOK_CONTAINERS = setOf(
            "epub", "mobi", "pdf", "cbz", "cbr", "cbt", "cb7",
            "zip", "rar", "azw3", "azw", "kpf", "fb2", "djvu"
        )

        val FOLDER_TYPES = setOf(
            "folder", "collectionfolder", "userrootfolder", "boxset"
        )

        val NON_BOOK_TYPES = setOf(
            "movie", "series", "season", "episode", "audio", "musicalbum",
            "musicvideo", "audiobook", "photo", "person", "studio", "genre",
            "year", "playlist", "musicartist", "collectionfolder", "userrootfolder",
            "channel", "folder", "boxset"
        )

        val NON_BOOK_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "mp3", "flac",
            "m4a", "m4b", "aac", "ogg", "wav", "wma", "jpg", "jpeg", "png",
            "gif", "bmp", "nfo", "xml"
        )

        fun isBookCollectionView(dto: JellyfinItemDto): Boolean {
            val type = dto.collectionType?.lowercase()
            val nameLower = dto.name?.lowercase() ?: ""
            return if (type != null) {
                type in BOOK_COLLECTION_TYPES
            } else {
                nameLower.contains("book") ||
                    nameLower.contains("comic") ||
                    nameLower.contains("manga") ||
                    nameLower.contains("novel") ||
                    nameLower.contains("read")
            }
        }

        fun isSupportedBookItem(dto: JellyfinItemDto): Boolean {
            if (dto.isFolder == true) return false
            val type = dto.type?.lowercase()
            if (type != null && type in FOLDER_TYPES) return false

            val mediaType = dto.mediaType?.lowercase()
            val container = dto.resolvedContainer?.lowercase()
            val path = dto.resolvedPath?.lowercase() ?: ""
            val ext = if (path.contains(".")) path.substringAfterLast('.', "").lowercase() else ""

            return when {
                type == "book" || mediaType == "book" -> true
                type != null && type in NON_BOOK_TYPES -> false
                container != null && container in SUPPORTED_BOOK_CONTAINERS -> true
                container != null && container in NON_BOOK_EXTENSIONS -> false
                ext.isNotEmpty() && ext in SUPPORTED_BOOK_CONTAINERS -> true
                ext.isNotEmpty() && ext in NON_BOOK_EXTENSIONS -> false
                type == null && container == null && ext.isEmpty() -> true
                else -> false
            }
        }
    }

    @Volatile
    private var cachedLibraries: List<Library> = emptyList()

    override fun getLibraries(): Flow<Result<List<Library>>> = flow {
        val config = requireJellyfinConfig().getOrElse { error ->
            emit(Result.failure(error))
            return@flow
        }

        val result = runCatching {
            fetchMatchedLibraries(config)
        }.onFailure { e ->
            Log.e("InkFinDebug", "getLibraries exception", e)
        }
        emit(result)
    }

    override fun getBooks(libraryId: String?, query: String?): Flow<List<Book>> {
        return bookCache.books.map { books ->
            books.filter { book ->
                val matchesLibrary = libraryId.isNullOrEmpty() ||
                    book.libraryId == null ||
                    book.libraryId == libraryId ||
                    book.parentId == libraryId
                val matchesQuery = query.isNullOrBlank() ||
                    book.name.contains(query, ignoreCase = true) ||
                    (book.seriesName?.contains(query, ignoreCase = true) == true) ||
                    book.authors.any { it.contains(query, ignoreCase = true) }
                matchesLibrary && matchesQuery
            }
        }
    }

    override fun getContinueReadingBooks(libraryId: String?): Flow<List<Book>> {
        return bookCache.resumeBooks.map { resumeList ->
            resumeList.filter { book ->
                libraryId.isNullOrEmpty() ||
                    book.libraryId == null ||
                    book.libraryId == libraryId ||
                    book.parentId == libraryId
            }
        }
    }

    override suspend fun getAuthors(libraryId: String?): Result<List<AuthorPerson>> {
        return runCatching {
            val config = requireJellyfinConfig().getOrThrow()
            val response = apiService.getAuthors(config, parentId = libraryId)
            response.items.map { dto ->
                val primaryTag = dto.imageTags?.get("Primary")
                val imageUrl = if (primaryTag != null) {
                    apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
                } else null
                AuthorPerson(
                    id = dto.id,
                    name = dto.name ?: "Unknown Author",
                    imageUrl = imageUrl
                )
            }
        }
    }

    override suspend fun getFolderItems(libraryId: String?, parentFolderId: String?): Result<List<FolderItem>> {
        return runCatching {
            val config = requireJellyfinConfig().getOrThrow()
            val targetParentId = parentFolderId?.ifEmpty { null } ?: libraryId?.ifEmpty { null }
            val response = apiService.getLibraryItems(
                config = config,
                parentId = targetParentId,
                includeItemTypes = "Folder,AudioBook,Book",
                sortBy = "SortName",
                sortOrder = "Ascending",
                recursive = false
            )

            val localProgressMap = preferencesRepository.localBookProgressFlow.first()
            val previousById = (bookCache.currentBooks + bookCache.currentResumeBooks).associateBy { it.id }

            response.items.map { dto ->
                val primaryTag = dto.imageTags?.get("Primary")
                val coverUrl = if (primaryTag != null) {
                    apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
                } else null

                val isFolderItem = dto.isFolder == true || dto.type.equals("Folder", ignoreCase = true) || dto.type.equals("BoxSet", ignoreCase = true)

                if (isFolderItem) {
                    FolderItem(
                        id = dto.id,
                        name = dto.name ?: "Folder",
                        isFolder = true,
                        unplayedCount = dto.userData?.unplayedItemCount ?: 0,
                        coverUrl = coverUrl
                    )
                } else {
                    val book = mapDtoToEnrichedBook(config, dto, libraryId, localProgressMap, previousById[dto.id])
                    FolderItem(
                        id = dto.id,
                        name = dto.name ?: "Book",
                        isFolder = false,
                        coverUrl = coverUrl ?: book.coverUrl,
                        book = book
                    )
                }
            }
        }
    }

    override suspend fun getCollections(libraryId: String?): Result<List<CollectionItem>> {
        return runCatching {
            val config = requireJellyfinConfig().getOrThrow()
            val rawItems: List<JellyfinItemDto> = if (!libraryId.isNullOrEmpty()) {
                val response = apiService.getLibraryItems(
                    config = config,
                    parentId = libraryId,
                    includeItemTypes = "BoxSet",
                    sortBy = "SortName",
                    sortOrder = "Ascending",
                    recursive = true
                )
                response.items
            } else {
                val libraries = cachedLibraries.ifEmpty {
                    runCatching { fetchMatchedLibraries(config) }.getOrDefault(emptyList())
                }
                if (libraries.isNotEmpty()) {
                    libraries.flatMap { lib ->
                        val response = apiService.getLibraryItems(
                            config = config,
                            parentId = lib.id,
                            includeItemTypes = "BoxSet",
                            sortBy = "SortName",
                            sortOrder = "Ascending",
                            recursive = true
                        )
                        response.items
                    }.distinctBy { it.id }
                } else {
                    emptyList()
                }
            }

            rawItems.map { dto ->
                val primaryTag = dto.imageTags?.get("Primary")
                val coverUrl = if (primaryTag != null) {
                    apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
                } else null

                CollectionItem(
                    id = dto.id,
                    name = dto.name ?: "Collection",
                    unplayedCount = dto.userData?.unplayedItemCount ?: 0,
                    coverUrl = coverUrl
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }
    }

    override suspend fun refreshBooks(libraryId: String?, query: String?): Result<Unit> {
        Log.d("InkFinDebug", "refreshBooks starting: libraryId=$libraryId, query=$query")
        return runCatching {
            val config = requireJellyfinConfig().getOrThrow()
            val localProgressMap = preferencesRepository.localBookProgressFlow.first()
            val previousById = (bookCache.currentBooks + bookCache.currentResumeBooks).associateBy { it.id }

            coroutineScope {
                val resumeResponseDeferred = async {
                    runCatching { apiService.getResumeItems(config = config, parentId = libraryId).items }
                        .onFailure { e -> Log.w("InkFinDebug", "getResumeItems failed, falling back to local/library progress", e) }
                        .getOrDefault(emptyList())
                }

                val rawItemsWithLibrary: List<Pair<String?, JellyfinItemDto>> = if (!libraryId.isNullOrEmpty()) {
                    val response = apiService.getLibraryItems(
                        config = config,
                        parentId = libraryId,
                        includeItemTypes = null,
                        searchTerm = query
                    )
                    response.items.map { libraryId to it }
                } else {
                    val libraries = cachedLibraries.ifEmpty {
                        runCatching { fetchMatchedLibraries(config) }.getOrDefault(emptyList())
                    }
                    if (libraries.isNotEmpty()) {
                        libraries.flatMap { lib ->
                            val response = apiService.getLibraryItems(
                                config = config,
                                parentId = lib.id,
                                includeItemTypes = null,
                                searchTerm = query
                            )
                            response.items.map { lib.id to it }
                        }
                    } else {
                        val response = apiService.getLibraryItems(
                            config = config,
                            parentId = null,
                            includeItemTypes = "Book",
                            mediaTypes = "Book",
                            searchTerm = query
                        )
                        response.items.map { null to it }
                    }
                }

                val books = rawItemsWithLibrary
                    .filter { [_, dto] -> isSupportedBookItem(dto) }
                    .distinctBy { [_, dto] -> dto.id }
                    .map { [libId, dto] ->
                        mapDtoToEnrichedBook(config, dto, libId, localProgressMap, previousById[dto.id])
                    }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.effectiveSortName })

                val resumeDtos = resumeResponseDeferred.await()
                val resumeBooks = buildContinueReadingList(
                    config = config,
                    libraryId = libraryId,
                    resumeDtos = resumeDtos,
                    localProgressMap = localProgressMap,
                    knownBooks = books,
                    existingResumeBooks = bookCache.currentResumeBooks
                )

                Log.d(
                    "InkFinDebug",
                    "refreshBooks atomic snapshot: ${books.size} books, ${resumeBooks.size} continue-reading books"
                )
                bookCache.setLibrarySnapshot(books = books, resumeBooks = resumeBooks)
            }
        }.onFailure { e ->
            Log.e("InkFinDebug", "refreshBooks exception", e)
        }
    }

    override suspend fun refreshContinueReading(libraryId: String?): Result<Unit> {
        return runCatching {
            val config = requireJellyfinConfig().getOrThrow()
            val localProgressMap = preferencesRepository.localBookProgressFlow.first()
            val resumeDtos = runCatching {
                apiService.getResumeItems(config = config, parentId = libraryId).items
            }.onFailure { e ->
                Log.w("InkFinDebug", "getResumeItems failed, retaining cached progress", e)
            }.getOrDefault(emptyList())

            val combined = buildContinueReadingList(
                config = config,
                libraryId = libraryId,
                resumeDtos = resumeDtos,
                localProgressMap = localProgressMap,
                knownBooks = bookCache.currentBooks,
                existingResumeBooks = bookCache.currentResumeBooks
            )
            bookCache.setResumeBooks(combined)
        }.onFailure { e ->
            Log.e("InkFinDebug", "refreshContinueReading exception", e)
        }
    }

    private suspend fun fetchMatchedLibraries(config: JellyfinConfig): List<Library> {
        val response = apiService.getUserLibraries(config)
        val libraries = response.items
            .filter { isBookCollectionView(it) }
            .map { dto ->
                Library(
                    id = dto.id,
                    name = dto.name ?: "Library",
                    collectionType = dto.collectionType
                )
            }
        cachedLibraries = libraries
        Log.d("InkFinDebug", "fetchMatchedLibraries: matched ${libraries.size} book libraries")
        return libraries
    }

    private fun buildContinueReadingList(
        config: JellyfinConfig,
        libraryId: String?,
        resumeDtos: List<JellyfinItemDto>,
        localProgressMap: Map<String, LocalBookProgress>,
        knownBooks: List<Book>,
        existingResumeBooks: List<Book>
    ): List<Book> {
        val knownById = (existingResumeBooks + knownBooks).associateBy { it.id }

        val remoteResumeBooks = resumeDtos
            .filter { isSupportedBookItem(it) }
            .map { dto ->
                val existing = knownById[dto.id]
                val resolvedLibId = existing?.libraryId ?: libraryId
                mapDtoToEnrichedBook(config, dto, resolvedLibId, localProgressMap, existing)
            }

        val includedIds = mutableSetOf<String>()
        val combined = mutableListOf<Book>()

        for (book in remoteResumeBooks) {
            if (!book.isPlayed && includedIds.add(book.id)) {
                combined += book
            }
        }

        // Retain any currently cached in-progress resume books first (preserves recency order when returning from reader)
        for (book in existingResumeBooks) {
            val latest = knownBooks.find { it.id == book.id } ?: book
            if (latest.isInProgress && includedIds.add(latest.id)) {
                combined += latest
            }
        }

        // Include any in-progress books from the library fetch that Jellyfin omitted from `/Resume`
        for (book in knownBooks) {
            if (book.isInProgress && includedIds.add(book.id)) {
                combined += book
            }
        }

        Log.d("InkFinDebug", "buildContinueReadingList: ${combined.size} continue-reading books")
        return combined
    }

    private fun mapDtoToEnrichedBook(
        config: JellyfinConfig,
        dto: JellyfinItemDto,
        libraryId: String?,
        localProgressMap: Map<String, LocalBookProgress>,
        previousBook: Book? = null
    ): Book {
        val primaryTag = dto.imageTags?.get("Primary")
        val coverUrl = if (primaryTag != null) {
            apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
        } else {
            previousBook?.coverUrl
        }

        var book = dto.toDomainBook(
            coverUrl = coverUrl,
            libraryId = libraryId ?: previousBook?.libraryId
        )

        if (book.pageCount <= 0 && previousBook != null && previousBook.pageCount > 0) {
            book = book.copy(pageCount = previousBook.pageCount)
        }

        val localProgress = localProgressMap[dto.id]
        val resolvedTotal = when {
            book.pageCount > 0 -> book.pageCount
            localProgress != null && localProgress.totalPages > 0 -> localProgress.totalPages
            else -> 0
        }

        val localTicks = if (localProgress != null && localProgress.currentPage > 0) {
            ReadingProgress.pageToTicks(localProgress.currentPage)
        } else {
            0L
        }
        val previousTicks = if (previousBook != null && !previousBook.isPlayed) {
            previousBook.playbackPositionTicks
        } else {
            0L
        }

        val resolvedTicks = if (book.isPlayed) {
            book.playbackPositionTicks
        } else {
            maxOf(book.playbackPositionTicks, localTicks, previousTicks)
        }

        val computedFromTicks = if (resolvedTotal > 0 && resolvedTicks > 0L) {
            val page = ReadingProgress.ticksToPage(resolvedTicks, resolvedTotal)
            if (page > 0) ((page + 1).toDouble() / resolvedTotal.toDouble() * 100.0).coerceIn(0.0, 100.0) else 0.0
        } else {
            0.0
        }
        val localPct = if (localProgress != null && localProgress.currentPage > 0) localProgress.percentage else 0.0
        val previousPct = if (previousBook != null && !previousBook.isPlayed) previousBook.playedPercentage else 0.0

        val resolvedPct = if (book.isPlayed) {
            100.0
        } else {
            maxOf(book.playedPercentage, computedFromTicks, localPct, previousPct)
        }

        return book.copy(
            pageCount = resolvedTotal,
            playbackPositionTicks = resolvedTicks,
            playedPercentage = resolvedPct
        )
    }

    private suspend fun requireJellyfinConfig(): Result<JellyfinConfig> {
        val serverConfig = preferencesRepository.serverConfigFlow.first()
        if (serverConfig.token.isNullOrEmpty() || serverConfig.userId.isNullOrEmpty()) {
            return Result.failure(IllegalStateException("Not authenticated"))
        }
        return Result.success(
            JellyfinConfig(
                serverUrl = serverConfig.serverUrl,
                accessToken = serverConfig.token,
                userId = serverConfig.userId
            )
        )
    }
}
