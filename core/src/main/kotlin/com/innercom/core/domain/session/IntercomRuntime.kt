package com.innercom.core.domain.session

import com.innercom.core.domain.audio.ApplyAudioOutputUseCase
import com.innercom.core.domain.audio.RunAudioReceiverUseCase
import com.innercom.core.domain.audio.RunIncomingTalkCuesUseCase
import com.innercom.core.domain.discovery.RunPeerDiscoveryUseCase
import com.innercom.core.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The long-running work of the intercom: discovery, reception, cues, routing and talk state. Lives outside
 * any screen so a background service can keep it going; started and stopped idempotently.
 */
class IntercomRuntime(
    private val scope: CoroutineScope,
    private val runPeerDiscovery: RunPeerDiscoveryUseCase,
    private val runAudioReceiver: RunAudioReceiverUseCase,
    private val runIncomingTalkCues: RunIncomingTalkCuesUseCase,
    private val applyAudioOutput: ApplyAudioOutputUseCase,
    private val talkController: TalkController,
    private val handleAudioInterruptions: HandleAudioInterruptionsUseCase,
    private val logger: Logger,
) {

    private var job: Job? = null
    private val mutableRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = mutableRunning.asStateFlow()

    fun start() {
        if (job?.isActive == true) return
        logger.info(TAG, "Starting")
        job = scope.launch {
            launch { runPeerDiscovery() }
            launch { runAudioReceiver() }
            launch { runIncomingTalkCues() }
            launch { applyAudioOutput() }
            launch { talkController.run() }
            launch { handleAudioInterruptions() }
        }
        mutableRunning.value = true
    }

    fun stop() {
        val running = job ?: return
        logger.info(TAG, "Stopping")
        talkController.stopTalking()
        running.cancel()
        job = null
        mutableRunning.value = false
    }

    private companion object {
        const val TAG = "Runtime"
    }
}