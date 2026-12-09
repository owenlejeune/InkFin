package com.owenlejeune.inkfin.ui.navigation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay

@Composable
fun TwoPaneMasterDetailNavDisplay(
    navigation: Navigator<NavKey>,
    isExpanded: Boolean,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    isMasterScreen: (NavKey) -> Boolean = { it is AppScreen.Library },
    modifier: Modifier = Modifier,
) {
    val backStack = navigation.backStack

    val baseIndex = backStack.indexOfLast(isMasterScreen).coerceAtLeast(0)

    val detailBackStack = remember(backStack.toList(), baseIndex) {
        backStack.filterIndexed { index, _ -> index > baseIndex }
    }
    val showDetails = isExpanded && detailBackStack.isNotEmpty()

    PredictiveBackHandler(enabled = showDetails) {
        navigation.popBackStack()
    }

    if (!isExpanded || !showDetails) {
        val displayBackStack = if (isExpanded) {
            remember(backStack.toList(), baseIndex) {
                backStack.take(baseIndex + 1)
            }
        } else {
            backStack
        }
        NavDisplay(
            backStack = displayBackStack,
            onBack = { navigation.popBackStack() },
            entryProvider = entryProvider,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        val masterBackStack = remember(backStack.toList(), baseIndex) {
            backStack.take(baseIndex + 1)
        }

        Row(modifier = modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                NavDisplay(
                    backStack = masterBackStack,
                    onBack = { navigation.popBackStack() },
                    entryProvider = entryProvider,
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                NavDisplay(
                    backStack = detailBackStack,
                    onBack = { navigation.popBackStack() },
                    entryProvider = entryProvider,
                )
            }
        }
    }
}
