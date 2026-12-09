package com.owenlejeune.inkfin.ui.library.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.owenlejeune.inkfin.core.domain.model.Book

@Composable
fun ContinueReadingCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BookCard(
        book = book,
        onClick = onClick,
        showProgressOverlay = true,
        modifier = modifier.width(120.dp)
    )
}
