package com.innercom

import android.app.Application
import com.innercom.core.domain.identity.StartDeviceIdentityUseCase
import com.innercom.di.appModules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class InnerComApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@InnerComApplication)
            modules(appModules)
        }
        startDeviceIdentity()
    }

    /** Once per process, so the optional random name changes on each launch rather than on each screen. */
    private fun startDeviceIdentity() {
        val startIdentity: StartDeviceIdentityUseCase = get()
        get<CoroutineScope>().launch { startIdentity() }
    }
}
