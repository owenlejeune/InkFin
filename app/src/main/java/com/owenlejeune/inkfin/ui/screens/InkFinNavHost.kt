package com.owenlejeune.inkfin.ui.screens

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.window.core.layout.WindowWidthSizeClass
import com.owenlejeune.inkfin.core.data.viewmodel.BookDetailViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import com.owenlejeune.inkfin.ui.navigation.AppScreen
import com.owenlejeune.inkfin.ui.navigation.BaseNavigator
import com.owenlejeune.inkfin.ui.navigation.Navigator
import com.owenlejeune.inkfin.ui.navigation.TwoPaneMasterDetailNavDisplay
import com.owenlejeune.inkfin.ui.navigation.inkFinEntryProvider
import org.koin.androidx.compose.koinViewModel

@Composable
fun InkFinNavHost(
    modifier: Modifier = Modifier,
    navigation: Navigator<NavKey> = remember { BaseNavigator(AppScreen.Library) }
) {
    val windowAdaptiveInfo = currentWindowAdaptiveInfo()
    val isExpanded = windowAdaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED

    val libraryViewModel: LibraryViewModel = koinViewModel()
    val detailViewModel: BookDetailViewModel = koinViewModel()
    val readerViewModel: ReaderViewModel = koinViewModel()

    val entryProvider = remember(isExpanded, navigation, libraryViewModel, detailViewModel, readerViewModel) {
        inkFinEntryProvider(
            isExpanded = isExpanded,
            navigation = navigation,
            libraryViewModel = libraryViewModel,
            detailViewModel = detailViewModel,
            readerViewModel = readerViewModel
        )
    }

    TwoPaneMasterDetailNavDisplay(
        navigation = navigation,
        isExpanded = isExpanded,
        entryProvider = entryProvider,
        modifier = modifier
    )
}
