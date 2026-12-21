package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalAudioStateTest {

    private val state = LocalAudioState()

    @Test
    fun `listens by default and announces nothing`() = runTest {
        assertTrue(state.listening.first())
        assertFalse(state.announcedMuted.first())
        assertFalse(state.isAnnouncedMuted)
    }

    @Test
    fun `muting stops listening and is announced`() = runTest {
        state.setMuted(true)

        assertFalse(state.listening.first())
        assertTrue(state.announcedMuted.first())
        assertTrue(state.isAnnouncedMuted)
    }

    @Test
    fun `transmitting stops listening but is not announced as muted`() = runTest {
        state.setTransmitting(true)

        assertFalse(state.listening.first())
        assertFalse(state.announcedMuted.first())
    }

    @Test
    fun `a call stops listening and is announced as muted until it ends`() = runTest {
        state.setInCall(true)
        assertFalse(state.listening.first())
        assertTrue(state.isAnnouncedMuted)

        state.setInCall(false)
        assertTrue(state.listening.first())
        assertFalse(state.isAnnouncedMuted)
    }

    @Test
    fun `the end of a call keeps a mute chosen by the user`() = runTest {
        state.setMuted(true)
        state.setInCall(true)

        state.setInCall(false)

        assertTrue(state.announcedMuted.first())
        assertFalse(state.listening.first())
    }
}