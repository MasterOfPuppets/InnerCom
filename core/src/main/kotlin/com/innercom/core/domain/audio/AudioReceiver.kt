package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.time.Clock
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** Plays incoming transmissions, one speaker at a time (half-duplex, like a walkie-talkie). */
class AudioReceiver(
    private val transport: PacketTransport,
    private val codecFactory: AudioCodecFactory,
    private val playback: AudioPlayback,
    private val clock: Clock,
    private val logger: Logger,
    /** Dedicated audio thread; the playout loop blocks it while writing to the speaker. */
    private val dispatcher: CoroutineDispatcher,
) {

    private val mutableActiveTalk = MutableStateFlow<IncomingTalk?>(null)
    val activeTalk: StateFlow<IncomingTalk?> = mutableActiveTalk.asStateFlow()

    private val history = TalkHistory()
    private val skipRequested = AtomicBoolean(false)

    /** Whether the last talk was cut short rather than ended by its speaker; such a talk gets no end cue. */
    val lastTalkWasInterrupted: Boolean
        get() = history.lastWasInterrupted

    /** Stops playing the talk being received, without muting: the next talk plays normally. */
    fun skipCurrentTalk() {
        if (activeTalk.value != null) skipRequested.set(true)
    }

    /** Runs until cancelled. Packets are collected outside the audio thread so playout never blocks reception. */
    suspend fun run(ownId: DeviceId, settings: AudioSettings) = coroutineScope {
        val inbox = Channel<Packet>(Channel.UNLIMITED)
        launch {
            transport.incoming().collect { received ->
                if (isTalkPacket(received.packet) && received.packet.senderId != ownId) inbox.send(received.packet)
            }
        }
        logger.info(TAG, "Receiver started")
        try {
            receive(inbox, settings)
        } finally {
            logger.info(TAG, "Receiver stopped")
        }
    }

    private suspend fun receive(inbox: Channel<Packet>, settings: AudioSettings) {
        withContext(dispatcher) {
            PlayoutLoop(inbox, settings, codecFactory, playback, clock, logger, mutableActiveTalk, history, skipRequested).run()
        }
    }

    private fun isTalkPacket(packet: Packet) =
        packet is Packet.TalkStart || packet is Packet.Audio || packet is Packet.TalkEnd

    private companion object {
        const val TAG = "AudioReceiver"
    }
}
