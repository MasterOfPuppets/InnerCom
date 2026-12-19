package com.innercom.data.audio

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/** Dedicated threads with audio priority, so blocking audio I/O never starves or is starved by other work. */
class AudioDispatchers {
    val capture: CoroutineDispatcher = audioThread("InnerCom-capture")
    val playback: CoroutineDispatcher = audioThread("InnerCom-playback")

    private fun audioThread(name: String): CoroutineDispatcher =
        Executors.newSingleThreadExecutor { runnable ->
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                runnable.run()
            }, name)
        }.asCoroutineDispatcher()
}
