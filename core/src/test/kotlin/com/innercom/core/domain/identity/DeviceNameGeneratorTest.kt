package com.innercom.core.domain.identity

import com.innercom.core.protocol.ProtocolSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DeviceNameGeneratorTest {

    @Test
    fun `name is an adjective followed by a pioneer`() {
        val (adjective, pioneer) = DeviceNameGenerator(Random(1)).generate().split(" ")

        assertTrue(adjective in NameWords.ADJECTIVES)
        assertTrue(pioneer in NameWords.PIONEERS)
    }

    @Test
    fun `same seed produces same name`() {
        assertEquals(DeviceNameGenerator(Random(7)).generate(), DeviceNameGenerator(Random(7)).generate())
    }

    @Test
    fun `longest possible name fits the protocol limit`() {
        val longest = "${NameWords.ADJECTIVES.maxBy { it.length }} ${NameWords.PIONEERS.maxBy { it.length }}"

        assertTrue(longest.encodeToByteArray().size <= ProtocolSpec.MAX_DEVICE_NAME_BYTES)
    }

    @Test
    fun `word lists have no duplicates and are single ascii words`() {
        listOf(NameWords.ADJECTIVES, NameWords.PIONEERS).forEach { words ->
            assertEquals(words.size, words.toSet().size)
            assertTrue(words.all { it.matches(Regex("^[A-Z][a-z]+$")) })
        }
    }
}
