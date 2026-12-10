package com.owenlejeune.inkfin.core.data.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.model.Book
import com.owenlejeune.inkfin.core.data.model.BookContent
import com.owenlejeune.inkfin.core.data.model.ComicPage
import com.owenlejeune.inkfin.core.data.model.EpubChapter
import com.owenlejeune.inkfin.core.data.model.ReadingProgress
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val bookId: String = "",
    val bookName: String = "",
    val pages: List<ComicPage> = emptyList(),
    val epubChapters: List<EpubChapter> = emptyList(),
    val isEpubMode: Boolean = false,
    val initialEpubFraction: Double = 0.0,
    val currentPageIndex: Int = 0,
    val totalPages: Int = 0,
    val hasChangedPage: Boolean = false,
    val isDualPageMode: Boolean = false,
    val isRightToLeft: Boolean = false,
    val showControls: Boolean = true,
    val isLoading: Boolean = false,
    val downloadProgress: Float? = null,
    val errorMessage: String? = null
) {
    val displayPage: Int
        get() = currentPageIndex + 1

    val maxPage: Int
        get() = totalPages.coerceAtLeast(1)

    val downloadPercentageText: Int?
        get() = downloadProgress?.let { (it * 100).toInt() }
}

class ReaderViewModel(
    val bookId: String,
    private val readerRepository: BookReaderRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState(bookId = bookId))
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val isRtl = userPreferencesRepository.isRightToLeftFlow.first()
            _uiState.update { it.copy(isRightToLeft = isRtl) }
        }
        loadComic(bookId)
    }

    fun loadComic(targetBookId: String = bookId) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    bookId = targetBookId,
                    pages = emptyList(),
                    epubChapters = emptyList(),
                    isEpubMode = false,
                    currentPageIndex = 0,
                    totalPages = 0,
                    hasChangedPage = false,
                    isLoading = true,
                    downloadProgress = null,
                    errorMessage = null
                )
            }

            var latestBook: Book? = null
            var detailsError: Throwable? = null

            readerRepository.getBookDetails(targetBookId).collect { result ->
                result.onSuccess { book ->
                    latestBook = book
                    _uiState.update { state -> state.copy(bookName = book.name) }
                }.onFailure { error ->
                    detailsError = error
                }
            }

            val resolvedBook = latestBook
            if (resolvedBook == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        downloadProgress = null,
                        errorMessage = detailsError?.localizedMessage ?: "Unable to load book details"
                    )
                }
                return@launch
            }

            val contentResult = readerRepository.loadBookContent(targetBookId) { progress ->
                _uiState.update { it.copy(downloadProgress = progress) }
            }

            contentResult.onSuccess { content ->
                val savedTicks = resolvedBook.playbackPositionTicks
                when (content) {
                    is BookContent.ImagePages -> {
                        val actualTotal = content.pages.size
                        val startPage = ReadingProgress.ticksToPage(savedTicks, actualTotal)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                downloadProgress = null,
                                isEpubMode = false,
                                pages = content.pages,
                                epubChapters = emptyList(),
                                totalPages = actualTotal,
                                currentPageIndex = startPage,
                                hasChangedPage = false
                            )
                        }
                        readerRepository.startReadingSession(
                            bookId = targetBookId,
                            currentPage = startPage,
                            totalPages = actualTotal,
                            isEpub = false
                        )
                    }
                    is BookContent.ReflowableEpub -> {
                        val actualTotal = content.chapters.size
                        val startChapter = resolveEpubChapterFromTicks(savedTicks, actualTotal)
                        val initialFraction = if (savedTicks > 0L) {
                            (savedTicks.toDouble() / ReadingProgress.EPUB_DURATION_TICKS.toDouble()).coerceIn(0.0, 1.0)
                        } else {
                            0.0
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                downloadProgress = null,
                                isEpubMode = true,
                                initialEpubFraction = initialFraction,
                                pages = emptyList(),
                                epubChapters = content.chapters,
                                totalPages = actualTotal,
                                currentPageIndex = startChapter,
                                hasChangedPage = false
                            )
                        }
                        readerRepository.startReadingSession(
                            bookId = targetBookId,
                            currentPage = startChapter,
                            totalPages = actualTotal,
                            isEpub = true
                        )
                    }
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        downloadProgress = null,
                        errorMessage = error.localizedMessage ?: "Failed to load book file"
                    )
                }
            }
        }
    }

    fun retryLoad() {
        val currentBookId = _uiState.value.bookId.ifEmpty { bookId }
        if (currentBookId.isNotEmpty()) {
            loadComic(currentBookId)
        }
    }

    fun onCloseReader(onComplete: () -> Unit = {}) {
        val state = _uiState.value
        if (state.bookId.isNotEmpty() && state.totalPages > 0 && state.hasChangedPage) {
            viewModelScope.launch {
                readerRepository.stopReadingSession(
                    bookId = state.bookId,
                    currentPage = state.currentPageIndex,
                    totalPages = state.totalPages,
                    isEpub = state.isEpubMode
                )
                onComplete()
            }
        } else {
            onComplete()
        }
    }

    fun updateEpubPagination(totalPages: Int, targetPageIndex: Int) {
        if (totalPages <= 0) return
        val clamped = targetPageIndex.coerceIn(0, totalPages - 1)
        _uiState.update { state ->
            if (state.totalPages == totalPages && state.currentPageIndex == clamped) {
                state
            } else {
                state.copy(
                    totalPages = totalPages,
                    currentPageIndex = clamped
                )
            }
        }
    }

    fun setDualPageMode(enabled: Boolean) {
        _uiState.update { it.copy(isDualPageMode = enabled) }
    }

    fun toggleControls() {
        _uiState.update { it.copy(showControls = !it.showControls) }
    }

    fun toggleRtl() {
        viewModelScope.launch {
            val newRtl = !_uiState.value.isRightToLeft
            _uiState.update { it.copy(isRightToLeft = newRtl) }
            userPreferencesRepository.setRightToLeft(newRtl)
        }
    }

    fun seekToPage(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(0, (state.totalPages - 1).coerceAtLeast(0))
        if (clamped != state.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = clamped, hasChangedPage = true) }
            saveProgress(clamped)
        }
    }

    fun nextPage() {
        val state = _uiState.value
        val step = if (state.isDualPageMode) 2 else 1
        val newIndex = (state.currentPageIndex + step).coerceAtMost((state.totalPages - 1).coerceAtLeast(0))
        if (newIndex != state.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = newIndex, hasChangedPage = true) }
            saveProgress(newIndex)
        }
    }

    fun previousPage() {
        val state = _uiState.value
        val step = if (state.isDualPageMode) 2 else 1
        val newIndex = (state.currentPageIndex - step).coerceAtLeast(0)
        if (newIndex != state.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = newIndex, hasChangedPage = true) }
            saveProgress(newIndex)
        }
    }

    private fun saveProgress(pageIndex: Int) {
        val state = _uiState.value
        if (state.bookId.isEmpty() || state.totalPages <= 0) return
        viewModelScope.launch {
            readerRepository.saveReadingProgress(
                bookId = state.bookId,
                currentPage = pageIndex,
                totalPages = state.totalPages,
                isEpub = state.isEpubMode
            )
        }
    }

    private fun resolveEpubChapterFromTicks(ticks: Long, chapterCount: Int): Int {
        if (ticks <= 0L || chapterCount <= 1) return 0
        val fraction = (ticks.toDouble() / ReadingProgress.EPUB_DURATION_TICKS.toDouble()).coerceIn(0.0, 1.0)
        return (fraction * chapterCount).toInt().coerceIn(0, chapterCount - 1)
    }
}
