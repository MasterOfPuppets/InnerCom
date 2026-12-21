package com.innercom.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.innercom.core.domain.session.IntercomRuntime
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

fun interface MicrophonePermissionListener {
    fun onMicrophonePermissionGranted()
}

/** The user's on/off switch: off means nobody can reach or hear this device. */
interface IntercomSwitch {
    val isOn: StateFlow<Boolean>
    fun setOn(on: Boolean)
}

/**
 * Decides when the intercom runs. It runs while the app is visible; the foreground service keeps it running
 * afterwards. Android 14+ only lets a microphone service start from the foreground and with the microphone
 * permission, so the service is started from the visible app once that permission exists.
 * Called on the main thread.
 */
class IntercomLifecycle(
    private val context: Context,
    private val runtime: IntercomRuntime,
    private val logger: Logger,
) : MicrophonePermissionListener, IntercomSwitch {

    private var appVisible = false
    private var serviceRunning = false

    /** Not persisted: opening the app in a new process means wanting to be reachable. */
    private val mutableIsOn = MutableStateFlow(true)
    override val isOn: StateFlow<Boolean> = mutableIsOn.asStateFlow()

    fun onAppVisible() {
        appVisible = true
        if (!isOn.value) return
        runtime.start()
        startServiceIfAllowed()
    }

    /** Without the service the system cuts the network in the background, so there is no point running. */
    fun onAppHidden() {
        appVisible = false
        if (!serviceRunning) runtime.stop()
    }

    override fun onMicrophonePermissionGranted() {
        startServiceIfAllowed()
    }

    fun onServiceStarted() {
        serviceRunning = true
    }

    fun onServiceStopped() {
        serviceRunning = false
        if (!appVisible) runtime.stop()
    }

    override fun setOn(on: Boolean) {
        if (on == isOn.value) return
        logger.info(TAG, if (on) "Switched on" else "Switched off")
        mutableIsOn.value = on
        if (on) switchOn() else switchOff()
    }

    private fun switchOn() {
        runtime.start()
        startServiceIfAllowed()
    }

    private fun switchOff() {
        context.stopService(Intent(context, IntercomService::class.java))
        runtime.stop()
    }

    private fun startServiceIfAllowed() {
        if (!appVisible || !isOn.value || serviceRunning || !hasMicrophonePermission()) return
        ContextCompat.startForegroundService(context, Intent(context, IntercomService::class.java))
    }

    private fun hasMicrophonePermission() =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "Lifecycle"
    }
}