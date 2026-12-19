package com.innercom.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DeviceIdTest {

    @Test
    fun `canonical string round trips`() {
        val text = "123e4567-e89b-42d3-a456-426614174000"

        assertEquals(text, DeviceId.parse(text).toString())
    }

    @Test
    fun `parse accepts upper case`() {
        assertEquals(
            DeviceId.parse("abcdef01-2345-4678-9abc-def012345678"),
            DeviceId.parse("ABCDEF01-2345-4678-9ABC-DEF012345678"),
        )
    }

    @Test
    fun `parse rejects malformed text`() {
        listOf("", "not-a-uuid", "123e4567e89b42d3a456426614174000", "123e4567-e89b-42d3-a456-42661417400g")
            .forEach { assertNull(it, DeviceId.parse(it)) }
    }

    @Test
    fun `random ids are version 4 with rfc 4122 variant`() {
        repeat(100) {
            val text = DeviceId.random(Random(it)).toString()

            assertEquals('4', text[14])
            assertTrue(text, text[19] in "89ab")
        }
    }
}
