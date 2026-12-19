package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.protocol.TalkScope

sealed interface TalkTarget {
    val scope: TalkScope

    /** The "General" channel: every compatible peer. */
    data object Everyone : TalkTarget {
        override val scope = TalkScope.GENERAL
    }

    data class Direct(val peerId: DeviceId) : TalkTarget {
        override val scope = TalkScope.DIRECT
    }
}
