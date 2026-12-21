package com.innercom.core.domain.discovery

import com.innercom.core.domain.identity.DeviceIdentityRepository
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.permission.LocalNetworkAccess
import com.innercom.core.domain.settings.NetworkSettingsRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine

/**
 * Runs discovery until cancelled while local network access is granted, restarting it whenever
 * the identity, settings or access change.
 */
class RunPeerDiscoveryUseCase(
    private val identityRepository: DeviceIdentityRepository,
    private val settingsRepository: NetworkSettingsRepository,
    private val localNetworkAccess: LocalNetworkAccess,
    private val engine: PeerDiscoveryEngine,
) {
    suspend operator fun invoke() {
        combine(identityRepository.observe(), settingsRepository.observe(), localNetworkAccess.isGranted, ::Triple)
            .collectLatest { (identity, settings, granted) ->
                if (granted) engine.run(identity, settings)
            }
    }
}

class ObservePeersUseCase(
    private val directory: PeerDirectory,
) {
    operator fun invoke(): StateFlow<List<Peer>> = directory.peers
}
