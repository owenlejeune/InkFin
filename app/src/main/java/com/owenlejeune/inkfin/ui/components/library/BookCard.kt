package com.owenlejeune.inkfin.ui.components.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.owenlejeune.inkfin.core.data.model.Book

@Composable
fun BookCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProgressOverlay: Boolean = false
) {
    LibraryCard(
        title = book.name,
        subtitle = book.displayAuthor,
        imageUrl = book.coverUrl,
        fallbackIcon = Icons.Rounded.Book,
        onClick = onClick,
        modifier = modifier,
        showProgressOverlay = showProgressOverlay,
        progressFraction = book.progressFraction
    )
}
