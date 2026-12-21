package com.innercom.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.innercom.R
import com.innercom.core.domain.session.TalkState
import com.innercom.presentation.MainActivity

/** The persistent notification of [IntercomService], with silence and open actions. */
class IntercomNotification(private val context: Context) {

    data class Content(
        val deviceName: String?,
        val talk: TalkState,
        val muted: Boolean,
    ) {
        companion object {
            val EMPTY = Content(deviceName = null, talk = TalkState(), muted = false)
        }
    }

    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        createChannel()
    }

    fun show(content: Content) {
        manager.notify(ID, build(content))
    }

    fun build(content: Content): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.deviceName ?: context.getString(R.string.app_name))
            .setContentText(statusText(content))
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { addActions(this, content) }
            .build()

    /** Silence only cuts the talk being heard; muting the whole app stays in the app, where it is visible. */
    private fun addActions(builder: NotificationCompat.Builder, content: Content) {
        if (content.talk.incoming != null) {
            builder.addAction(0, context.getString(R.string.notification_action_silence), serviceIntent(ACTION_SILENCE_TALK))
        }
        builder.addAction(0, context.getString(R.string.notification_action_open), openAppIntent())
    }

    private fun statusText(content: Content): String {
        val talk = content.talk
        val target = talk.target
        val incoming = talk.incoming
        return when {
            talk.inCall -> context.getString(R.string.talk_paused_in_call)
            talk.isTalkingToEveryone -> context.getString(R.string.notification_talking_to_everyone)
            talk.isTransmitting && target != null -> context.getString(R.string.notification_talking_to, target.name)
            incoming != null -> incomingText(talk.incomingSpeakerName, incoming.isDirect)
            content.muted -> context.getString(R.string.notification_muted)
            target != null -> context.getString(R.string.talk_target, target.name)
            talk.hasPeers -> context.getString(R.string.notification_choose_target)
            else -> context.getString(R.string.talk_target_nobody)
        }
    }

    private fun incomingText(speakerName: String?, isDirect: Boolean): String {
        speakerName ?: return context.getString(R.string.talk_receiving_unknown)
        return context.getString(if (isDirect) R.string.talk_receiving_direct_from else R.string.talk_receiving_from, speakerName)
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(
        context,
        action.hashCode(),
        Intent(context, IntercomService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Low importance: the notification must never ring or vibrate on its own. */
    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ID = 1
        const val CHANNEL_ID = "intercom"
        const val ACTION_SILENCE_TALK = "com.innercom.action.SILENCE_TALK"
    }
}