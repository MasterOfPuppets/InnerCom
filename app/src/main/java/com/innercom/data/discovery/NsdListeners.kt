package com.innercom.data.discovery

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.innercom.core.logging.Logger

private const val TAG = "NsdDiscovery"

internal class BrowseListener(
    private val logger: Logger,
    private val onFound: (NsdServiceInfo) -> Unit,
    private val onLost: (NsdServiceInfo) -> Unit,
) : NsdManager.DiscoveryListener {

    override fun onDiscoveryStarted(serviceType: String) {
        logger.info(TAG, "Browsing $serviceType")
    }

    override fun onDiscoveryStopped(serviceType: String) {
        logger.info(TAG, "Stopped browsing $serviceType")
    }

    override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
        logger.error(TAG, "Browsing $serviceType failed to start: $errorCode")
    }

    override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
        logger.warn(TAG, "Browsing $serviceType failed to stop: $errorCode")
    }

    override fun onServiceFound(serviceInfo: NsdServiceInfo) {
        onFound(serviceInfo)
    }

    override fun onServiceLost(serviceInfo: NsdServiceInfo) {
        onLost(serviceInfo)
    }
}

internal class LoggingRegistrationListener(
    private val logger: Logger,
) : NsdManager.RegistrationListener {

    override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
        logger.info(TAG, "Advertising as ${serviceInfo.serviceName}")
    }

    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
        logger.error(TAG, "Advertising ${serviceInfo.serviceName} failed: $errorCode")
    }

    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
        logger.info(TAG, "Stopped advertising ${serviceInfo.serviceName}")
    }

    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
        logger.warn(TAG, "Stopping advertisement failed: $errorCode")
    }
}
