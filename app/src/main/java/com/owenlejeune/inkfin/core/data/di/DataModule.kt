package com.owenlejeune.inkfin.core.data.di

import com.owenlejeune.inkfin.core.data.dataloader.BookFileLoader
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.BookCache
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepository
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.LibraryRepository
import com.owenlejeune.inkfin.core.data.repository.LibraryRepositoryImpl
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val dataModule = module {
    single { BookCache() }
    single { UserPreferencesRepository(androidContext()) }
    single { BookFileLoader(File(androidContext().cacheDir, "books")) }

    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    single<LibraryRepository> { LibraryRepositoryImpl(get(), get(), get()) }
    single<BookReaderRepository> { BookReaderRepositoryImpl(get(), get(), get(), get()) }
}
