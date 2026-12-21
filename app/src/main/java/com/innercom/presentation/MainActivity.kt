package com.innercom.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.innercom.presentation.main.MainScreen
import com.innercom.presentation.theme.InnerComTheme
import com.innercom.service.IntercomLifecycle
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val intercomLifecycle: IntercomLifecycle by inject()

    /** Interim request; the onboarding flow will explain it first. A refusal only hides the notification. */
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Talk audio uses voice-communication usage, so volume keys must control the call stream even when idle.
        volumeControlStream = AudioManager.STREAM_VOICE_CALL
        requestNotificationPermissionIfNeeded()
        setContent {
            InnerComTheme {
                MainScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        intercomLifecycle.onAppVisible()
    }

    /** A rotation is not the user leaving; stopping would needlessly restart discovery. */
    override fun onStop() {
        if (!isChangingConfigurations) intercomLifecycle.onAppHidden()
        super.onStop()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) notificationPermission.launch(permission)
    }
}