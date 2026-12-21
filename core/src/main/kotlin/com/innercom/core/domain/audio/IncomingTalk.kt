package com.innercom.core.domain.audio

import com.innercom.core.domain.model.DeviceId
import com.innercom.core.protocol.TalkScope

/** A transmission currently being played. [scope] is GENERAL until a TALK_START says otherwise. */
data class IncomingTalk(
    val speakerId: DeviceId,
    val scope: TalkScope,
) {
    val isDirect: Boolean
        get() = scope == TalkScope.DIRECT
}