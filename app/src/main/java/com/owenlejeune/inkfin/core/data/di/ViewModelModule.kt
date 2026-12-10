package com.owenlejeune.inkfin.core.data.di

import com.owenlejeune.inkfin.core.data.viewmodel.BookDetailViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LibraryViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.LoginViewModel
import com.owenlejeune.inkfin.core.data.viewmodel.ReaderViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { LoginViewModel(get()) }
    viewModel { LibraryViewModel(get(), get(), get(), get()) }
    viewModel { [bookId: String] -> BookDetailViewModel(bookId = bookId, readerRepository = get()) }
    viewModel { [bookId: String] -> ReaderViewModel(bookId = bookId, readerRepository = get(), userPreferencesRepository = get()) }
}
