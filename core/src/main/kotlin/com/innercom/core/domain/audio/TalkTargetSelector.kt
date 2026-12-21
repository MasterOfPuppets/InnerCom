package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Who a plain push-to-talk goes to. There is no default "everyone": talking to all peers is an
 * explicit gesture, so a direct target is either chosen by the user or implied by a single peer.
 */
class TalkTargetSelector {

    private val mutableSelectedId = MutableStateFlow<DeviceId?>(null)
    val selectedId: StateFlow<DeviceId?> = mutableSelectedId.asStateFlow()

    /** Tapping the selected peer again clears the selection. */
    fun toggle(peerId: DeviceId) {
        mutableSelectedId.value = if (mutableSelectedId.value == peerId) null else peerId
    }

    /** Whoever talks to us directly becomes the target, so replying needs no tap. */
    fun onDirectTalkReceived(speakerId: DeviceId) {
        mutableSelectedId.value = speakerId
    }

    /** A selected peer that disappears is forgotten rather than silently reselected if it returns. */
    fun onPeersChanged(peers: List<Peer>) {
        val selected = mutableSelectedId.value ?: return
        if (peers.none { it.id == selected && it.canBeTalkedTo }) mutableSelectedId.value = null
    }

    fun resolve(peers: List<Peer>): Peer? {
        val candidates = peers.filter { it.canBeTalkedTo }
        val selected = mutableSelectedId.value
        return candidates.firstOrNull { it.id == selected } ?: candidates.singleOrNull()
    }
}