package com.owenlejeune.inkfin.ui.components.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.viewmodel.AuthorGroup

@Composable
fun AuthorCard(
    authorName: String,
    imageUrl: String?,
    bookCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countText = if (bookCount > 0) {
        if (bookCount == 1) {
            stringResource(R.string.label_single_book_count)
        } else {
            stringResource(R.string.label_book_count, bookCount)
        }
    } else null

    LibraryCard(
        title = authorName,
        subtitle = countText,
        imageUrl = imageUrl,
        fallbackIcon = Icons.Rounded.Person,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun AuthorCard(
    authorGroup: AuthorGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverUrl = authorGroup.imageUrl ?: authorGroup.books.firstOrNull { !it.coverUrl.isNullOrEmpty() }?.coverUrl
    AuthorCard(
        authorName = authorGroup.authorName,
        imageUrl = coverUrl,
        bookCount = authorGroup.books.size,
        onClick = onClick,
        modifier = modifier
    )
}
