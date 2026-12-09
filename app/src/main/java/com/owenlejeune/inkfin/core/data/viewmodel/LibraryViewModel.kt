package com.owenlejeune.inkfin.core.data.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.owenlejeune.inkfin.core.data.model.AuthorPerson
import com.owenlejeune.inkfin.core.data.model.Book
import com.owenlejeune.inkfin.core.data.model.CollectionItem
import com.owenlejeune.inkfin.core.data.model.FolderItem
import com.owenlejeune.inkfin.core.data.model.Library
import com.owenlejeune.inkfin.core.data.repository.LibraryRepository
import com.owenlejeune.inkfin.core.data.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetLibrariesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryViewMode {
    BOOKS,
    AUTHORS,
    FOLDERS,
    COLLECTIONS,
    FAVORITES
}

data class AuthorGroup(
    val authorName: String,
    val imageUrl: String? = null,
    val books: List<Book> = emptyList()
)

data class CollectionGroup(
    val collectionName: String,
    val books: List<Book>
)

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
    val viewMode: LibraryViewMode = LibraryViewMode.BOOKS,
    val selectedAuthor: String? = null,
    val selectedCollection: String? = null,
    val selectedFolderId: String? = null,
    val selectedFolderName: String? = null,
    val folderItems: List<FolderItem> = emptyList(),
    val collectionItems: List<CollectionItem> = emptyList(),
    val sortOption: SortOption = SortOption.NAME_ASC,
    val filterStatus: FilterStatus = FilterStatus.ALL,
    val authorPersons: List<AuthorPerson> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val getLibrariesUseCase: GetLibrariesUseCase,
    private val getBooksUseCase: GetBooksUseCase,
    private val authenticateUseCase: AuthenticateUseCase,
    private val libraryRepository: LibraryRepository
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
                                SortOption.AUTHOR_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayAuthor }
                                SortOption.AUTHOR_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.displayAuthor }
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

    val authorGroups: StateFlow<List<AuthorGroup>> = books
        .map { rawBooks ->
            rawBooks.flatMap { book ->
                if (book.authors.isNotEmpty()) {
                    book.authors.map { author -> author to book }
                } else {
                    listOf((book.seriesName?.ifBlank { null } ?: "Unknown Author") to book)
                }
            }.groupBy({ it.first }, { it.second })
                .map { (author, authorBooks) -> AuthorGroup(authorName = author, books = authorBooks.distinctBy { it.id }) }
                .sortedBy { it.authorName.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val collectionGroups: StateFlow<List<CollectionGroup>> = books
        .map { rawBooks ->
            rawBooks.mapNotNull { book ->
                val coll = book.seriesName?.takeIf { it.isNotBlank() } ?: book.tags.firstOrNull()?.takeIf { it.isNotBlank() }
                if (coll != null) coll to book else null
            }.groupBy({ it.first }, { it.second })
                .map { (coll, collBooks) -> CollectionGroup(collectionName = coll, books = collBooks.distinctBy { it.id }) }
                .sortedBy { it.collectionName.lowercase() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteBooks: StateFlow<List<Book>> = books
        .map { rawBooks -> rawBooks.filter { it.isFavorite } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAuthorBooks: StateFlow<List<Book>> = combine(books, _uiState.map { it.selectedAuthor }.distinctUntilChanged()) { rawBooks, selectedAuthor ->
        if (selectedAuthor != null) {
            rawBooks.filter { book ->
                book.authors.any { it.equals(selectedAuthor, ignoreCase = true) } ||
                    (book.authors.isEmpty() && book.seriesName?.equals(selectedAuthor, ignoreCase = true) == true)
            }
        } else emptyList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeCollectionBooks: StateFlow<List<Book>> = combine(books, _uiState.map { it.selectedCollection }.distinctUntilChanged()) { rawBooks, selectedCollection ->
        if (selectedCollection != null) {
            rawBooks.filter { book ->
                book.seriesName?.equals(selectedCollection, ignoreCase = true) == true ||
                    book.tags.any { it.equals(selectedCollection, ignoreCase = true) }
            }
        } else emptyList()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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
                        viewModelScope.launch { loadLibrariesInternal() }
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
        runCatching {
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
    }

    fun setViewMode(mode: LibraryViewMode) {
        _uiState.update {
            it.copy(
                viewMode = mode,
                selectedAuthor = null,
                selectedCollection = null,
                selectedFolderId = null,
                selectedFolderName = null
            )
        }
        when (mode) {
            LibraryViewMode.AUTHORS -> {
                if (_uiState.value.authorPersons.isEmpty()) {
                    viewModelScope.launch { fetchAuthorsInternal() }
                }
            }
            LibraryViewMode.FOLDERS -> {
                viewModelScope.launch { fetchFolderItemsInternal() }
            }
            LibraryViewMode.COLLECTIONS -> {
                viewModelScope.launch { fetchCollectionsInternal() }
            }
            else -> {}
        }
    }

    private suspend fun fetchCollectionsInternal() {
        val state = _uiState.value
        val result = libraryRepository.getCollections(state.selectedLibraryId)
        result.onSuccess { list ->
            _uiState.update { it.copy(collectionItems = list) }
        }.onFailure { e ->
            Log.e("InkFinDebug", "fetchCollectionsInternal error", e)
        }
    }

    fun selectFolder(folderId: String?, folderName: String?) {
        _uiState.update {
            it.copy(
                selectedFolderId = folderId,
                selectedFolderName = folderName
            )
        }
        viewModelScope.launch {
            fetchFolderItemsInternal()
        }
    }

    private suspend fun fetchFolderItemsInternal() {
        val state = _uiState.value
        val result = libraryRepository.getFolderItems(state.selectedLibraryId, state.selectedFolderId)
        result.onSuccess { list ->
            _uiState.update { it.copy(folderItems = list) }
        }.onFailure { e ->
            Log.e("InkFinDebug", "fetchFolderItemsInternal error", e)
        }
    }

    fun selectAuthor(authorName: String?) {
        _uiState.update { it.copy(selectedAuthor = authorName) }
    }

    fun selectCollection(collectionName: String?) {
        _uiState.update { it.copy(selectedCollection = collectionName) }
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

    private suspend fun fetchAuthorsInternal() {
        val result = libraryRepository.getAuthors(_uiState.value.selectedLibraryId)
        result.onSuccess { list ->
            _uiState.update { it.copy(authorPersons = list) }
        }
    }

    private suspend fun refreshBooksInternal(markInitialLoadDone: Boolean = false) {
        Log.d("InkFinDebug", "refreshBooks starting in ViewModel")
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val state = _uiState.value
            runCatching { fetchAuthorsInternal() }
            val result = getBooksUseCase.refresh(state.selectedLibraryId, state.query.takeIf { it.isNotBlank() })
            result.onSuccess {
                Log.d("InkFinDebug", "refreshBooks onSuccess in ViewModel")
            }.onFailure { error ->
                Log.e("InkFinDebug", "refreshBooks onFailure in ViewModel: ${error.localizedMessage}", error)
                _uiState.update { it.copy(errorMessage = error.localizedMessage) }
            }
        } finally {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isInitialLoading = if (markInitialLoadDone) false else it.isInitialLoading
                )
            }
        }
    }
}
