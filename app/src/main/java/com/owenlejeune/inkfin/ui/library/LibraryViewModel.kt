package com.owenlejeune.inkfin.ui.library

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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val libraries: List<Library> = emptyList(),
    val selectedLibraryId: String? = null,
    val query: String = "",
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
            getBooksUseCase(state.selectedLibraryId, state.query)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            authenticateUseCase.serverConfigFlow.collect { config ->
                if (!config.token.isNullOrEmpty() && !config.userId.isNullOrEmpty()) {
                    loadLibraries()
                    refreshBooks()
                }
            }
        }
    }

    fun loadLibraries() {
        viewModelScope.launch {
            getLibrariesUseCase().collect { result ->
                result.onSuccess { list ->
                    _uiState.update { it.copy(libraries = list) }
                }.onFailure { error ->
                    _uiState.update { it.copy(errorMessage = error.localizedMessage) }
                }
            }
        }
    }

    fun selectLibrary(libraryId: String?) {
        _uiState.update { it.copy(selectedLibraryId = libraryId) }
        refreshBooks()
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
    }

    fun refreshBooks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val state = _uiState.value
            val result = getBooksUseCase.refresh(state.selectedLibraryId, state.query)
            result.onFailure { error ->
                _uiState.update { it.copy(errorMessage = error.localizedMessage) }
            }
            _uiState.update { it.copy(isLoading = false) }
        }
    }
}
