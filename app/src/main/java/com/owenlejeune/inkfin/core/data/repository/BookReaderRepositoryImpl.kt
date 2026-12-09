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

                val latestCached = bookCache.getById(bookId) ?: cached
                val latestLocal = preferencesRepository.getLocalBookProgress(bookId) ?: localProgress

                var book = dto.toDomainBook(
                    coverUrl = coverUrl,
                    libraryId = latestCached?.libraryId ?: dto.parentId
                )
                if (book.pageCount <= 0 && latestCached != null && latestCached.pageCount > 0) {
                    book = book.copy(pageCount = latestCached.pageCount)
                }
                book = mergeWithLocalProgress(book, latestLocal?.currentPage, latestLocal?.totalPages)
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
            val knownTicks = maxOf(
                itemDetails?.userData?.playbackPositionTicks ?: 0L,
                cachedBook?.playbackPositionTicks ?: 0L
            )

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
                        knownTicks = knownTicks,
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
                knownTicks = knownTicks,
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
        return syncProgress(
            bookId = bookId,
            currentPage = currentPage,
            totalPages = totalPages,
            isEpub = isEpub,
            isPaused = false
        )
    }

    override suspend fun stopReadingSession(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean
    ): Result<Unit> {
        // Report paused session progress + direct UserData update rather than `/Sessions/Playing/Stopped`,
        // because Jellyfin's `OnPlaybackStopped` resets `PlaybackPositionTicks = 0` when book ticks are
        // below video `MinResumeDurationSeconds`.
        return syncProgress(
            bookId = bookId,
            currentPage = currentPage,
            totalPages = totalPages,
            isEpub = isEpub,
            isPaused = true
        )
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

    private suspend fun syncProgress(
        bookId: String,
        currentPage: Int,
        totalPages: Int,
        isEpub: Boolean,
        isPaused: Boolean
    ): Result<Unit> {
        return runCatching {
            val percentage = computePercentage(currentPage, totalPages, isEpub)
            val positionTicks = computePositionTicks(currentPage, totalPages, isEpub)
            val isCompleted = totalPages > 1 && currentPage >= totalPages - 1

            // Update in-memory cache synchronously first so UI navigation immediately sees the latest state
            bookCache.updateReadingProgress(
                id = bookId,
                positionTicks = positionTicks,
                playedPercentage = percentage,
                totalPages = totalPages,
                isPlayed = isCompleted
            )
            preferencesRepository.saveLocalBookProgress(bookId, currentPage, totalPages)

            withAuthenticatedConfig { config ->
                try {
                    apiService.reportProgress(
                        config = config,
                        itemId = bookId,
                        positionTicks = positionTicks,
                        isPaused = isPaused
                    )
                } catch (e: Exception) {
                    Log.w("InkFinDebug", "reportProgress session update failed, persisting via UserData", e)
                }
                apiService.updateItemUserData(
                    config = config,
                    itemId = bookId,
                    positionTicks = positionTicks,
                    playedPercentage = percentage,
                    played = isCompleted
                )
            }
        }.onFailure { e ->
            Log.w("InkFinDebug", "syncProgress remote sync warning", e)
        }
    }

    private suspend fun downloadAndExtractFile(
        config: JellyfinConfig,
        targetItemId: String,
        parentBookId: String,
        etag: String?,
        extensionHint: String?,
        knownTicks: Long,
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
            if (existingLocal != null) {
                preferencesRepository.saveLocalBookProgress(
                    bookId = parentBookId,
                    currentPage = existingLocal.currentPage,
                    totalPages = actualCount
                )
            } else if (knownTicks > 0L && content is BookContent.ImagePages) {
                val restoredPage = ReadingProgress.ticksToPage(knownTicks, actualCount)
                if (restoredPage > 0) {
                    preferencesRepository.saveLocalBookProgress(
                        bookId = parentBookId,
                        currentPage = restoredPage,
                        totalPages = actualCount
                    )
                }
            }
        }
        return content
    }

    private fun computePercentage(currentPage: Int, totalPages: Int, isEpub: Boolean = false): Double {
        if (totalPages <= 0) return 0.0
        if (currentPage <= 0 && !isEpub) return 0.0
        val effectiveUnit = if (isEpub && currentPage == 0) 0.25 else (currentPage + 1).toDouble()
        return (effectiveUnit / totalPages.toDouble() * 100.0).coerceIn(0.0, 100.0)
    }

    private fun computePositionTicks(currentPage: Int, totalPages: Int, isEpub: Boolean): Long {
        return if (isEpub && totalPages > 0) {
            val effectiveChapter = if (currentPage <= 0) 0.25 else currentPage.toDouble()
            val fraction = effectiveChapter / totalPages.toDouble()
            ReadingProgress.percentageToEpubTicks(fraction)
        } else {
            ReadingProgress.pageToTicks(currentPage)
        }
    }

    private fun mergeWithLocalProgress(book: Book, localPage: Int?, localTotal: Int?): Book {
        val pageCount = if (book.pageCount > 0) book.pageCount else (localTotal ?: 0)
        val localTicks = if (localPage != null && localPage > 0) {
            ReadingProgress.pageToTicks(localPage)
        } else {
            0L
        }
        val ticks = if (book.isPlayed) {
            book.playbackPositionTicks
        } else {
            maxOf(book.playbackPositionTicks, localTicks)
        }
        val computedPct = if (pageCount > 0 && ticks > 0L) {
            val p = ReadingProgress.ticksToPage(ticks, pageCount)
            if (p > 0) ((p + 1).toDouble() / pageCount.toDouble() * 100.0).coerceIn(0.0, 100.0) else 0.0
        } else {
            0.0
        }
        val pct = when {
            book.isPlayed -> 100.0
            else -> maxOf(book.playedPercentage, computedPct)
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
