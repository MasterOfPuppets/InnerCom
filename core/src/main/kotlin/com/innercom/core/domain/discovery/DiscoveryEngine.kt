package com.innercom.core.domain.discovery

import com.innercom.core.domain.audio.LocalAudioState
import com.innercom.core.domain.model.DeviceIdentity
import com.innercom.core.domain.model.PeerCapabilities
import com.innercom.core.domain.settings.NetworkSettings
import com.innercom.core.domain.time.Clock
import com.innercom.core.domain.transport.PacketTransport
import com.innercom.core.logging.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PeerDiscoveryEngine {
    /** Runs until cancelled. */
    suspend fun run(identity: DeviceIdentity, settings: NetworkSettings)
}

class DiscoveryEngine(
    private val transport: PacketTransport,
    private val serviceDiscovery: ServiceDiscovery,
    private val directory: PeerDirectory,
    private val clock: Clock,
    private val logger: Logger,
    private val localAudioState: LocalAudioState,
    private val localCapabilities: PeerCapabilities = PeerCapabilities.FULL,
    /** Single-threaded so the session and its PeerRegistry need no locking. */
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) : PeerDiscoveryEngine {

    override suspend fun run(identity: DeviceIdentity, settings: NetworkSettings) {
        withContext(dispatcher) {
            val port = transport.open(settings.port)
            logger.info(TAG, "Discovery started on port $port")
            try {
                createSession(identity, settings, port).run()
            } finally {
                transport.close()
                directory.publish(emptyList())
                logger.info(TAG, "Discovery stopped")
            }
        }
    }

    private fun createSession(identity: DeviceIdentity, settings: NetworkSettings, port: Int) = DiscoverySession(
        local = LocalService(identity, port, localCapabilities),
        settings = settings,
        localAudioState = localAudioState,
        transport = transport,
        serviceDiscovery = serviceDiscovery,
        directory = directory,
        clock = clock,
        logger = logger,
    )

    private companion object {
        const val TAG = "Discovery"
    }
}
