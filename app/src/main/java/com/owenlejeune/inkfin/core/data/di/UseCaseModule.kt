package com.owenlejeune.inkfin.core.data.di

import com.owenlejeune.inkfin.core.data.usecase.AuthenticateUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetBooksUseCase
import com.owenlejeune.inkfin.core.data.usecase.GetLibrariesUseCase
import com.owenlejeune.inkfin.core.data.usecase.LoadComicPagesUseCase
import com.owenlejeune.inkfin.core.data.usecase.SyncReadingProgressUseCase
import com.owenlejeune.inkfin.core.data.usecase.ValidateSessionUseCase
import org.koin.dsl.module

val useCaseModule = module {
    factory { ValidateSessionUseCase(get()) }
    factory { AuthenticateUseCase(get()) }
    factory { GetLibrariesUseCase(get()) }
    factory { GetBooksUseCase(get()) }
    factory { LoadComicPagesUseCase(get()) }
    factory { SyncReadingProgressUseCase(get()) }
}
