package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.time.Clock
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat
import com.innercom.core.protocol.Packet
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

/** One transmission being received. */
private class IncomingStream(
    val senderId: DeviceId,
    val talkId: Int,
    val decoder: AudioDecoder,
    val startedMillis: Long,
) {
    val buffer = JitterBuffer()
    var lastPacketMillis = startedMillis
    var ended = false
    var playing = false
    var consecutiveMissing = 0

    fun matches(senderId: DeviceId, talkId: Int) = this.senderId == senderId && this.talkId == talkId
}

/** Single-threaded playout state machine: waits for a stream, buffers it, then plays one frame per tick. */
internal class PlayoutLoop(
    private val inbox: ReceiveChannel<Packet>,
    private val settings: AudioSettings,
    private val codecFactory: AudioCodecFactory,
    private val playback: AudioPlayback,
    private val clock: Clock,
    private val logger: Logger,
    private val activeSpeaker: MutableStateFlow<DeviceId?>,
) {

    private var current: IncomingStream? = null
    private var lastFinished: Pair<DeviceId, Int>? = null

    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) step()
        } finally {
            current?.let(::finish)
        }
    }

    private suspend fun step() {
        val stream = current ?: return accept(inbox.receive())
        drainInbox()
        when {
            shouldFinish(stream) -> finish(stream)
            !stream.playing -> primeOrWait(stream)
            else -> playNextFrame(stream)
        }
    }

    private fun drainInbox() {
        while (true) accept(inbox.tryReceive().getOrNull() ?: return)
    }

    private fun accept(packet: Packet) {
        when (packet) {
            is Packet.TalkStart -> streamFor(packet.senderId, packet.talkId)
            is Packet.Audio -> onAudio(packet)
            is Packet.TalkEnd -> currentMatching(packet.senderId, packet.talkId)?.ended = true
            else -> Unit
        }
    }

    private fun onAudio(packet: Packet.Audio) {
        val stream = streamFor(packet.senderId, packet.talkId) ?: return
        stream.buffer.push(packet.frameIndex, packet.opusFrame)
        stream.lastPacketMillis = now()
    }

    /** Starts a stream when idle; packets of other speakers or of a finished talk are ignored. */
    private fun streamFor(senderId: DeviceId, talkId: Int): IncomingStream? {
        currentMatching(senderId, talkId)?.let { return it }
        if (current != null || lastFinished == senderId to talkId) return null
        return IncomingStream(senderId, talkId, codecFactory.createDecoder(), now()).also {
            current = it
            activeSpeaker.value = senderId
            logger.info(TAG, "Receiving talk $talkId from $senderId")
        }
    }

    private fun currentMatching(senderId: DeviceId, talkId: Int) = current?.takeIf { it.matches(senderId, talkId) }

    private suspend fun primeOrWait(stream: IncomingStream) {
        if (isPrimed(stream)) return startPlaying(stream)
        val packet = withTimeoutOrNull(AudioFormat.FRAME_DURATION_MILLIS.toLong()) { inbox.receive() } ?: return
        accept(packet)
    }

    private fun isPrimed(stream: IncomingStream) =
        stream.buffer.bufferedFrames >= settings.playoutDelayFrames ||
            stream.ended ||
            now() - stream.startedMillis >= settings.playoutDelayMillis

    private fun startPlaying(stream: IncomingStream) {
        stream.playing = true
        playback.start()
    }

    private suspend fun playNextFrame(stream: IncomingStream) {
        val pcm = try {
            decodeNext(stream)
        } catch (error: AudioCodecException) {
            logger.warn(TAG, "Dropping undecodable frame", error)
            silence()
        }
        playback.write(pcm)
    }

    private fun decodeNext(stream: IncomingStream): ShortArray = when (val frame = stream.buffer.pop()) {
        is PlayoutFrame.Available -> stream.decoder.decode(frame.opusFrame).also { stream.consecutiveMissing = 0 }
        is PlayoutFrame.Missing -> replaceMissing(stream, frame.nextFrame)
    }

    /** Concealment sounds unnatural when stretched, so long gaps fall back to silence. */
    private fun replaceMissing(stream: IncomingStream, nextFrame: ByteArray?): ShortArray {
        stream.consecutiveMissing++
        if (nextFrame != null) return stream.decoder.recover(nextFrame)
        if (stream.consecutiveMissing <= MAX_CONCEALED_FRAMES) return stream.decoder.conceal()
        return silence()
    }

    private fun shouldFinish(stream: IncomingStream): Boolean {
        val drained = stream.ended && stream.buffer.bufferedFrames == 0
        val timedOut = now() - stream.lastPacketMillis > settings.streamTimeoutMillis
        return drained || timedOut
    }

    private fun finish(stream: IncomingStream) {
        if (stream.playing) playback.stop()
        stream.decoder.close()
        current = null
        lastFinished = stream.senderId to stream.talkId
        activeSpeaker.value = null
        logger.info(TAG, "Talk ${stream.talkId} finished")
    }

    private fun silence() = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

    private fun now() = clock.nowMillis()

    private companion object {
        const val TAG = "AudioReceiver"
        const val MAX_CONCEALED_FRAMES = 5
    }
}
