package com.innercom

import android.app.Application
import com.innercom.di.appModules
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class InnerComApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@InnerComApplication)
            modules(appModules)
        }
    }
}
