package com.innercom.data.audio

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.innercom.core.domain.audio.AudioInterruptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive

/**
 * Detects calls from the audio mode, which needs no phone permission and also covers VoIP apps: a call
 * mode, or communication mode that is not ours. Android 12+ reports mode changes; older versions are polled.
 */
class AndroidAudioInterruptions(
    private val context: Context,
    private val router: AndroidAudioRouter,
) : AudioInterruptions {

    private val audioManager = context.getSystemService(AudioManager::class.java)

    /** Debounced because the mode and its ownership change through separate callbacks, briefly disagreeing. */
    @OptIn(FlowPreview::class)
    override val callActive: Flow<Boolean> = combine(modes(), router.ownsCommunicationMode, ::isCall)
        .debounce(SETTLE_MILLIS)
        .distinctUntilChanged()

    override val focusLosses: Flow<Unit> = router.focusLosses

    private fun isCall(mode: Int, ownsCommunicationMode: Boolean) =
        AndroidAudioRouter.isCallMode(mode) || (mode == AudioManager.MODE_IN_COMMUNICATION && !ownsCommunicationMode)

    private fun modes(): Flow<Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) reportedModes() else polledModes()

    @RequiresApi(Build.VERSION_CODES.S)
    private fun reportedModes(): Flow<Int> = callbackFlow {
        val listener = AudioManager.OnModeChangedListener { trySend(it) }
        trySend(audioManager.mode)
        audioManager.addOnModeChangedListener(ContextCompat.getMainExecutor(context), listener)
        awaitClose { audioManager.removeOnModeChangedListener(listener) }
    }

    private fun polledModes(): Flow<Int> = flow {
        while (currentCoroutineContext().isActive) {
            emit(audioManager.mode)
            delay(POLL_INTERVAL_MILLIS)
        }
    }

    private companion object {
        const val POLL_INTERVAL_MILLIS = 1_000L
        const val SETTLE_MILLIS = 500L
    }
}