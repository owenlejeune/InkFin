package com.owenlejeune.inkfin.ui.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.domain.model.FolderItem

@Composable
fun FolderCard(
    folderItem: FolderItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitleText = if (folderItem.unplayedCount > 0) {
        stringResource(R.string.label_unplayed_count, folderItem.unplayedCount)
    } else null

    LibraryCard(
        title = folderItem.name,
        subtitle = subtitleText,
        imageUrl = folderItem.coverUrl,
        fallbackIcon = Icons.Rounded.Folder,
        onClick = onClick,
        modifier = modifier
    )
}
