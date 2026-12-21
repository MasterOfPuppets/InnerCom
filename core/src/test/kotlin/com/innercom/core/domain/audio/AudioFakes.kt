package com.innercom.core.domain.audio

import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.domain.transport.ReceivedPacket
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow

/** Encodes a frame as its first sample; decoding restores it, concealment yields -1 and recovery -2. */
class FakeCodecFactory : AudioCodecFactory {
    var decodersCreated = 0

    override fun createEncoder(settings: AudioSettings): AudioEncoder = object : AudioEncoder {
        override fun encode(pcm: ShortArray) = byteArrayOf(pcm[0].toByte())
        override fun close() = Unit
    }

    override fun createDecoder(): AudioDecoder {
        decodersCreated++
        return object : AudioDecoder {
            override fun decode(frame: ByteArray) = frameOf(frame[0].toInt())
            override fun conceal() = frameOf(CONCEALED)
            override fun recover(nextFrame: ByteArray) = frameOf(RECOVERED)
            override fun close() = Unit
        }
    }

    companion object {
        const val CONCEALED = -1
        const val RECOVERED = -2

        fun frameOf(value: Int) = ShortArray(AudioFormat.SAMPLES_PER_FRAME) { value.toShort() }
    }
}

/** Records the first sample of each written frame; writing takes one frame of virtual time. */
class RecordingPlayback : AudioPlayback {
    val written = mutableListOf<Int>()
    var starts = 0
    var stops = 0
    var aborts = 0

    override fun abort() {
        aborts++
    }

    override fun start() {
        starts++
    }

    override suspend fun write(pcm: ShortArray) {
        written += pcm[0].toInt()
        delay(AudioFormat.FRAME_DURATION_MILLIS.toLong())
    }

    override fun stop() {
        stops++
    }

    override fun close() = Unit
}

class FakeCapture(private val frameValues: List<Int>) : AudioCapture {
    override fun frames(): Flow<ShortArray> = frameValues.map(FakeCodecFactory::frameOf).asFlow()
}

class RecordingTransport : PacketTransport {
    val incomingPackets = MutableSharedFlow<ReceivedPacket>()
    val sent = mutableListOf<Pair<Packet, PeerAddress>>()

    override suspend fun open(preferredPort: Int) = preferredPort
    override fun incoming(): Flow<ReceivedPacket> = incomingPackets
    override suspend fun send(packet: Packet, to: PeerAddress) = sent.add(packet to to)
    override suspend fun broadcast(packet: Packet, port: Int) = true
    override fun close() = Unit
}

object SilentLogger : Logger {
    override fun debug(tag: String, message: String) = Unit
    override fun info(tag: String, message: String) = Unit
    override fun warn(tag: String, message: String, error: Throwable?) = Unit
    override fun error(tag: String, message: String, error: Throwable?) = Unit
}
