package com.owenlejeune.inkfin.ui.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.owenlejeune.inkfin.core.domain.model.Book

@Composable
fun BookCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProgressOverlay: Boolean = false
) {
    val authorText = if (book.authors.isNotEmpty()) {
        book.authors.joinToString(", ")
    } else {
        book.seriesName ?: ""
    }
    val progressFraction = when {
        book.playedPercentage > 0.0 -> (book.playedPercentage / 100.0).toFloat().coerceIn(0.04f, 1f)
        book.playbackPositionTicks > 0L -> 0.05f
        else -> 0f
    }

    LibraryCard(
        title = book.name,
        subtitle = authorText,
        imageUrl = book.coverUrl,
        fallbackIcon = Icons.Rounded.Book,
        onClick = onClick,
        modifier = modifier,
        showProgressOverlay = showProgressOverlay,
        progressFraction = progressFraction
    )
}
