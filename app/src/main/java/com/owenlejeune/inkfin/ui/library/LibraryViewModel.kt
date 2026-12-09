package com.owenlejeune.inkfin.ui.library

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.owenlejeune.inkfin.core.domain.model.Book
import com.owenlejeune.inkfin.core.domain.model.Library
import com.owenlejeune.inkfin.core.domain.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetLibrariesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import kotlinx.coroutines.flow.map

enum class SortOption {
    NAME_ASC,
    NAME_DESC,
    AUTHOR_ASC,
    AUTHOR_DESC,
    PROGRESS_DESC
}

enum class FilterStatus {
    ALL,
    UNREAD,
    IN_PROGRESS,
    COMPLETED,
    FAVORITES
}

data class LibraryUiState(
    val libraries: List<Library> = emptyList(),
    val selectedLibraryId: String? = null,
    val query: String = "",
    val username: String = "",
    val sortOption: SortOption = SortOption.NAME_ASC,
    val filterStatus: FilterStatus = FilterStatus.ALL,
    val isInitialLoading: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val getLibrariesUseCase: GetLibrariesUseCase,
    private val getBooksUseCase: GetBooksUseCase,
    private val authenticateUseCase: AuthenticateUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val books: StateFlow<List<Book>> = _uiState
        .flatMapLatest { state ->
            Log.d("InkFinDebug", "flatMapLatest books: selectedLibraryId=${state.selectedLibraryId}, query=${state.query}")
            getBooksUseCase(state.selectedLibraryId, state.query)
                .map { rawList ->
                    rawList
                        .filter { book ->
                            when (state.filterStatus) {
                                FilterStatus.ALL -> true
                                FilterStatus.UNREAD -> book.playedPercentage <= 0.0 && book.playbackPositionTicks == 0L
                                FilterStatus.IN_PROGRESS -> (book.playedPercentage > 0.0 && book.playedPercentage < 100.0) || (book.playbackPositionTicks > 0L && book.playedPercentage < 100.0)
                                FilterStatus.COMPLETED -> book.playedPercentage >= 100.0
                                FilterStatus.FAVORITES -> book.isFavorite
                            }
                        }
                        .sortedWith(
                            when (state.sortOption) {
                                SortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.effectiveSortName }
                                SortOption.NAME_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.effectiveSortName }
                                SortOption.AUTHOR_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.authors.firstOrNull() ?: it.seriesName ?: "" }
                                SortOption.AUTHOR_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.authors.firstOrNull() ?: it.seriesName ?: "" }
                                SortOption.PROGRESS_DESC -> compareByDescending { it.playedPercentage }
                            }
                        )
                }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val continueReadingBooks: StateFlow<List<Book>> = _uiState
        .distinctUntilChangedBy { it.selectedLibraryId }
        .flatMapLatest { state ->
            getBooksUseCase.continueReading(state.selectedLibraryId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            authenticateUseCase.serverConfigFlow
                .distinctUntilChangedBy { "${it.serverUrl}|${it.userId}|${it.token}|${it.username}" }
                .collect { config ->
                    Log.d(
                        "InkFinDebug",
                        "LibraryViewModel init collect serverConfig: tokenPresent=${!config.token.isNullOrEmpty()}, userId=${config.userId}, username=${config.username}"
                    )
                    _uiState.update { it.copy(username = config.username) }
                    if (!config.token.isNullOrEmpty() && !config.userId.isNullOrEmpty()) {
                        _uiState.update { it.copy(isInitialLoading = true, isLoading = true, errorMessage = null) }
                        loadLibrariesInternal()
                        refreshBooksInternal(markInitialLoadDone = true)
                    } else {
                        _uiState.update { it.copy(isInitialLoading = false, isLoading = false) }
                    }
                }
        }
    }

    fun loadLibraries() {
        viewModelScope.launch {
            loadLibrariesInternal()
        }
    }

    private suspend fun loadLibrariesInternal() {
        Log.d("InkFinDebug", "loadLibraries calling getLibrariesUseCase")
        getLibrariesUseCase().collect { result ->
            result.onSuccess { list ->
                Log.d("InkFinDebug", "loadLibraries onSuccess: ${list.size} libraries loaded")
                _uiState.update { it.copy(libraries = list) }
            }.onFailure { error ->
                Log.e("InkFinDebug", "loadLibraries onFailure: ${error.localizedMessage}", error)
                _uiState.update { it.copy(errorMessage = error.localizedMessage) }
            }
        }
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { it.copy(sortOption = option) }
    }

    fun setFilterStatus(status: FilterStatus) {
        _uiState.update { it.copy(filterStatus = status) }
    }

    fun resetFilterAndSort() {
        _uiState.update { it.copy(sortOption = SortOption.NAME_ASC, filterStatus = FilterStatus.ALL) }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authenticateUseCase.logout()
            onLoggedOut()
        }
    }

    fun selectLibrary(libraryId: String?) {
        Log.d("InkFinDebug", "selectLibrary: libraryId=$libraryId")
        _uiState.update { it.copy(selectedLibraryId = libraryId) }
        refreshBooks()
    }

    fun onQueryChanged(newQuery: String) {
        Log.d("InkFinDebug", "onQueryChanged: newQuery=$newQuery")
        _uiState.update { it.copy(query = newQuery) }
    }

    fun refreshBooks() {
        viewModelScope.launch {
            refreshBooksInternal(markInitialLoadDone = true)
        }
    }

    fun refreshContinueReading() {
        viewModelScope.launch {
            getBooksUseCase.refreshContinueReading(_uiState.value.selectedLibraryId)
        }
    }

    private suspend fun refreshBooksInternal(markInitialLoadDone: Boolean = false) {
        Log.d("InkFinDebug", "refreshBooks starting in ViewModel")
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        val state = _uiState.value
        val result = getBooksUseCase.refresh(state.selectedLibraryId, state.query.takeIf { it.isNotBlank() })
        result.onSuccess {
            Log.d("InkFinDebug", "refreshBooks onSuccess in ViewModel")
        }.onFailure { error ->
            Log.e("InkFinDebug", "refreshBooks onFailure in ViewModel: ${error.localizedMessage}", error)
            _uiState.update { it.copy(errorMessage = error.localizedMessage) }
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isInitialLoading = !markInitialLoadDone && it.isInitialLoading
            )
        }
    }
}
