package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.settings.AudioSettings
import com.innercom.core.domain.time.Clock
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.AudioFormat
import com.innercom.core.protocol.Packet
import com.innercom.core.protocol.TalkScope
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/** One transmission being received. */
private class IncomingStream(
    val senderId: DeviceId,
    val talkId: Int,
    val decoder: AudioDecoder,
    val startedMillis: Long,
    var scope: TalkScope,
    val buffer: JitterBuffer,
) {
    var lastPacketMillis = startedMillis
    var ended = false
    var playing = false
    var consecutiveMissing = 0
    var framesPlayed = 0
    var framesReplaced = 0
    var underruns = 0
    var framesReceived = 0
    var framesRejected = 0

    fun matches(senderId: DeviceId, talkId: Int) = this.senderId == senderId && this.talkId == talkId
}

/**
 * Last talk that ended, kept across receiver restarts (mute, own transmission). Written on the playout thread;
 * [lastWasInterrupted] is also read by the cue collector.
 */
internal class TalkHistory {
    private var lastFinished: Pair<DeviceId, Int>? = null

    @Volatile
    var lastWasInterrupted = false
        private set

    fun isFinished(senderId: DeviceId, talkId: Int) = lastFinished == senderId to talkId

    fun markFinished(senderId: DeviceId, talkId: Int, interrupted: Boolean) {
        lastFinished = senderId to talkId
        lastWasInterrupted = interrupted
    }
}

/** Single-threaded playout state machine: waits for a stream, buffers it, then plays one frame per tick. */
internal class PlayoutLoop(
    private val inbox: ReceiveChannel<Packet>,
    private val settings: AudioSettings,
    private val codecFactory: AudioCodecFactory,
    private val playback: AudioPlayback,
    private val clock: Clock,
    private val logger: Logger,
    private val activeTalk: MutableStateFlow<IncomingTalk?>,
    private val history: TalkHistory,
    private val skipRequested: AtomicBoolean,
) {

    private var current: IncomingStream? = null

    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) step()
        } finally {
            current?.let(::interrupt)
        }
    }

    private suspend fun step() {
        val stream = current ?: return accept(inbox.receive())
        drainInbox()
        when {
            skipRequested.getAndSet(false) -> interrupt(stream)
            shouldFinish(stream) -> finish(stream, finishReason(stream))
            !stream.playing -> primeOrWait(stream)
            else -> playNextFrame(stream)
        }
    }

    private fun drainInbox() {
        while (true) accept(inbox.tryReceive().getOrNull() ?: return)
    }

    private fun accept(packet: Packet) {
        when (packet) {
            is Packet.TalkStart -> onTalkStart(packet)
            is Packet.Audio -> onAudio(packet)
            is Packet.TalkEnd -> currentMatching(packet.senderId, packet.talkId)?.ended = true
            else -> Unit
        }
    }

    private fun onTalkStart(packet: Packet.TalkStart) {
        val stream = streamFor(packet.senderId, packet.talkId, packet.scope) ?: return
        if (stream.scope == packet.scope) return
        stream.scope = packet.scope
        activeTalk.value = IncomingTalk(stream.senderId, packet.scope)
    }

    private fun onAudio(packet: Packet.Audio) {
        val stream = streamFor(packet.senderId, packet.talkId, TalkScope.GENERAL) ?: return
        stream.framesReceived++
        if (!stream.buffer.push(packet.frameIndex, packet.opusFrame)) stream.framesRejected++
        stream.lastPacketMillis = now()
    }

    /** Starts a stream when idle; packets of other speakers or of a finished talk are ignored. */
    private fun streamFor(senderId: DeviceId, talkId: Int, scope: TalkScope): IncomingStream? {
        currentMatching(senderId, talkId)?.let { return it }
        if (current != null || history.isFinished(senderId, talkId)) return null
        return IncomingStream(senderId, talkId, codecFactory.createDecoder(), now(), scope, newJitterBuffer()).also {
            current = it
            skipRequested.set(false)
            activeTalk.value = IncomingTalk(senderId, scope)
            logger.info(TAG, "Receiving talk $talkId from $senderId")
        }
    }

    /** Latency may grow by this much over the playout delay before old frames are dropped to catch up. */
    private fun newJitterBuffer() = JitterBuffer(maxBufferedFrames = settings.playoutDelayFrames + LATENCY_MARGIN_FRAMES)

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
        stream.framesPlayed++
    }

    private fun decodeNext(stream: IncomingStream): ShortArray = when (val frame = stream.buffer.pop()) {
        is PlayoutFrame.Available -> stream.decoder.decode(frame.opusFrame).also { stream.consecutiveMissing = 0 }
        is PlayoutFrame.Missing -> replaceMissing(stream, frame.nextFrame)
        PlayoutFrame.Empty -> replaceMissing(stream, nextFrame = null).also { stream.underruns++ }
    }

    /** Concealment sounds unnatural when stretched, so long gaps fall back to silence. */
    private fun replaceMissing(stream: IncomingStream, nextFrame: ByteArray?): ShortArray {
        stream.consecutiveMissing++
        stream.framesReplaced++
        if (nextFrame != null) return stream.decoder.recover(nextFrame)
        if (stream.consecutiveMissing <= MAX_CONCEALED_FRAMES) return stream.decoder.conceal()
        return silence()
    }

    private fun shouldFinish(stream: IncomingStream): Boolean {
        val drained = stream.ended && stream.buffer.bufferedFrames == 0
        val timedOut = now() - stream.lastPacketMillis > settings.streamTimeoutMillis
        return drained || timedOut
    }

    private fun finishReason(stream: IncomingStream) = if (stream.ended) "ended" else "timed out"

    /** A talk cut short (mute, own transmission, skip) is remembered as finished so it is not rejoined midway. */
    private fun interrupt(stream: IncomingStream) {
        if (stream.playing) playback.abort()
        release(stream, reason = "interrupted", interrupted = true)
    }

    private fun finish(stream: IncomingStream, reason: String) {
        if (stream.playing) playback.stop()
        release(stream, reason, interrupted = false)
    }

    private fun release(stream: IncomingStream, reason: String, interrupted: Boolean) {
        stream.decoder.close()
        current = null
        history.markFinished(stream.senderId, stream.talkId, interrupted)
        activeTalk.value = null
        logger.info(
            TAG,
            "Talk ${stream.talkId} $reason after ${now() - stream.startedMillis} ms: " +
                "received ${stream.framesReceived} frames (${stream.framesRejected} late or duplicate), " +
                "played ${stream.framesPlayed} (${stream.framesReplaced} replaced, ${stream.underruns} underruns, " +
                "${stream.buffer.droppedForLatency} dropped for latency)",
        )
    }

    private fun silence() = ShortArray(AudioFormat.SAMPLES_PER_FRAME)

    private fun now() = clock.nowMillis()

    private companion object {
        const val TAG = "AudioReceiver"
        const val MAX_CONCEALED_FRAMES = 5
        const val LATENCY_MARGIN_FRAMES = 10
    }
}
