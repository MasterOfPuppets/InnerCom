package com.innercom.core.domain.discovery

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.settings.NetworkSettingsRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine

/** Runs discovery until cancelled, restarting it whenever the identity or settings change. */
class RunPeerDiscoveryUseCase(
    private val identityRepository: DeviceIdentityRepository,
    private val settingsRepository: NetworkSettingsRepository,
    private val engine: PeerDiscoveryEngine,
) {
    suspend operator fun invoke() {
        combine(identityRepository.observe(), settingsRepository.observe(), ::Pair)
            .collectLatest { (identity, settings) -> engine.run(identity, settings) }
    }
}

class ObservePeersUseCase(
    private val directory: PeerDirectory,
) {
    operator fun invoke(): StateFlow<List<Peer>> = directory.peers
}
