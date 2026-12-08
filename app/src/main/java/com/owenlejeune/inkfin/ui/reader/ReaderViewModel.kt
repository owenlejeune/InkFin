package com.owenlejeune.inkfin.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.domain.model.ComicPage
import com.owenlejeune.inkfin.core.domain.repository.BookReaderRepository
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
    val currentPageIndex: Int = 0,
    val totalPages: Int = 0,
    val isDualPageMode: Boolean = false,
    val isRightToLeft: Boolean = false,
    val showControls: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ReaderViewModel(
    private val readerRepository: BookReaderRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val isRtl = userPreferencesRepository.isRightToLeftFlow.first()
            _uiState.update { it.copy(isRightToLeft = isRtl) }
        }
    }

    fun loadComic(bookId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(bookId = bookId, isLoading = true, errorMessage = null) }
            readerRepository.getBookDetails(bookId).collect { result ->
                result.onSuccess { book ->
                    val pageCount = book.pageCount
                    val startPage = if (book.playbackPositionTicks > 0 && pageCount > 0) {
                        (book.playbackPositionTicks / 10_000_000L).toInt().coerceIn(0, pageCount - 1)
                    } else 0

                    _uiState.update {
                        it.copy(
                            bookName = book.name,
                            totalPages = pageCount,
                            currentPageIndex = startPage
                        )
                    }

                    fetchPages(bookId, pageCount)
                }.onFailure { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.localizedMessage) }
                }
            }
        }
    }

    private suspend fun fetchPages(bookId: String, totalPages: Int) {
        val pagesResult = readerRepository.getComicPages(bookId, totalPages)
        pagesResult.onSuccess { list ->
            _uiState.update { it.copy(isLoading = false, pages = list) }
        }.onFailure { error ->
            _uiState.update { it.copy(isLoading = false, errorMessage = error.localizedMessage) }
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
        _uiState.update { it.copy(currentPageIndex = clamped) }
        saveProgress(clamped)
    }

    fun nextPage() {
        val state = _uiState.value
        val step = if (state.isDualPageMode) 2 else 1
        val newIndex = (state.currentPageIndex + step).coerceAtMost((state.totalPages - 1).coerceAtLeast(0))
        if (newIndex != state.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = newIndex) }
            saveProgress(newIndex)
        }
    }

    fun previousPage() {
        val state = _uiState.value
        val step = if (state.isDualPageMode) 2 else 1
        val newIndex = (state.currentPageIndex - step).coerceAtLeast(0)
        if (newIndex != state.currentPageIndex) {
            _uiState.update { it.copy(currentPageIndex = newIndex) }
            saveProgress(newIndex)
        }
    }

    private fun saveProgress(pageIndex: Int) {
        val state = _uiState.value
        viewModelScope.launch {
            readerRepository.saveReadingProgress(state.bookId, pageIndex, state.totalPages)
        }
    }
}
