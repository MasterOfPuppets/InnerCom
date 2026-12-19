package com.innercom.data.discovery

import android.content.Context
import android.net.wifi.WifiManager

/** Many devices filter multicast (and thus mDNS) while no app holds this lock. */
class MulticastLockHolder(context: Context) {

    private val lock = context.applicationContext
        .getSystemService(WifiManager::class.java)
        .createMulticastLock(LOCK_TAG)
        .apply { setReferenceCounted(false) }

    fun acquire() {
        lock.acquire()
    }

    fun release() {
        if (lock.isHeld) lock.release()
    }

    private companion object {
        const val LOCK_TAG = "InnerCom:discovery"
    }
}
