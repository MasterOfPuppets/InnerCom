package com.innercom.core.domain.audio

import kotlinx.coroutines.flow.Flow

/** Other audio that takes priority over talk audio. */
interface AudioInterruptions {
    /** Emits whether a phone or VoIP call is ringing or in progress. */
    val callActive: Flow<Boolean>

    /** Emits when another app takes the audio away from talk audio (e.g. an alarm or a voice assistant). */
    val focusLosses: Flow<Unit>
}