package com.innercom.core.domain.audio

sealed interface PlayoutFrame {
    class Available(val opusFrame: ByteArray) : PlayoutFrame

    /** The expected frame never arrived; [nextFrame] enables FEC recovery when already buffered. */
    class Missing(val nextFrame: ByteArray?) : PlayoutFrame
}

/**
 * Reorders frames of one transmission by their unsigned, wrapping frame index.
 * Not thread-safe.
 */
class JitterBuffer(
    private val capacityFrames: Int = DEFAULT_CAPACITY_FRAMES,
) {

    private val frames = HashMap<Int, ByteArray>()
    private var nextIndex: Int? = null
    private var playoutStarted = false

    val bufferedFrames: Int
        get() = frames.size

    /** Returns false when the frame is late, duplicated or the buffer is full. */
    fun push(frameIndex: Int, opusFrame: ByteArray): Boolean {
        val next = nextIndex
        if (next == null || isEarlierFrameBeforePlayout(frameIndex, next)) nextIndex = frameIndex
        if (next != null && playoutStarted && isBefore(frameIndex, next)) return false
        if (frameIndex in frames || frames.size >= capacityFrames) return false
        frames[frameIndex] = opusFrame
        return true
    }

    /** Advances by one frame. Missing frames advance too, since playout time keeps going. */
    fun pop(): PlayoutFrame {
        val next = nextIndex ?: return PlayoutFrame.Missing(nextFrame = null)
        playoutStarted = true
        nextIndex = next + 1
        val frame = frames.remove(next) ?: return PlayoutFrame.Missing(frames[next + 1])
        return PlayoutFrame.Available(frame)
    }

    private fun isEarlierFrameBeforePlayout(frameIndex: Int, next: Int) = !playoutStarted && isBefore(frameIndex, next)

    /** Signed difference handles the 32-bit wrap-around of frame indexes. */
    private fun isBefore(frameIndex: Int, reference: Int) = frameIndex - reference < 0

    private companion object {
        const val DEFAULT_CAPACITY_FRAMES = 50
    }
}
