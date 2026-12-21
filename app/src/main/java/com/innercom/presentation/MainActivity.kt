package com.innercom.presentation

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.innercom.presentation.theme.InnerComTheme
import com.innercom.service.IntercomLifecycle
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val intercomLifecycle: IntercomLifecycle by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Talk audio uses voice-communication usage, so volume keys must control the call stream even when idle.
        volumeControlStream = AudioManager.STREAM_VOICE_CALL
        setContent {
            InnerComTheme {
                AppRoot()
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
}