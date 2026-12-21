package com.innercom.core.domain.settings

/** App-level preferences that are neither network, audio nor feedback tuning. */
data class GeneralSettings(
    val onboardingCompleted: Boolean = false,
    val randomNameOnLaunch: Boolean = false,
    val batteryWarningDismissed: Boolean = false,
)