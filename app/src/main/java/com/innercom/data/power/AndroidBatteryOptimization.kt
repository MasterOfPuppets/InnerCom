package com.innercom.data.power

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri
import com.innercom.core.domain.permission.BatteryOptimization
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidBatteryOptimization(
    private val context: Context,
) : BatteryOptimization {

    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val restricting = MutableStateFlow(currentlyRestricting())
    override val isRestricting: StateFlow<Boolean> = restricting.asStateFlow()

    override fun refresh() {
        restricting.value = currentlyRestricting()
    }

    private fun currentlyRestricting() = !powerManager.isIgnoringBatteryOptimizations(context.packageName)

    companion object {
        /**
         * The direct system dialog: an intercom must keep hearing talks with the screen off, which is an
         * accepted reason for it (and needs REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).
         */
        @SuppressLint("BatteryLife")
        fun exemptionRequest(context: Context): Intent =
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
    }
}
