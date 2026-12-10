package com.owenlejeune.inkfin.ui.navigation

import androidx.navigation3.runtime.NavKey
import org.koin.dsl.module

val navigationModule = module {
    single<Navigator<NavKey>> { BaseNavigator(AppScreen.Library) }
}
