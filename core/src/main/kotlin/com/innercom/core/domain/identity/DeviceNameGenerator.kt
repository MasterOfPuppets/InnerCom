package com.innercom.core.domain.identity

import kotlin.random.Random

/** Generates playful default device names such as "Brave Marconi", in the spirit of Docker. */
class DeviceNameGenerator(
    private val random: Random = Random.Default,
) {

    fun generate(): String = "${NameWords.ADJECTIVES.random(random)} ${NameWords.PIONEERS.random(random)}"
}
