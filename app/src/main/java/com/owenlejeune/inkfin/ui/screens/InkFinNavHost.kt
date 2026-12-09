package com.owenlejeune.inkfin.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.owenlejeune.inkfin.OnboardingActivity
import com.owenlejeune.inkfin.core.data.viewmodel.BookDetailViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import org.koin.androidx.compose.koinViewModel

sealed interface Screen {
    data object Library : Screen
    data class BookDetail(val bookId: String) : Screen
    data class Reader(val bookId: String) : Screen
}

@Composable
fun InkFinNavHost() {
    val context = LocalContext.current

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Library) }

    val libraryViewModel: LibraryViewModel = koinViewModel()
    val detailViewModel: BookDetailViewModel = koinViewModel()
    val readerViewModel: ReaderViewModel = koinViewModel()

    val libraryState by libraryViewModel.uiState.collectAsState()
    val booksState by libraryViewModel.books.collectAsState()
    val continueReadingState by libraryViewModel.continueReadingBooks.collectAsState()
    val authorGroups by libraryViewModel.authorGroups.collectAsState()
    val collectionGroups by libraryViewModel.collectionGroups.collectAsState()
    val favoriteBooks by libraryViewModel.favoriteBooks.collectAsState()
    val activeAuthorBooks by libraryViewModel.activeAuthorBooks.collectAsState()
    val activeCollectionBooks by libraryViewModel.activeCollectionBooks.collectAsState()

    val detailState by detailViewModel.uiState.collectAsState()
    val readerState by readerViewModel.uiState.collectAsState()

    when (val screen = currentScreen) {
        is Screen.Library -> {
            LibraryScreen(
                uiState = libraryState,
                books = booksState,
                continueReadingBooks = continueReadingState,
                authorGroups = authorGroups,
                collectionGroups = collectionGroups,
                favoriteBooks = favoriteBooks,
                activeAuthorBooks = activeAuthorBooks,
                activeCollectionBooks = activeCollectionBooks,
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
