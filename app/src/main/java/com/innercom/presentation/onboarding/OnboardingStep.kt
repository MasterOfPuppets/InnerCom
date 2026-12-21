package com.innercom.presentation.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.innercom.core.domain.permission.BatteryOptimization
import com.innercom.core.domain.permission.LocalNetworkAccess

/** One explanation screen, shown before the matching system request. */
enum class OnboardingStep {
    LOCAL_NETWORK,
    MICROPHONE,
    NOTIFICATIONS,
    BATTERY,
}

/** Which steps still need the user; steps that do not apply to this Android version or are already granted are skipped. */
fun interface OnboardingRequirements {
    fun isNeeded(step: OnboardingStep): Boolean
}

class AndroidOnboardingRequirements(
    private val context: Context,
    private val localNetworkAccess: LocalNetworkAccess,
    private val batteryOptimization: BatteryOptimization,
) : OnboardingRequirements {

    override fun isNeeded(step: OnboardingStep): Boolean = when (step) {
        OnboardingStep.LOCAL_NETWORK -> !localNetworkAccess.isGranted.value
        OnboardingStep.MICROPHONE -> !isGranted(Manifest.permission.RECORD_AUDIO)
        OnboardingStep.NOTIFICATIONS -> needsNotificationPermission()
        OnboardingStep.BATTERY -> batteryOptimization.isRestricting.value
    }

    private fun needsNotificationPermission() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isGranted(Manifest.permission.POST_NOTIFICATIONS)

    private fun isGranted(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}