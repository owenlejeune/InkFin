package com.owenlejeune.inkfin.core.data.di

import android.content.Context
import com.owenlejeune.inkfin.core.client.JellyfinApiService
import com.owenlejeune.inkfin.core.data.dataloader.BookFileLoader
import com.owenlejeune.inkfin.core.data.datastore.UserPreferencesRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepository
import com.owenlejeune.inkfin.core.data.repository.AuthRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.BookCache
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepository
import com.owenlejeune.inkfin.core.data.repository.BookReaderRepositoryImpl
import com.owenlejeune.inkfin.core.data.repository.LibraryRepository
import com.owenlejeune.inkfin.core.data.repository.LibraryRepositoryImpl
import com.owenlejeune.inkfin.core.data.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetLibrariesUseCase
import com.owenlejeune.inkfin.core.data.usecase.LoadComicPagesUseCase
import com.owenlejeune.inkfin.core.data.usecase.SyncReadingProgressUseCase
import com.owenlejeune.inkfin.core.data.usecase.ValidateSessionUseCase
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val apiService: JellyfinApiService by lazy { JellyfinApiService() }
    val bookCache: BookCache by lazy { BookCache() }
    val prefsRepo: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val bookFileLoader: BookFileLoader by lazy { BookFileLoader(File(appContext.cacheDir, "books")) }

    val authRepository: AuthRepository by lazy { AuthRepositoryImpl(apiService, prefsRepo) }
    val libraryRepository: LibraryRepository by lazy { LibraryRepositoryImpl(apiService, bookCache, prefsRepo) }
    val readerRepository: BookReaderRepository by lazy { BookReaderRepositoryImpl(apiService, bookCache, prefsRepo, bookFileLoader) }

    val validateSessionUseCase: ValidateSessionUseCase by lazy { ValidateSessionUseCase(authRepository) }
    val authenticateUseCase: AuthenticateUseCase by lazy { AuthenticateUseCase(authRepository) }
    val getLibrariesUseCase: GetLibrariesUseCase by lazy { GetLibrariesUseCase(libraryRepository) }
    val getBooksUseCase: GetBooksUseCase by lazy { GetBooksUseCase(libraryRepository) }
    val loadComicPagesUseCase: LoadComicPagesUseCase by lazy { LoadComicPagesUseCase(readerRepository) }
    val syncReadingProgressUseCase: SyncReadingProgressUseCase by lazy { SyncReadingProgressUseCase(readerRepository) }
}
