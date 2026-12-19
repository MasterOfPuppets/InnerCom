package com.innercom.data.logging

import android.util.Log
import com.innercom.core.logging.Logger

class AndroidLogger : Logger {

    override fun debug(tag: String, message: String) {
        Log.d(prefixed(tag), message)
    }

    override fun info(tag: String, message: String) {
        Log.i(prefixed(tag), message)
    }

    override fun warn(tag: String, message: String, error: Throwable?) {
        Log.w(prefixed(tag), message, error)
    }

    override fun error(tag: String, message: String, error: Throwable?) {
        Log.e(prefixed(tag), message, error)
    }

    private fun prefixed(tag: String) = "$TAG_PREFIX$tag"

    private companion object {
        const val TAG_PREFIX = "InnerCom."
    }
}
