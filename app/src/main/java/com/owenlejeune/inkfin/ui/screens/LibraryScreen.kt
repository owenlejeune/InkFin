package com.owenlejeune.inkfin.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.core.data.model.Book
import com.owenlejeune.inkfin.core.data.viewmodel.FilterStatus
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewMode
import com.owenlejeune.inkfin.core.data.viewmodel.SortOption
import com.owenlejeune.inkfin.ui.components.library.AppBarSearchField
import com.owenlejeune.inkfin.ui.components.library.AuthorCard
import com.owenlejeune.inkfin.ui.components.library.BookCard
import com.owenlejeune.inkfin.ui.components.library.CollectionCard
import com.owenlejeune.inkfin.ui.components.library.ContinueReadingCard
import com.owenlejeune.inkfin.ui.components.library.FilterSortBottomSheetContent
import com.owenlejeune.inkfin.ui.components.library.FolderCard
import com.owenlejeune.inkfin.ui.components.library.LibraryHeaderMenu
import com.owenlejeune.inkfin.ui.components.library.LibraryLoadingSkeleton
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    libraryViewModel: LibraryViewModel = koinViewModel(),
    onLogoutClick: () -> Unit = {},
    onBookClick: (Book) -> Unit
) {
    val uiState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val books by libraryViewModel.books.collectAsStateWithLifecycle()
    val continueReadingBooks by libraryViewModel.continueReadingBooks.collectAsStateWithLifecycle()
    val authorGroups by libraryViewModel.authorGroups.collectAsStateWithLifecycle()
    val collectionGroups by libraryViewModel.collectionGroups.collectAsStateWithLifecycle()
    val favoriteBooks by libraryViewModel.favoriteBooks.collectAsStateWithLifecycle()
    val activeAuthorBooks by libraryViewModel.activeAuthorBooks.collectAsStateWithLifecycle()
    val activeCollectionBooks by libraryViewModel.activeCollectionBooks.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasObservedFirstResume by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showProfileMenu by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (hasObservedFirstResume) {
                    libraryViewModel.refreshContinueReading()
                } else {
                    hasObservedFirstResume = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Box {
                        IconButton(onClick = { showProfileMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = stringResource(R.string.action_profile)
                            )
                        }

                        DropdownMenuPopup(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false }
                        ) {
                            DropdownMenuGroup(
                                shapes = MenuDefaults.groupShape(0, 2)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = uiState.username.ifBlank { stringResource(R.string.default_user) },
                                                style = MaterialTheme.typography.titleMediumEmphasized
                                            )
                                            Text(
                                                text = stringResource(R.string.label_logged_in),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {},
                                    enabled = false,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))

                            DropdownMenuGroup(
                                shapes = MenuDefaults.groupShape(1, 2)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_logout),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelLargeEmphasized
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showProfileMenu = false
                                        libraryViewModel.logout(onLogoutClick)
                                    }
                                )
                            }
                        }
                    }
                },
                title = {
                    AppBarSearchField(
                        query = uiState.query,
                        onQueryChange = libraryViewModel::onQueryChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp)
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showFilterSheet = true }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = stringResource(R.string.action_filter_sort),
                            tint = if (uiState.sortOption != SortOption.NAME_ASC || uiState.filterStatus != FilterStatus.ALL) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (uiState.isInitialLoading) {
            LibraryLoadingSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val gridState = rememberLazyGridState()
            val showContinueReading = uiState.query.isBlank() && continueReadingBooks.isNotEmpty() && uiState.selectedAuthor == null && uiState.selectedCollection == null

            PullToRefreshBox(
                isRefreshing = uiState.isLoading,
                onRefresh = libraryViewModel::refreshBooks,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (uiState.libraries.size > 1) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = uiState.selectedLibraryId == null,
                                    onClick = { libraryViewModel.selectLibrary(null) },
                                    label = { Text(stringResource(R.string.filter_all)) }
                                )
                            }
                            items(uiState.libraries, key = { it.id }) { library ->
                                FilterChip(
                                    selected = uiState.selectedLibraryId == library.id,
                                    onClick = { libraryViewModel.selectLibrary(library.id) },
                                    label = { Text(library.name) }
                                )
                            }
                        }
                    }

                    if (books.isEmpty() && !showContinueReading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = 32.dp,
                                    end = 32.dp,
                                    top = 32.dp,
                                    bottom = 32.dp + innerPadding.calculateBottomPadding()
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!uiState.errorMessage.isNullOrBlank()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = uiState.errorMessage ?: "",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = libraryViewModel::refreshBooks) {
                                        Text(stringResource(R.string.btn_retry))
                                    }
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.empty_library_message),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 120.dp),
                            state = gridState,
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                top = 12.dp,
                                end = 12.dp,
                                bottom = 12.dp + innerPadding.calculateBottomPadding()
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (showContinueReading) {
                                item(
                                    key = "continue_reading_header",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    Text(
                                        text = stringResource(R.string.section_continue_reading),
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                item(
                                    key = "continue_reading_row",
                                    span = { GridItemSpan(maxLineSpan) }
                                ) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(continueReadingBooks, key = { "resume_${it.id}" }) { book ->
                                            ContinueReadingCard(
                                                book = book,
                                                onClick = { onBookClick(book) }
                                            )
                                        }
                                    }
                                }
                            }

                            item(
                                key = "dynamic_library_header",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    LibraryHeaderMenu(
                                        currentViewMode = uiState.viewMode,
                                        selectedAuthor = uiState.selectedAuthor,
                                        selectedCollection = uiState.selectedCollection,
                                        selectedFolderName = uiState.selectedFolderName,
                                        onViewModeSelect = libraryViewModel::setViewMode
                                    )

                                    if (uiState.selectedAuthor != null) {
                                        FilterChip(
                                            selected = true,
                                            onClick = { libraryViewModel.selectAuthor(null) },
                                            label = { Text("← All Authors") }
                                        )
                                    } else if (uiState.selectedCollection != null) {
                                        FilterChip(
                                            selected = true,
                                            onClick = { libraryViewModel.selectCollection(null) },
                                            label = { Text("← All Collections") }
                                        )
                                    } else if (uiState.selectedFolderId != null) {
                                        FilterChip(
                                            selected = true,
                                            onClick = { libraryViewModel.selectFolder(null, null) },
                                            label = { Text("← All Folders") }
                                        )
                                    }
                                }
                            }

                            when (uiState.viewMode) {
                                LibraryViewMode.BOOKS -> {
                                    items(books, key = { it.id }) { book ->
                                        BookCard(book = book, onClick = { onBookClick(book) })
                                    }
                                }
                                LibraryViewMode.FOLDERS -> {
                                    if (uiState.folderItems.isEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Text(
                                                text = stringResource(R.string.empty_folders_message),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(32.dp),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        items(uiState.folderItems, key = { "folder_item_${it.id}" }) { item ->
                                            if (item.isFolder) {
                                                FolderCard(
                                                    folderItem = item,
                                                    onClick = { libraryViewModel.selectFolder(item.id, item.name) }
                                                )
                                            } else if (item.book != null) {
                                                BookCard(book = item.book, onClick = { onBookClick(item.book) })
                                            }
                                        }
                                    }
                                }
                                LibraryViewMode.AUTHORS -> {
                                    if (uiState.selectedAuthor == null) {
                                        if (uiState.authorPersons.isEmpty() && authorGroups.isEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }) {
                                                Text(
                                                    text = stringResource(R.string.empty_authors_message),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(32.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else if (uiState.authorPersons.isNotEmpty()) {
                                            items(uiState.authorPersons, key = { "person_${it.id}" }) { person ->
                                                val count = books.count { b ->
                                                    b.authors.any { a -> a.equals(person.name, ignoreCase = true) }
                                                }
                                                AuthorCard(
                                                    authorName = person.name,
                                                    imageUrl = person.imageUrl,
                                                    bookCount = count,
                                                    onClick = { libraryViewModel.selectAuthor(person.name) }
                                                )
                                            }
                                        } else {
                                            items(authorGroups, key = { "author_${it.authorName}" }) { authorGroup ->
                                                AuthorCard(
                                                    authorGroup = authorGroup,
                                                    onClick = { libraryViewModel.selectAuthor(authorGroup.authorName) }
                                                )
                                            }
                                        }
                                    } else {
                                        items(activeAuthorBooks, key = { it.id }) { book ->
                                            BookCard(book = book, onClick = { onBookClick(book) })
                                        }
                                    }
                                }
                                LibraryViewMode.COLLECTIONS -> {
                                    if (uiState.selectedCollection == null) {
                                        if (uiState.collectionItems.isEmpty() && collectionGroups.isEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }) {
                                                Text(
                                                    text = stringResource(R.string.empty_collections_message),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(32.dp),
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else if (uiState.collectionItems.isNotEmpty()) {
                                            items(uiState.collectionItems, key = { "coll_item_${it.id}" }) { item ->
                                                CollectionCard(
                                                    collectionItem = item,
                                                    onClick = { libraryViewModel.selectCollection(item.name) }
                                                )
                                            }
                                        } else {
                                            items(collectionGroups, key = { "coll_${it.collectionName}" }) { collGroup ->
                                                CollectionCard(
                                                    collectionGroup = collGroup,
                                                    onClick = { libraryViewModel.selectCollection(collGroup.collectionName) }
                                                )
                                            }
                                        }
                                    } else {
                                        items(activeCollectionBooks, key = { it.id }) { book ->
                                            BookCard(book = book, onClick = { onBookClick(book) })
                                        }
                                    }
                                }
                                LibraryViewMode.FAVORITES -> {
                                    if (favoriteBooks.isEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Text(
                                                text = stringResource(R.string.empty_favorites_message),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(32.dp),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        items(favoriteBooks, key = { it.id }) { book ->
                                            BookCard(book = book, onClick = { onBookClick(book) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            FilterSortBottomSheetContent(
                sortOption = uiState.sortOption,
                filterStatus = uiState.filterStatus,
                onSortOptionSelect = libraryViewModel::setSortOption,
                onFilterStatusSelect = libraryViewModel::setFilterStatus,
                onReset = libraryViewModel::resetFilterAndSort
            )
        }
    }
}
