package com.owenlejeune.inkfin.core.data.repository

import android.util.Log
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.loader.BookFileLoader
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.BookContent
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import com.owenlejeune.inkfin.core.domain.model.ReadingProgress
import com.owenlejeune.inkfin.core.domain.repository.BookReaderRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class BookReaderRepositoryImpl(
    private val apiService: JellyfinApiService,
    private val bookCache: BookCache,
    private val preferencesRepository: UserPreferencesRepository,
    private val bookFileLoader: BookFileLoader
) : BookReaderRepository {

    override fun getBookDetails(bookId: String): Flow<Result<Book>> = flow {
        Log.d("InkFinDebug", "getBookDetails called: bookId=$bookId")
        val cached = bookCache.getById(bookId)
        val localProgress = preferencesRepository.getLocalBookProgress(bookId)
        if (cached != null) {
            emit(Result.success(mergeWithLocalProgress(cached, localProgress?.currentPage, localProgress?.totalPages)))
        }

        val serverConfig = preferencesRepository.serverConfigFlow.first()
        if (!serverConfig.token.isNullOrEmpty() && !serverConfig.userId.isNullOrEmpty()) {
            val config = JellyfinConfig(
                serverUrl = serverConfig.serverUrl,
                accessToken = serverConfig.token,
                userId = serverConfig.userId
            )
            val remoteResult = runCatching {
                val dto = apiService.getItemDetails(config, bookId)
                val primaryTag = dto.imageTags?.get("Primary")
                val coverUrl = if (primaryTag != null) {
                    apiService.getImageUrl(config, dto.id, "Primary", primaryTag)
                } else null

                var book = dto.toDomainBook(
                    coverUrl = coverUrl,
                    libraryId = cached?.libraryId ?: dto.parentId
                )
                if (book.pageCount <= 0 && cached != null && cached.pageCount > 0) {
                    book = book.copy(pageCount = cached.pageCount)
                }
                book = mergeWithLocalProgress(book, localProgress?.currentPage, localProgress?.totalPages)
                bookCache.upsertBook(book)
                book
            }
            if (remoteResult.isSuccess) {
                emit(remoteResult)
            } else if (cached == null) {
                Log.e("InkFinDebug", "getBookDetails remote failure", remoteResult.exceptionOrNull())
                emit(remoteResult)
            }
        } else if (cached == null) {
            emit(Result.failure(IllegalStateException("Not authenticated")))
        }
    }

    override suspend fun loadBookContent(
        bookId: String,
        onDownloadProgress: ((Float) -> Unit)?
    ): Result<BookContent> {
        Log.d("InkFinDebug", "loadBookContent called: bookId=$bookId")
        return runCatching {
            val serverConfig = preferencesRepository.serverConfigFlow.first()
            if (serverConfig.token.isNullOrEmpty()) {
                throw IllegalStateException("Not authenticated")
            }
            val config = JellyfinConfig(
                serverUrl = serverConfig.serverUrl,
                accessToken = serverConfig.token,
                userId = serverConfig.userId
            )

            val cachedBook = bookCache.getById(bookId)
            val itemDetails = runCatching { apiService.getItemDetails(config, bookId) }.getOrNull()
            val itemType = itemDetails?.type?.lowercase()
            val isFolder = itemDetails?.isFolder == true || itemType == "folder" || itemType == "boxset"

            if (isFolder) {
                val children = runCatching {
                    apiService.getLibraryItems(
                        config = config,
                        parentId = bookId,
                        sortBy = "SortName",
                        recursive = false
                    ).items
                }.getOrDefault(emptyList())

                val childBooks = children.filter { LibraryRepositoryImpl.isSupportedBookItem(it) }
                if (childBooks.size == 1) {
                    val targetChild = childBooks.first()
                    return@runCatching downloadAndExtractFile(
                        config = config,
                        targetItemId = targetChild.id,
                        parentBookId = bookId,
                        etag = targetChild.resolvedEtag,
                        extensionHint = extractExtensionHint(targetChild.resolvedContainer, targetChild.resolvedPath),
                        onDownloadProgress = onDownloadProgress
                    )
                }

                if (children.isNotEmpty()) {
                    val pages = children.mapIndexed { index, childDto ->
                        val primaryTag = childDto.imageTags?.get("Primary")
                        ComicPage(
                            pageIndex = index,
                            imageUrl = apiService.getImageUrl(config, childDto.id, "Primary", primaryTag)
                        )
                    }
                    bookCache.updatePageCount(bookId, pages.size)
                    return@runCatching BookContent.ImagePages(pages)
                }
            }

            val extensionHint = extractExtensionHint(
                container = itemDetails?.resolvedContainer ?: cachedBook?.container,
                path = itemDetails?.resolvedPath ?: cachedBook?.path
            )
            val etag = itemDetails?.resolvedEtag ?: cachedBook?.etag

            downloadAndExtractFile(
                config = config,
                targetItemId = bookId,
                parentBookId = bookId,
                etag = etag,
                extensionHint = extensionHint,
                onDownloadProgress = onDownloadProgress
            )
        }.onFailure { e ->
            Log.e("InkFinDebug", "loadBookContent error for bookId=$bookId", e)
        }
    }

    override suspend fun getComicPages(bookId: String, totalPages: Int): Result<List<ComicPage>> {
        return loadBookContent(bookId).map { content ->
            when (content) {
                is BookContent.ImagePages -> content.pages
                is BookContent.ReflowableEpub -> emptyList()
            }
        }
    }

    override suspend fun startReadingSession(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean
    ): Result<Unit> {
        return runCatching {
            val positionTicks = computePositionTicks(currentPage, totalPages, isEpub)
            withAuthenticatedConfig { config ->
                apiService.reportPlaybackStart(
                    config = config,
                    itemId = bookId,
                    positionTicks = positionTicks
                )
            }
        }.onFailure { e ->
            Log.w("InkFinDebug", "startReadingSession failed", e)
        }
    }

    override suspend fun saveReadingProgress(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean
    ): Result<Unit> {
        Log.d("InkFinDebug", "saveReadingProgress: bookId=$bookId, currentPage=$currentPage, totalPages=$totalPages")
        return runCatching {
            val percentage = computePercentage(currentPage, totalPages)
            val positionTicks = computePositionTicks(currentPage, totalPages, isEpub)
            val isCompleted = totalPages > 1 && currentPage >= totalPages - 1

            preferencesRepository.saveLocalBookProgress(bookId, currentPage, totalPages)
            bookCache.updateReadingProgress(
                id = bookId,
                positionTicks = positionTicks,
                playedPercentage = percentage,
                totalPages = totalPages,
                isPlayed = isCompleted
            )

            withAuthenticatedConfig { config ->
                apiService.reportProgress(
                    config = config,
                    itemId = bookId,
                    positionTicks = positionTicks,
                    isPaused = false
                )
            }
        }.onFailure { e ->
            Log.w("InkFinDebug", "saveReadingProgress remote sync warning", e)
        }
    }

    override suspend fun stopReadingSession(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean
    ): Result<Unit> {
        return runCatching {
            val percentage = computePercentage(currentPage, totalPages)
            val positionTicks = computePositionTicks(currentPage, totalPages, isEpub)
            val isCompleted = totalPages > 1 && currentPage >= totalPages - 1

            preferencesRepository.saveLocalBookProgress(bookId, currentPage, totalPages)
            bookCache.updateReadingProgress(
                id = bookId,
                positionTicks = positionTicks,
                playedPercentage = percentage,
                totalPages = totalPages,
                isPlayed = isCompleted
            )

            withAuthenticatedConfig { config ->
                apiService.reportPlaybackStopped(
                    config = config,
                    itemId = bookId,
                    positionTicks = positionTicks
                )
            }
        }.onFailure { e ->
            Log.w("InkFinDebug", "stopReadingSession remote sync warning", e)
        }
    }

    override suspend fun setFavorite(bookId: String, isFavorite: Boolean): Result<Unit> {
        return runCatching {
            withAuthenticatedConfig { config ->
                apiService.setFavorite(config, bookId, isFavorite)
            }
            bookCache.getById(bookId)?.let { existing ->
                bookCache.upsertBook(existing.copy(isFavorite = isFavorite))
            }
        }
    }

    private suspend fun downloadAndExtractFile(
        config: JellyfinConfig,
        targetItemId: String,
        parentBookId: String,
        etag: String?,
        extensionHint: String?,
        onDownloadProgress: ((Float) -> Unit)?
    ): BookContent {
        val localFile = bookFileLoader.getOrDownloadBookFile(
            bookId = targetItemId,
            etag = etag,
            extensionHint = extensionHint
        ) { destination ->
            apiService.downloadBookFile(
                config = config,
                itemId = targetItemId,
                destinationFile = destination,
                onProgress = onDownloadProgress
            )
        }

        val content = bookFileLoader.loadBookContent(
            bookId = targetItemId,
            bookFile = localFile,
            extensionHint = extensionHint
        )

        val actualCount = content.totalUnits
        if (actualCount > 0) {
            bookCache.updatePageCount(parentBookId, actualCount)
            val existingLocal = preferencesRepository.getLocalBookProgress(parentBookId)
            preferencesRepository.saveLocalBookProgress(
                bookId = parentBookId,
                currentPage = existingLocal?.currentPage ?: 0,
                totalPages = actualCount
            )
        }
        return content
    }

    private fun computePercentage(currentPage: Int, totalPages: Int): Double {
        if (totalPages <= 0) return 0.0
        if (currentPage <= 0) return 0.0
        return ((currentPage + 1).toDouble() / totalPages.toDouble() * 100.0).coerceIn(0.0, 100.0)
    }

    private fun computePositionTicks(currentPage: Int, totalPages: Int, isEpub: Boolean): Long {
        return if (isEpub && totalPages > 0) {
            val fraction = currentPage.coerceAtLeast(0).toDouble() / totalPages.toDouble()
            ReadingProgress.percentageToEpubTicks(fraction)
        } else {
            ReadingProgress.pageToTicks(currentPage)
        }
    }

    private fun mergeWithLocalProgress(book: Book, localPage: Int?, localTotal: Int?): Book {
        val pageCount = if (book.pageCount > 0) book.pageCount else (localTotal ?: 0)
        val ticks = if (book.playbackPositionTicks > 0L) {
            book.playbackPositionTicks
        } else if (localPage != null && localPage > 0) {
            ReadingProgress.pageToTicks(localPage)
        } else {
            0L
        }
        val pct = when {
            book.isPlayed -> 100.0
            book.playedPercentage > 0.0 -> book.playedPercentage
            pageCount > 0 && ticks > 0L -> {
                val p = ReadingProgress.ticksToPage(ticks, pageCount)
                if (p > 0) ((p + 1).toDouble() / pageCount.toDouble() * 100.0).coerceIn(0.0, 100.0) else 0.0
            }
            else -> 0.0
        }
        return book.copy(
            pageCount = pageCount,
            playbackPositionTicks = ticks,
            playedPercentage = pct
        )
    }

    private fun extractExtensionHint(container: String?, path: String?): String? {
        val fromContainer = container?.trim()?.trimStart('.')?.lowercase()?.takeIf { it.isNotEmpty() }
        if (fromContainer != null) return fromContainer
        val cleanPath = path?.trim() ?: return null
        return if (cleanPath.contains('.')) {
            cleanPath.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }

    private suspend fun withAuthenticatedConfig(block: suspend (JellyfinConfig) -> Unit) {
        val serverConfig = preferencesRepository.serverConfigFlow.first()
        if (!serverConfig.token.isNullOrEmpty() && !serverConfig.userId.isNullOrEmpty()) {
            val config = JellyfinConfig(
                serverUrl = serverConfig.serverUrl,
                accessToken = serverConfig.token,
                userId = serverConfig.userId
            )
            block(config)
        }
    }
}
