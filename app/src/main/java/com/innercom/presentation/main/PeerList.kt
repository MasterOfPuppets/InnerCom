package com.innercom.presentation.main

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.innercom.R
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.domain.model.Peer
import com.innercom.core.domain.model.PeerStatus

@Composable
fun PeerList(
    peers: List<Peer>,
    selectedPeerId: DeviceId?,
    onPeerClick: (DeviceId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.peers_title),
            style = MaterialTheme.typography.titleMedium,
        )
        if (peers.isEmpty()) {
            Text(
                text = stringResource(R.string.peers_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(peers, key = { it.id.toString() }) { peer ->
                PeerRow(peer, isSelected = peer.id == selectedPeerId, onClick = { onPeerClick(peer.id) })
            }
        }
    }
}

@Composable
fun IsolationWarning() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Text(
            text = stringResource(R.string.peers_isolation_warning),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun PeerRow(peer: Peer, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        enabled = peer.canBeTalkedTo,
        modifier = Modifier.fillMaxWidth(),
        colors = if (isSelected) selectedCardColors() else CardDefaults.cardColors(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = peer.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(labelFor(peer)),
                style = MaterialTheme.typography.labelMedium,
                color = colorFor(peer.status),
            )
        }
    }
}

@Composable
private fun selectedCardColors() = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.primaryContainer,
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

@StringRes
private fun labelFor(peer: Peer): Int =
    if (peer.muted && peer.status == PeerStatus.REACHABLE) R.string.peer_status_muted else labelFor(peer.status)

@StringRes
private fun labelFor(status: PeerStatus): Int = when (status) {
    PeerStatus.CONNECTING -> R.string.peer_status_connecting
    PeerStatus.REACHABLE -> R.string.peer_status_online
    PeerStatus.UNREACHABLE -> R.string.peer_status_unreachable
    PeerStatus.INCOMPATIBLE -> R.string.peer_status_incompatible
}

@Composable
private fun colorFor(status: PeerStatus): Color = when (status) {
    PeerStatus.REACHABLE -> MaterialTheme.colorScheme.primary
    PeerStatus.CONNECTING -> MaterialTheme.colorScheme.onSurfaceVariant
    PeerStatus.UNREACHABLE, PeerStatus.INCOMPATIBLE -> MaterialTheme.colorScheme.error
}
