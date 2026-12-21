package com.innercom.core.domain.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JitterBufferTest {

    private val buffer = JitterBuffer()

    @Test
    fun `reorders frames received out of order`() {
        buffer.push(1, frame(1))
        buffer.push(0, frame(0))
        buffer.push(2, frame(2))

        assertEquals(listOf(0, 1, 2), List(3) { availableValue(buffer.pop()) })
    }

    @Test
    fun `gap yields missing frame with next one for fec`() {
        buffer.push(0, frame(0))
        buffer.push(2, frame(2))
        buffer.pop()

        val missing = buffer.pop() as PlayoutFrame.Missing

        assertArrayEquals(frame(2), missing.nextFrame)
        assertEquals(2, availableValue(buffer.pop()))
    }

    @Test
    fun `underrun waits so frames delayed by the network still play`() {
        buffer.push(0, frame(0))
        buffer.pop()

        assertEquals(PlayoutFrame.Empty, buffer.pop())
        assertEquals(PlayoutFrame.Empty, buffer.pop())
        assertTrue(buffer.push(1, frame(1)))
        assertEquals(1, (buffer.pop() as PlayoutFrame.Available).opusFrame[0].toInt())
    }

    @Test
    fun `gap is skipped once a later frame proves it lost`() {
        buffer.push(0, frame(0))
        buffer.pop()
        buffer.push(2, frame(2))

        assertTrue(buffer.pop() is PlayoutFrame.Missing)
        assertFalse(buffer.push(1, frame(1)))
        assertTrue(buffer.pop() is PlayoutFrame.Available)
    }

    @Test
    fun `excess latency is cut by dropping the oldest frames`() {
        val small = JitterBuffer(maxBufferedFrames = 3)
        (0..5).forEach { small.push(it, frame(it)) }

        assertEquals(3, (small.pop() as PlayoutFrame.Available).opusFrame[0].toInt())
        assertEquals(3, small.droppedForLatency)
    }

    @Test
    fun `late and duplicate frames are rejected`() {
        buffer.push(5, frame(5))
        buffer.pop()

        assertFalse(buffer.push(4, frame(4)))
        assertTrue(buffer.push(6, frame(6)))
        assertFalse(buffer.push(6, frame(6)))
    }

    @Test
    fun `frame index wraps around`() {
        buffer.push(Int.MAX_VALUE, frame(1))
        buffer.push(Int.MIN_VALUE, frame(2))

        assertEquals(listOf(1, 2), List(2) { availableValue(buffer.pop()) })
    }

    @Test
    fun `full buffer rejects frames`() {
        val small = JitterBuffer(capacityFrames = 2)

        small.push(0, frame(0))
        small.push(1, frame(1))

        assertFalse(small.push(2, frame(2)))
    }

    private fun frame(value: Int) = byteArrayOf(value.toByte())

    private fun availableValue(frame: PlayoutFrame) = (frame as PlayoutFrame.Available).opusFrame[0].toInt()
}
