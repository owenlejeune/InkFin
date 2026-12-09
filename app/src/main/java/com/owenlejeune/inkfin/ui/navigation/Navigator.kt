package com.owenlejeune.inkfin.ui.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey

@Stable
interface Navigator<T : NavKey> {
    val backStack: SnapshotStateList<T>
    fun navigateTo(screen: T)
    fun popBackStack()
    fun replaceCurrent(screen: T)
    fun clearAndStartWith(screen: T)
}

open class BaseNavigator<T : NavKey>(
    initialScreen: T
) : Navigator<T> {
    override val backStack: SnapshotStateList<T> = mutableStateListOf(initialScreen)

    override fun navigateTo(screen: T) {
        backStack.add(screen)
    }

    override fun popBackStack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.size - 1)
        }
    }

    override fun replaceCurrent(screen: T) {
        if (backStack.isNotEmpty()) {
            backStack.removeAt(backStack.size - 1)
        }
        backStack.add(screen)
    }

    override fun clearAndStartWith(screen: T) {
        backStack.clear()
        backStack.add(screen)
    }
}
