package com.innercom.core.domain.permission

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the platform lets the app use the local network. Android 17+ and iOS require an
 * explicit user grant; platforms without such a permission always report true.
 */
interface LocalNetworkAccess {
    val isGranted: StateFlow<Boolean>

    /** Re-reads the platform state, e.g. after a permission dialog or returning from settings. */
    fun refresh()
}
