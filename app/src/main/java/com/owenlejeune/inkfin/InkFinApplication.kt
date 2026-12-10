package com.owenlejeune.inkfin

import android.app.Application
import com.owenlejeune.inkfin.core.client.di.clientModule
import com.owenlejeune.inkfin.core.data.di.dataModule
import com.owenlejeune.inkfin.core.data.di.useCaseModule
import com.owenlejeune.inkfin.core.data.di.viewModelModule
import com.owenlejeune.inkfin.ui.navigation.navigationModule
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class InkFinApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@InkFinApplication)
            modules(
                clientModule,
                dataModule,
                useCaseModule,
                viewModelModule,
                navigationModule
            )
        }
    }
}
