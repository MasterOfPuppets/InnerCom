package com.innercom.data.permission

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.innercom.core.domain.permission.LocalNetworkAccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Android 17 blocks local network traffic (UDP, mDNS) for apps targeting it until this permission is granted. */
class AndroidLocalNetworkAccess(
    private val context: Context,
) : LocalNetworkAccess {

    private val granted = MutableStateFlow(currentlyGranted())
    override val isGranted: StateFlow<Boolean> = granted.asStateFlow()

    val requiresPermission: Boolean
        get() = Build.VERSION.SDK_INT >= ANDROID_17_API_LEVEL

    override fun refresh() {
        granted.value = currentlyGranted()
    }

    private fun currentlyGranted(): Boolean =
        !requiresPermission || context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    companion object {
        /** Only requested or checked on Android 17+, where the constant exists. */
        @SuppressLint("InlinedApi")
        const val PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK
        private const val ANDROID_17_API_LEVEL = 37
    }
}
