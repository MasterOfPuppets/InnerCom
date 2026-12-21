package com.innercom.core.domain.audio

sealed interface PlayoutFrame {
    class Available(val opusFrame: ByteArray) : PlayoutFrame

    /** The expected frame never arrived but later ones did; [nextFrame] enables FEC recovery when buffered. */
    class Missing(val nextFrame: ByteArray?) : PlayoutFrame

    /** Nothing buffered: the network is behind playout, so playout waits instead of skipping ahead. */
    data object Empty : PlayoutFrame
}

/**
 * Reorders frames of one transmission by their unsigned, wrapping frame index.
 *
 * Playout only skips a frame when a later one proves it lost. When the buffer runs dry it waits, so a burst
 * of delayed packets (e.g. Wi-Fi power saving) adds latency instead of making every later frame "late"
 * forever. Latency that grows beyond [maxBufferedFrames] is cut by dropping the oldest frames.
 * Not thread-safe.
 */
class JitterBuffer(
    private val maxBufferedFrames: Int = DEFAULT_MAX_BUFFERED_FRAMES,
    private val capacityFrames: Int = DEFAULT_CAPACITY_FRAMES,
) {

    private val frames = HashMap<Int, ByteArray>()
    private var nextIndex: Int? = null
    private var playoutStarted = false

    val bufferedFrames: Int
        get() = frames.size

    /** Frames discarded so far to bring latency back down. */
    var droppedForLatency: Int = 0
        private set

    /** Returns false when the frame is late, duplicated or the buffer is full. */
    fun push(frameIndex: Int, opusFrame: ByteArray): Boolean {
        val next = nextIndex
        if (next == null || isEarlierFrameBeforePlayout(frameIndex, next)) nextIndex = frameIndex
        if (next != null && playoutStarted && isBefore(frameIndex, next)) return false
        if (frameIndex in frames || frames.size >= capacityFrames) return false
        frames[frameIndex] = opusFrame
        return true
    }

    fun pop(): PlayoutFrame {
        val next = nextIndex ?: return PlayoutFrame.Empty
        playoutStarted = true
        if (frames.isEmpty()) return PlayoutFrame.Empty
        dropExcessLatency()
        return popAt(nextIndex ?: next)
    }

    private fun popAt(index: Int): PlayoutFrame {
        nextIndex = index + 1
        val frame = frames.remove(index) ?: return PlayoutFrame.Missing(frames[index + 1])
        return PlayoutFrame.Available(frame)
    }

    private fun dropExcessLatency() {
        while (frames.size > maxBufferedFrames) {
            val oldest = frames.keys.minWith { a, b -> a - b }
            frames.remove(oldest)
            nextIndex = oldest + 1
            droppedForLatency++
        }
    }

    private fun isEarlierFrameBeforePlayout(frameIndex: Int, next: Int) = !playoutStarted && isBefore(frameIndex, next)

    /** Signed difference handles the 32-bit wrap-around of frame indexes. */
    private fun isBefore(frameIndex: Int, reference: Int) = frameIndex - reference < 0

    private companion object {
        const val DEFAULT_CAPACITY_FRAMES = 50
        const val DEFAULT_MAX_BUFFERED_FRAMES = 15

        /** Signed difference keeps the order correct across the 32-bit wrap-around. */
        val WRAPPING_ORDER = Comparator<Int> { a, b -> a - b }
    }
}
