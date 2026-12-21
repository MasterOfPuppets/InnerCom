package com.innercom.presentation

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.innercom.presentation.main.MainScreen
import com.innercom.presentation.theme.InnerComTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Talk audio uses voice-communication usage, so volume keys must control the call stream even when idle.
        volumeControlStream = AudioManager.STREAM_VOICE_CALL
        setContent {
            InnerComTheme {
                MainScreen()
            }
        }
    }
}
