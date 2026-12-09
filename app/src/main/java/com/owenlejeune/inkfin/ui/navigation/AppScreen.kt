package com.owenlejeune.inkfin.ui.navigation

import androidx.navigation3.runtime.NavKey

sealed interface AppScreen : NavKey {
    data object Library : AppScreen

    data class BookDetail(
        val bookId: String
    ) : AppScreen

    data class Reader(
        val bookId: String
    ) : AppScreen
}
