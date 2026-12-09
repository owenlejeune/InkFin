package com.owenlejeune.inkfin.core.client.di

import com.owenlejeune.inkfin.core.client.JellyfinApiService
import org.koin.dsl.module

val clientModule = module {
    single { JellyfinApiService() }
}
