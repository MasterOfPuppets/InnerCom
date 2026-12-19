package com.innercom.di

import com.innercom.core.logging.Logger
import com.innercom.data.logging.AndroidLogger
import org.koin.dsl.module

val appModule = module {
    single<Logger> { AndroidLogger() }
}
