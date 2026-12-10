package com.owenlejeune.inkfin.ui.screens

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.window.core.layout.WindowSizeClass
import com.owenlejeune.inkfin.ui.helpers.isExpandedWidth
import com.owenlejeune.inkfin.ui.navigation.Navigator
import com.owenlejeune.inkfin.ui.navigation.TwoPaneMasterDetailNavDisplay
import com.owenlejeune.inkfin.ui.navigation.inkFinEntryProvider
import org.koin.compose.koinInject

@Composable
fun InkFinNavHost(
    modifier: Modifier = Modifier,
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfo().windowSizeClass,
    navigation: Navigator<NavKey> = koinInject()
) {
    val isExpanded = windowSizeClass.isExpandedWidth

    TwoPaneMasterDetailNavDisplay(
        navigation = navigation,
        isExpanded = isExpanded,
        entryProvider = inkFinEntryProvider(
            isExpanded = isExpanded,
            navigation = navigation
        ),
        modifier = modifier
    )
}
