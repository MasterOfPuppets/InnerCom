package com.innercom.di

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.identity.DeviceNameGenerator
import com.innercom.core.domain.identity.DeviceNameValidator
import com.innercom.core.domain.identity.InitializeDeviceIdentityUseCase
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.identity.RenameDeviceUseCase
import com.innercom.core.domain.settings.NetworkSettingsRepository
import com.innercom.core.logging.Logger
import com.innercom.data.identity.DataStoreDeviceIdentityRepository
import com.innercom.data.logging.AndroidLogger
import com.innercom.data.settings.DataStoreNetworkSettingsRepository
import com.innercom.data.settings.settingsDataStore
import com.innercom.presentation.main.MainViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val dataModule = module {
    single<Logger> { AndroidLogger() }
    single { androidContext().settingsDataStore }
    single<DeviceIdentityRepository> { DataStoreDeviceIdentityRepository(get(), get()) }
    single<NetworkSettingsRepository> { DataStoreNetworkSettingsRepository(get(), get()) }
}

val domainModule = module {
    factory { DeviceNameGenerator() }
    factoryOf(::DeviceNameValidator)
    factoryOf(::InitializeDeviceIdentityUseCase)
    factoryOf(::ObserveDeviceIdentityUseCase)
    factoryOf(::RenameDeviceUseCase)
}

val presentationModule = module {
    viewModelOf(::MainViewModel)
}

val appModules = listOf(dataModule, domainModule, presentationModule)
