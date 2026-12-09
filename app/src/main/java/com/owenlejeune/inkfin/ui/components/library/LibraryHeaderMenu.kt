package com.owenlejeune.inkfin.ui.components.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewMode

@Composable
fun LibraryHeaderMenu(
    currentViewMode: LibraryViewMode,
    selectedAuthor: String?,
    selectedCollection: String?,
    selectedFolderName: String? = null,
    onViewModeSelect: (LibraryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val headerText = when {
        selectedAuthor != null -> stringResource(R.string.label_author_books, selectedAuthor)
        selectedCollection != null -> stringResource(R.string.label_collection_books, selectedCollection)
        selectedFolderName != null -> stringResource(R.string.label_folder_path, selectedFolderName)
        else -> when (currentViewMode) {
            LibraryViewMode.BOOKS -> stringResource(R.string.view_mode_books)
            LibraryViewMode.AUTHORS -> stringResource(R.string.view_mode_authors)
            LibraryViewMode.FOLDERS -> stringResource(R.string.view_mode_folders)
            LibraryViewMode.COLLECTIONS -> stringResource(R.string.view_mode_collections)
            LibraryViewMode.FAVORITES -> stringResource(R.string.view_mode_favorites)
        }
    }

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable { expanded = true }
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = headerText,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_mode_books)) },
                leadingIcon = { Icon(Icons.Rounded.Book, contentDescription = null) },
                onClick = {
                    expanded = false
                    onViewModeSelect(LibraryViewMode.BOOKS)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_mode_authors)) },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                onClick = {
                    expanded = false
                    onViewModeSelect(LibraryViewMode.AUTHORS)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_mode_folders)) },
                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                onClick = {
                    expanded = false
                    onViewModeSelect(LibraryViewMode.FOLDERS)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_mode_collections)) },
                leadingIcon = { Icon(Icons.Rounded.CollectionsBookmark, contentDescription = null) },
                onClick = {
                    expanded = false
                    onViewModeSelect(LibraryViewMode.COLLECTIONS)
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_mode_favorites)) },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null) },
                onClick = {
                    expanded = false
                    onViewModeSelect(LibraryViewMode.FAVORITES)
                }
            )
        }
    }
}
