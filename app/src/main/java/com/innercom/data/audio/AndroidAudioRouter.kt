package com.innercom.data.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.AudioOutputRouter
import com.innercom.core.logging.Logger

/**
 * Puts the device in communication mode while talk audio is in use, which is what allows the earpiece,
 * and routes it: a connected headset first, otherwise the user's choice. Users are reference-counted and
 * the mode lingers briefly after the last one, so back-to-back beeps and talks do not flap the routing.
 */
class AndroidAudioRouter(
    context: Context,
    private val logger: Logger,
) : AudioOutputRouter {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var users = 0
    private var active = false
    private var preferred = AudioOutput.DEFAULT

    private val deactivateWhenIdle = Runnable {
        synchronized(lock) { if (users == 0 && active) deactivate() }
    }

    init {
        audioManager.registerAudioDeviceCallback(HeadsetCallback(), handler)
    }

    override fun setPreferredOutput(output: AudioOutput) {
        synchronized(lock) {
            preferred = output
            if (active) applyRoute()
        }
    }

    fun acquire() {
        synchronized(lock) {
            users++
            handler.removeCallbacks(deactivateWhenIdle)
            if (!active) activate()
        }
    }

    fun release() {
        synchronized(lock) {
            if (users == 0) return
            users--
            if (users == 0) handler.postDelayed(deactivateWhenIdle, LINGER_MILLIS)
        }
    }

    private fun activate() {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        active = true
        applyRoute()
    }

    private fun deactivate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.clearCommunicationDevice() else setSpeakerphone(false)
        audioManager.mode = AudioManager.MODE_NORMAL
        active = false
    }

    private fun applyRoute() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) routeToDevice() else setSpeakerphone(shouldUseSpeakerphone())
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun routeToDevice() {
        val device = pickDevice(audioManager.availableCommunicationDevices) ?: return logger.warn(TAG, "No output device")
        if (!audioManager.setCommunicationDevice(device)) logger.warn(TAG, "Could not route to ${device.type}")
    }

    private fun pickDevice(devices: List<AudioDeviceInfo>): AudioDeviceInfo? =
        devices.firstOrNull { it.type in HEADSET_TYPES } ?: devices.firstOrNull { it.type == builtInTypeOf(preferred) }

    private fun builtInTypeOf(output: AudioOutput) = when (output) {
        AudioOutput.SPEAKER -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        AudioOutput.EARPIECE -> AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
    }

    private fun shouldUseSpeakerphone() = preferred == AudioOutput.SPEAKER && !isHeadsetConnected()

    private fun isHeadsetConnected() =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADSET_TYPES }

    /** Only used below Android 12, where communication devices cannot be chosen directly. */
    @Suppress("DEPRECATION")
    private fun setSpeakerphone(on: Boolean) {
        audioManager.isSpeakerphoneOn = on
    }

    private inner class HeadsetCallback : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = reroute()

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = reroute()

        private fun reroute() {
            synchronized(lock) { if (active) applyRoute() }
        }
    }

    private companion object {
        const val TAG = "AudioRouter"
        const val LINGER_MILLIS = 2_000L

        /** BLE headsets only exist on Android 12+; on older versions the value simply never matches. */
        @SuppressLint("InlinedApi")
        val HEADSET_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        )
    }
}