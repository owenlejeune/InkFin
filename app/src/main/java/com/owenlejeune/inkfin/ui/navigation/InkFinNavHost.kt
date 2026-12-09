package com.owenlejeune.inkfin.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.loader.BookFileLoader
import com.owenlejeune.inkfin.core.data.repository.AuthRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.BookCache
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.LibraryRepositoryImpl
import com.owenlejeune.inkfin.core.domain.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetLibrariesUseCase
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.ui.detail.BookDetailScreen
import com.owenlejeune.inkfin.ui.detail.BookDetailViewModel
import com.owenlejeune.inkfin.ui.library.LibraryScreen
import com.owenlejeune.inkfin.ui.library.LibraryViewModel
import com.owenlejeune.inkfin.ui.reader.ReaderScreen
import com.owenlejeune.inkfin.ui.reader.ReaderViewModel
import java.io.File
import android.app.Activity
import android.content.Intent
import com.owenlejeune.inkfin.ui.auth.OnboardingActivity

sealed interface Screen {
    data object Library : Screen
    data class BookDetail(val bookId: String) : Screen
    data class Reader(val bookId: String) : Screen
}

@Composable
fun InkFinNavHost() {
    val context = LocalContext.current

    // Initialize dependencies
    val apiService = remember { JellyfinApiService() }
    val bookCache = remember { BookCache() }
    val prefsRepo = remember { UserPreferencesRepository(context) }
    val bookFileLoader = remember { BookFileLoader(File(context.cacheDir, "books")) }

    val authRepository = remember { AuthRepositoryImpl(apiService, prefsRepo) }
    val libraryRepository = remember { LibraryRepositoryImpl(apiService, bookCache, prefsRepo) }
    val readerRepository = remember { BookReaderRepositoryImpl(apiService, bookCache, prefsRepo, bookFileLoader) }

    val authenticateUseCase = remember { AuthenticateUseCase(authRepository) }
    val getLibrariesUseCase = remember { GetLibrariesUseCase(libraryRepository) }
    val getBooksUseCase = remember { GetBooksUseCase(libraryRepository) }

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Library) }

    val libraryViewModel: LibraryViewModel = viewModel {
        LibraryViewModel(getLibrariesUseCase, getBooksUseCase, authenticateUseCase, libraryRepository)
    }
    val detailViewModel: BookDetailViewModel = viewModel { BookDetailViewModel(readerRepository) }
    val readerViewModel: ReaderViewModel = viewModel { ReaderViewModel(readerRepository, prefsRepo) }

    val libraryState by libraryViewModel.uiState.collectAsState()
    val booksState by libraryViewModel.books.collectAsState()
    val continueReadingState by libraryViewModel.continueReadingBooks.collectAsState()
    val detailState by detailViewModel.uiState.collectAsState()
    val readerState by readerViewModel.uiState.collectAsState()

    when (val screen = currentScreen) {
        is Screen.Library -> {
            LibraryScreen(
                uiState = libraryState,
                books = booksState,
                continueReadingBooks = continueReadingState,
                onLibrarySelect = libraryViewModel::selectLibrary,
                onQueryChange = libraryViewModel::onQueryChanged,
                onViewModeSelect = libraryViewModel::setViewMode,
                onAuthorSelect = libraryViewModel::selectAuthor,
                onCollectionSelect = libraryViewModel::selectCollection,
                onFolderSelect = libraryViewModel::selectFolder,
                onSortOptionSelect = libraryViewModel::setSortOption,
                onFilterStatusSelect = libraryViewModel::setFilterStatus,
                onResetFilterAndSort = libraryViewModel::resetFilterAndSort,
                onRefresh = libraryViewModel::refreshBooks,
                onForegroundResume = libraryViewModel::refreshContinueReading,
                onLogoutClick = {
                    libraryViewModel.logout {
                        val intent = Intent(context, OnboardingActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        context.startActivity(intent)
                        (context as? Activity)?.finish()
                    }
                },
                onBookClick = { book ->
                    detailViewModel.loadBook(book.id)
                    currentScreen = Screen.BookDetail(book.id)
                }
            )
        }
        is Screen.BookDetail -> {
            BookDetailScreen(
                uiState = detailState,
                onBackClick = {
                    libraryViewModel.refreshContinueReading()
                    currentScreen = Screen.Library
                },
                onReadClick = { bookId ->
                    readerViewModel.loadComic(bookId)
                    currentScreen = Screen.Reader(bookId)
                }
            )
        }
        is Screen.Reader -> {
            ReaderScreen(
                uiState = readerState,
                onBackClick = {
                    currentScreen = Screen.BookDetail(screen.bookId)
                    readerViewModel.onCloseReader {
                        detailViewModel.loadBook(screen.bookId)
                    }
                },
                onNextPage = readerViewModel::nextPage,
                onPreviousPage = readerViewModel::previousPage,
                onSeekToPage = readerViewModel::seekToPage,
                onToggleControls = readerViewModel::toggleControls,
                onToggleDualPage = readerViewModel::setDualPageMode,
                onToggleRtl = readerViewModel::toggleRtl,
                onEpubPaginationUpdated = readerViewModel::updateEpubPagination,
                onRetry = readerViewModel::retryLoad
            )
        }
    }
}
