package com.innercom.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.innercom.core.domain.audio.ObserveMutedUseCase
import com.innercom.core.domain.audio.SkipIncomingTalkUseCase
import com.innercom.core.domain.identity.ObserveDeviceIdentityUseCase
import com.innercom.core.domain.session.TalkController
import com.innercom.core.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Keeps the intercom alive with the screen off. Microphone type only: it authorises, but never opens, the mic. */
class IntercomService : Service() {

    private val lifecycle: IntercomLifecycle by inject()
    private val talkController: TalkController by inject()
    private val observeMuted: ObserveMutedUseCase by inject()
    private val skipIncomingTalk: SkipIncomingTalkUseCase by inject()
    private val observeIdentity: ObserveDeviceIdentityUseCase by inject()
    private val logger: Logger by inject()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notifications: IntercomNotification

    override fun onCreate() {
        super.onCreate()
        notifications = IntercomNotification(this)
        if (!enterForeground()) return stopSelf()
        lifecycle.onServiceStarted()
        scope.launch { keepNotificationUpdated() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == IntercomNotification.ACTION_SILENCE_TALK) skipIncomingTalk()
        // Not sticky: Android 14+ refuses to restart a microphone service while the app is in the background.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        lifecycle.onServiceStopped()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** ServiceCompat ignores the type before Android 10, so the newer constant is safe on every version. */
    @SuppressLint("InlinedApi")
    private fun enterForeground(): Boolean = try {
        ServiceCompat.startForeground(
            this,
            IntercomNotification.ID,
            notifications.build(IntercomNotification.Content.EMPTY),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
        true
    } catch (error: RuntimeException) {
        logger.error(TAG, "Could not start the foreground service", error)
        false
    }

    private suspend fun keepNotificationUpdated() {
        combine(talkController.state, observeMuted(), observeIdentity()) { talk, muted, identity ->
            IntercomNotification.Content(identity.name, talk, muted)
        }.collect(notifications::show)
    }

    private companion object {
        const val TAG = "IntercomService"
    }
}