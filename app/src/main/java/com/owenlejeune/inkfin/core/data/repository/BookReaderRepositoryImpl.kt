package com.owenlejeune.inkfin.core.data.repository

import com.owenlejeune.inkfin.core.data.database.BookDao
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import com.owenlejeune.inkfin.core.domain.repository.BookReaderRepository
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.core.network.JellyfinConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class BookReaderRepositoryImpl(
    private val apiService: JellyfinApiService,
    private val bookDao: BookDao,
    private val preferencesRepository: UserPreferencesRepository
) : BookReaderRepository {

    override fun getBookDetails(bookId: String): Flow<Result<Book>> = flow {
        val cached = bookDao.getBookById(bookId)
        if (cached != null) {
            emit(Result.success(cached.toDomainBook()))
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

                val itemWithCover = dto.copy(coverUrl = coverUrl)
                bookDao.insertBooks(listOf(itemWithCover))
                itemWithCover.toDomainBook()
            }
            if (remoteResult.isSuccess) {
                emit(remoteResult)
            } else if (cached == null) {
                emit(remoteResult)
            }
        } else if (cached == null) {
            emit(Result.failure(IllegalStateException("Not authenticated and no local cache")))
        }
    }

    override suspend fun getComicPages(bookId: String, totalPages: Int): Result<List<ComicPage>> {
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

            val count = if (totalPages <= 0) 1 else totalPages
            (0 until count).map { index ->
                ComicPage(
                    pageIndex = index,
                    imageUrl = apiService.getPageImageUrl(config, bookId, index)
                )
            }
        }
    }

    override suspend fun saveReadingProgress(
        bookId: String,
        currentPage: Int,
        totalPages: Int
    ): Result<Unit> {
        return runCatching {
            val percentage = if (totalPages > 0) (currentPage.toDouble() / totalPages.toDouble()) * 100.0 else 0.0
            val positionTicks = currentPage.toLong() * 10_000_000L

            bookDao.updateReadingProgress(bookId, positionTicks, percentage)

            val serverConfig = preferencesRepository.serverConfigFlow.first()
            if (!serverConfig.token.isNullOrEmpty() && !serverConfig.userId.isNullOrEmpty()) {
                val config = JellyfinConfig(
                    serverUrl = serverConfig.serverUrl,
                    accessToken = serverConfig.token,
                    userId = serverConfig.userId
                )
                apiService.reportProgress(
                    config = config,
                    itemId = bookId,
                    positionTicks = positionTicks,
                    isPaused = true
                )
            }
        }
    }
}
