package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerAddress
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.model.PeerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class TalkTargetSelectorTest {

    private val selector = TalkTargetSelector()
    private val alice = peer(1)
    private val bob = peer(2)

    @Test
    fun `no peers means no target`() {
        assertNull(selector.resolve(emptyList()))
    }

    @Test
    fun `single available peer is the implicit target`() {
        assertEquals(alice, selector.resolve(listOf(alice, bob.copy(status = PeerStatus.UNREACHABLE))))
    }

    @Test
    fun `several peers need a choice`() {
        assertNull(selector.resolve(listOf(alice, bob)))

        selector.toggle(bob.id)

        assertEquals(bob, selector.resolve(listOf(alice, bob)))
    }

    @Test
    fun `toggling the selected peer clears it`() {
        selector.toggle(bob.id)
        selector.toggle(bob.id)

        assertNull(selector.selectedId.value)
    }

    @Test
    fun `disappearing selection is cleared and not restored`() {
        selector.toggle(bob.id)

        selector.onPeersChanged(listOf(alice))
        selector.onPeersChanged(listOf(alice, bob))

        assertNull(selector.resolve(listOf(alice, bob)))
    }

    @Test
    fun `unreachable selection is cleared`() {
        selector.toggle(bob.id)

        selector.onPeersChanged(listOf(alice, bob.copy(status = PeerStatus.UNREACHABLE)))

        assertNull(selector.selectedId.value)
    }

    @Test
    fun `direct talk selects the speaker`() {
        selector.onDirectTalkReceived(alice.id)

        assertEquals(alice, selector.resolve(listOf(alice, bob)))
    }

    @Test
    fun `listen only peers cannot be targets`() {
        val tv = peer(3).copy(capabilities = PeerCapabilities(canTransmit = true, canReceive = false))

        assertNull(selector.resolve(listOf(tv)))
    }

    private fun peer(seed: Int) = Peer(
        id = DeviceId.random(Random(seed)),
        name = "Peer $seed",
        capabilities = PeerCapabilities.FULL,
        address = PeerAddress("10.0.0.$seed", 47820),
        status = PeerStatus.REACHABLE,
    )
}