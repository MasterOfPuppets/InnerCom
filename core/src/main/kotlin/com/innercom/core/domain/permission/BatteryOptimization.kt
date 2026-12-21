package com.innercom.core.domain.permission

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the platform may suspend the app in the background to save battery, which would stop it
 * hearing talks with the screen off. Platforms without such restrictions always report false.
 */
interface BatteryOptimization {
    val isRestricting: StateFlow<Boolean>

    /** Re-reads the platform state, e.g. after returning from the system dialog or settings. */
    fun refresh()
}