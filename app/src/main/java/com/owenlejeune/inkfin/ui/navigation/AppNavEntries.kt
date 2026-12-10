package com.owenlejeune.inkfin.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import com.owenlejeune.inkfin.ui.screens.BookDetailScreen
import com.owenlejeune.inkfin.ui.screens.LibraryScreen
import com.owenlejeune.inkfin.ui.screens.ReaderScreen

fun inkFinEntryProvider(
    isExpanded: Boolean,
    navigation: Navigator<NavKey>
) = entryProvider {
    entry<AppScreen.Library> {
        LibraryScreen(
            onBookClick = { book ->
                navigation.navigateTo(AppScreen.BookDetail(book.id))
            }
        )
    }

    detailNavEntries(
        navigation = navigation,
        isExpanded = isExpanded
    )
}

fun EntryProviderScope<NavKey>.detailNavEntries(
    navigation: Navigator<NavKey>,
    isExpanded: Boolean = false
) {
    entry<AppScreen.BookDetail> { details ->
        BookDetailScreen(
            bookId = details.bookId,
            onBackClick = {
                navigation.popBackStack()
            },
            onReadClick = { bookId ->
                navigation.navigateTo(AppScreen.Reader(bookId))
            }
        )
    }

    entry<AppScreen.Reader> { reader ->
        ReaderScreen(
            bookId = reader.bookId,
            onBackClick = {
                navigation.popBackStack()
            }
        )
    }
}
