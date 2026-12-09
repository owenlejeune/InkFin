package com.owenlejeune.inkfin.core.data.di

import com.owenlejeune.inkfin.core.data.viewmodel.BookDetailViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LoginViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.SplashViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { SplashViewModel(get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { LibraryViewModel(get(), get(), get(), get()) }
    viewModel { BookDetailViewModel(get()) }
    viewModel { ReaderViewModel(get(), get()) }
}
