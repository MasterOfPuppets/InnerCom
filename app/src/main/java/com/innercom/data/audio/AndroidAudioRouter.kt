package com.innercom.data.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.innercom.core.domain.audio.AudioOutput
import com.innercom.core.domain.audio.AudioOutputRouter
import com.innercom.core.logging.Logger
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Puts the device in communication mode while talk audio is in use, which is what allows the earpiece,
 * and routes it: a connected headset first, otherwise the user's choice. Users are reference-counted and
 * the mode lingers briefly after the last one, so back-to-back beeps and talks do not flap the routing.
 * Also holds transient audio focus meanwhile, ducking other apps and reporting when one takes it away.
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
    private var focusLost = false

    private val mutableOwnsCommunicationMode = MutableStateFlow(false)

    /** Whether communication mode is ours, so it is not mistaken for another app's call. */
    val ownsCommunicationMode: StateFlow<Boolean> = mutableOwnsCommunicationMode.asStateFlow()

    private val mutableFocusLosses = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val focusLosses: SharedFlow<Unit> = mutableFocusLosses.asSharedFlow()

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setOnAudioFocusChangeListener(::onFocusChange, handler)
        .build()

    private val deactivateWhenIdle = Runnable {
        synchronized(lock) { if (users == 0 && active) deactivate() }
    }

    private val giveUpCommunicationMode = Runnable {
        synchronized(lock) { if (!active) mutableOwnsCommunicationMode.value = false }
    }

    init {
        audioManager.registerAudioDeviceCallback(HeadsetCallback(), handler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) watchModeChanges()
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
        active = true
        focusLost = false
        handler.removeCallbacks(giveUpCommunicationMode)
        if (audioManager.requestAudioFocus(focusRequest) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) onFocusDenied()
        if (isCallMode(audioManager.mode)) return
        mutableOwnsCommunicationMode.value = true
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        applyRoute()
    }

    /**
     * After losing focus the communication mode may belong to the app that took it (e.g. a VoIP call), so it
     * is left alone; it is reset only when it is still ours.
     */
    private fun deactivate() {
        audioManager.abandonAudioFocusRequest(focusRequest)
        if (mutableOwnsCommunicationMode.value) restoreNormalMode()
        active = false
    }

    private fun restoreNormalMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.clearCommunicationDevice() else setSpeakerphone(false)
        logger.debug(TAG, "Restoring normal mode: mode=${audioManager.mode} focusLost=$focusLost")
        if (focusLost) {
            mutableOwnsCommunicationMode.value = false
            return
        }
        audioManager.mode = AudioManager.MODE_NORMAL
        awaitNormalMode()
    }

    /**
     * Since Android 12 mode changes are applied asynchronously (Samsung takes seconds), so the communication
     * mode is still reported after it was given back; it stays ours until the switch is seen, or a timeout.
     */
    private fun awaitNormalMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            mutableOwnsCommunicationMode.value = false
            return
        }
        handler.postDelayed(giveUpCommunicationMode, MODE_SWITCH_TIMEOUT_MILLIS)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun watchModeChanges() {
        audioManager.addOnModeChangedListener({ handler.post(it) }) { mode ->
            logger.debug(TAG, "Audio mode changed to $mode")
            synchronized(lock) { onModeChanged(mode) }
        }
    }

    private fun onModeChanged(mode: Int) {
        if (active || mode == AudioManager.MODE_IN_COMMUNICATION) return
        handler.removeCallbacks(giveUpCommunicationMode)
        mutableOwnsCommunicationMode.value = false
    }

    private fun onFocusChange(change: Int) {
        if (change != AudioManager.AUDIOFOCUS_LOSS && change != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) return
        logger.info(TAG, "Audio focus lost ($change)")
        synchronized(lock) { focusLost = true }
        mutableFocusLosses.tryEmit(Unit)
    }

    private fun onFocusDenied() {
        logger.info(TAG, "Audio focus denied")
        focusLost = true
        mutableFocusLosses.tryEmit(Unit)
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

    companion object {
        private const val TAG = "AudioRouter"
        private const val LINGER_MILLIS = 2_000L
        private const val MODE_SWITCH_TIMEOUT_MILLIS = 10_000L

        /** BLE headsets only exist on Android 12+; on older versions the value simply never matches. */
        @SuppressLint("InlinedApi")
        private val HEADSET_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        )
    

        /** Modes the system or a calling app set for a call; newer ones simply never match on older versions. */
        @SuppressLint("InlinedApi")
        private val CALL_MODES = setOf(
            AudioManager.MODE_RINGTONE,
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_CALL_SCREENING,
            AudioManager.MODE_CALL_REDIRECT,
            AudioManager.MODE_COMMUNICATION_REDIRECT,
        )

        fun isCallMode(mode: Int) = mode in CALL_MODES
    }
}
