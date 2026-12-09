package com.owenlejeune.inkfin.ui.components.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.model.CollectionItem
import com.owenlejeune.inkfin.core.data.viewmodel.CollectionGroup

@Composable
fun CollectionCard(
    collectionItem: CollectionItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitleText = if (collectionItem.unplayedCount > 0) {
        stringResource(R.string.label_unplayed_count, collectionItem.unplayedCount)
    } else null

    LibraryCard(
        title = collectionItem.name,
        subtitle = subtitleText,
        imageUrl = collectionItem.coverUrl,
        fallbackIcon = Icons.Rounded.CollectionsBookmark,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun CollectionCard(
    collectionGroup: CollectionGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverUrl = collectionGroup.books.firstOrNull { !it.coverUrl.isNullOrEmpty() }?.coverUrl
    val count = collectionGroup.books.size
    val countText = if (count == 1) {
        stringResource(R.string.label_single_book_count)
    } else {
        stringResource(R.string.label_book_count, count)
    }

    LibraryCard(
        title = collectionGroup.collectionName,
        subtitle = countText,
        imageUrl = coverUrl,
        fallbackIcon = Icons.Rounded.CollectionsBookmark,
        onClick = onClick,
        modifier = modifier
    )
}
