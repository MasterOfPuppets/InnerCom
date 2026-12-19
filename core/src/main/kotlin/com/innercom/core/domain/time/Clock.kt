package com.innercom.core.domain.time

import kotlin.time.TimeSource

fun interface Clock {
    fun nowMillis(): Long
}

/** Monotonic so timeouts are not affected by wall-clock changes. */
object MonotonicClock : Clock {
    private val start = TimeSource.Monotonic.markNow()

    override fun nowMillis(): Long = start.elapsedNow().inWholeMilliseconds
}
