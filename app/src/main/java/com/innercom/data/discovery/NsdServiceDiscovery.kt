package com.innercom.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.innercom.core.domain.discovery.LocalService
import com.innercom.core.domain.discovery.ServiceDiscovery
import com.innercom.core.domain.discovery.ServiceEvent
import com.innercom.core.domain.model.DeviceId
import com.innercom.core.logging.Logger
import com.innercom.core.protocol.ProtocolSpec
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class NsdServiceDiscovery(
    context: Context,
    private val multicastLock: MulticastLockHolder,
    private val logger: Logger,
) : ServiceDiscovery {

    private val nsdManager = context.applicationContext.getSystemService(NsdManager::class.java)

    override fun advertiseAndBrowse(local: LocalService): Flow<ServiceEvent> = callbackFlow {
        val idsByServiceName = ConcurrentHashMap<String, DeviceId>()
        val pendingResolves = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val registration = LoggingRegistrationListener(logger)
        val browse = BrowseListener(
            logger = logger,
            onFound = { pendingResolves.trySend(it) },
            onLost = { info -> idsByServiceName.remove(info.serviceName)?.let { trySend(ServiceEvent.Lost(it)) } },
        )

        multicastLock.acquire()
        nsdManager.registerService(NsdServiceInfoMapper.toServiceInfo(local), NsdManager.PROTOCOL_DNS_SD, registration)
        nsdManager.discoverServices(ProtocolSpec.MDNS_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, browse)
        launch { for (info in pendingResolves) resolveAndEmit(info, idsByServiceName) }

        awaitClose {
            stopBrowsing(browse)
            unregister(registration)
            multicastLock.release()
        }
    }

    private suspend fun ProducerScope<ServiceEvent>.resolveAndEmit(
        info: NsdServiceInfo,
        idsByServiceName: MutableMap<String, DeviceId>,
    ) {
        val resolved = resolve(info) ?: return
        val sighting = NsdServiceInfoMapper.toSighting(resolved) ?: return
        idsByServiceName[resolved.serviceName] = sighting.id
        send(ServiceEvent.Found(sighting))
    }

    /**
     * Resolves are serialized because pre-Android 14 NsdManager rejects concurrent resolves.
     * The deprecated API is kept since it works on every supported version.
     */
    @Suppress("DEPRECATION")
    private suspend fun resolve(info: NsdServiceInfo): NsdServiceInfo? = suspendCancellableCoroutine { continuation ->
        nsdManager.resolveService(info, object : NsdManager.ResolveListener {
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                continuation.resume(serviceInfo)
            }

            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                logger.warn(TAG, "Resolve of ${serviceInfo.serviceName} failed: $errorCode")
                continuation.resume(null)
            }
        })
    }

    /** NsdManager throws when the listener never started, e.g. after a start failure. */
    private fun stopBrowsing(browse: BrowseListener) {
        try {
            nsdManager.stopServiceDiscovery(browse)
        } catch (error: IllegalArgumentException) {
            logger.warn(TAG, "Service discovery was not active", error)
        }
    }

    private fun unregister(registration: LoggingRegistrationListener) {
        try {
            nsdManager.unregisterService(registration)
        } catch (error: IllegalArgumentException) {
            logger.warn(TAG, "Service was not registered", error)
        }
    }

    private companion object {
        const val TAG = "NsdDiscovery"
    }
}
