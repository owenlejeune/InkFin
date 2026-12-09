package com.owenlejeune.inkfin.ui.navigation

import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.owenlejeune.inkfin.OnboardingActivity
import com.owenlejeune.inkfin.core.data.viewmodel.BookDetailViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import com.owenlejeune.inkfin.ui.screens.BookDetailScreen
import com.owenlejeune.inkfin.ui.screens.LibraryScreen
import com.owenlejeune.inkfin.ui.screens.ReaderScreen

fun inkFinEntryProvider(
    isExpanded: Boolean,
    navigation: Navigator<NavKey>,
    libraryViewModel: LibraryViewModel,
    detailViewModel: BookDetailViewModel,
    readerViewModel: ReaderViewModel
) = entryProvider {
    entry<AppScreen.Library> {
        val context = LocalContext.current
        val libraryState by libraryViewModel.uiState.collectAsState()
        val booksState by libraryViewModel.books.collectAsState()
        val continueReadingState by libraryViewModel.continueReadingBooks.collectAsState()
        val authorGroups by libraryViewModel.authorGroups.collectAsState()
        val collectionGroups by libraryViewModel.collectionGroups.collectAsState()
        val favoriteBooks by libraryViewModel.favoriteBooks.collectAsState()
        val activeAuthorBooks by libraryViewModel.activeAuthorBooks.collectAsState()
        val activeCollectionBooks by libraryViewModel.activeCollectionBooks.collectAsState()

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
                navigation.navigateTo(AppScreen.BookDetail(book.id))
            }
        )
    }

    detailNavEntries(
        navigation = navigation,
        detailViewModel = detailViewModel,
        readerViewModel = readerViewModel,
        libraryViewModel = libraryViewModel
    )
}

fun EntryProviderScope<NavKey>.detailNavEntries(
    navigation: Navigator<NavKey>,
    detailViewModel: BookDetailViewModel,
    readerViewModel: ReaderViewModel,
    libraryViewModel: LibraryViewModel
) {
    entry<AppScreen.BookDetail> { details ->
        val detailState by detailViewModel.uiState.collectAsState()
        BookDetailScreen(
            uiState = detailState,
            onBackClick = {
                libraryViewModel.refreshContinueReading()
                navigation.popBackStack()
            },
            onReadClick = { bookId ->
                readerViewModel.loadComic(bookId)
                navigation.navigateTo(AppScreen.Reader(bookId))
            }
        )
    }

    entry<AppScreen.Reader> { reader ->
        val readerState by readerViewModel.uiState.collectAsState()
        ReaderScreen(
            uiState = readerState,
            onBackClick = {
                readerViewModel.onCloseReader {
                    detailViewModel.loadBook(reader.bookId)
                    navigation.popBackStack()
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
