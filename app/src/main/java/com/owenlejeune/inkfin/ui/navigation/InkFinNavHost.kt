package com.owenlejeune.inkfin.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.owenlejeune.inkfin.core.data.database.InkFinDatabase
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.LibraryRepositoryImpl
import com.owenlejeune.inkfin.core.domain.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.domain.usecase.GetLibrariesUseCase
import com.owenlejeune.inkfin.core.network.JellyfinApiService
import com.owenlejeune.inkfin.ui.auth.LoginScreen
import com.owenlejeune.inkfin.ui.auth.LoginViewModel
import com.owenlejeune.inkfin.ui.detail.BookDetailScreen
import com.owenlejeune.inkfin.ui.detail.BookDetailViewModel
import com.owenlejeune.inkfin.ui.library.LibraryScreen
import com.owenlejeune.inkfin.ui.library.LibraryViewModel
import com.owenlejeune.inkfin.ui.reader.ReaderScreen
import com.owenlejeune.inkfin.ui.reader.ReaderViewModel

sealed interface Screen {
    data object Login : Screen
    data object Library : Screen
    data class BookDetail(val bookId: String) : Screen
    data class Reader(val bookId: String) : Screen
}

@Composable
fun InkFinNavHost() {
    val context = LocalContext.current

    // Initialize dependencies
    val apiService = remember { JellyfinApiService() }
    val database = remember { InkFinDatabase.getInstance(context) }
    val prefsRepo = remember { UserPreferencesRepository(context) }

    val authRepository = remember { AuthRepositoryImpl(apiService, prefsRepo) }
    val libraryRepository = remember { LibraryRepositoryImpl(apiService, database.bookDao(), prefsRepo) }
    val readerRepository = remember { BookReaderRepositoryImpl(apiService, database.bookDao(), prefsRepo) }

    val authenticateUseCase = remember { AuthenticateUseCase(authRepository) }
    val getLibrariesUseCase = remember { GetLibrariesUseCase(libraryRepository) }
    val getBooksUseCase = remember { GetBooksUseCase(libraryRepository) }

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Login) }

    val loginViewModel: LoginViewModel = viewModel { LoginViewModel(authenticateUseCase) }
    val libraryViewModel: LibraryViewModel = viewModel { LibraryViewModel(getLibrariesUseCase, getBooksUseCase, authenticateUseCase) }
    val detailViewModel: BookDetailViewModel = viewModel { BookDetailViewModel(readerRepository) }
    val readerViewModel: ReaderViewModel = viewModel { ReaderViewModel(readerRepository, prefsRepo) }

    val loginState by loginViewModel.uiState.collectAsState()
    val libraryState by libraryViewModel.uiState.collectAsState()
    val booksState by libraryViewModel.books.collectAsState()
    val detailState by detailViewModel.uiState.collectAsState()
    val readerState by readerViewModel.uiState.collectAsState()

    LaunchedEffect(loginState.isAuthenticated) {
        if (loginState.isAuthenticated) {
            libraryViewModel.loadLibraries()
            libraryViewModel.refreshBooks()
            if (currentScreen is Screen.Login) {
                currentScreen = Screen.Library
            }
        }
    }

    when (val screen = currentScreen) {
        is Screen.Login -> {
            LoginScreen(
                uiState = loginState,
                onServerUrlChanged = loginViewModel::onServerUrlChanged,
                onUsernameChanged = loginViewModel::onUsernameChanged,
                onPasswordChanged = loginViewModel::onPasswordChanged,
                onLoginClick = loginViewModel::login
            )
        }
        is Screen.Library -> {
            LibraryScreen(
                uiState = libraryState,
                books = booksState,
                onLibrarySelect = libraryViewModel::selectLibrary,
                onQueryChange = libraryViewModel::onQueryChanged,
                onRefresh = libraryViewModel::refreshBooks,
                onBookClick = { book ->
                    detailViewModel.loadBook(book.id)
                    currentScreen = Screen.BookDetail(book.id)
                }
            )
        }
        is Screen.BookDetail -> {
            BookDetailScreen(
                uiState = detailState,
                onBackClick = { currentScreen = Screen.Library },
                onReadClick = { bookId ->
                    readerViewModel.loadComic(bookId)
                    currentScreen = Screen.Reader(bookId)
                }
            )
        }
        is Screen.Reader -> {
            ReaderScreen(
                uiState = readerState,
                onBackClick = { currentScreen = Screen.BookDetail(screen.bookId) },
                onNextPage = readerViewModel::nextPage,
                onPreviousPage = readerViewModel::previousPage,
                onSeekToPage = readerViewModel::seekToPage,
                onToggleControls = readerViewModel::toggleControls,
                onToggleDualPage = readerViewModel::setDualPageMode,
                onToggleRtl = readerViewModel::toggleRtl
            )
        }
    }
}
