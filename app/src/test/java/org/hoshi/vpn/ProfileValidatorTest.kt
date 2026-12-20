package org.hoshi.vpn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileValidatorTest {

    @Test
    fun rejectsBlankConfigurationBeforeCallingParser() {
        var parserCalled = false

        val error = assertThrows(IllegalArgumentException::class.java) {
            ProfileValidator.validate(" \n\t") { parserCalled = true }
        }

        assertEquals("Profile is empty", error.message)
        assertEquals(false, parserCalled)
    }

    @Test
    fun rejectsConfigurationLargerThanOneMiBBeforeCallingParser() {
        var parserCalled = false
        val oversized = "x".repeat(ProfileValidator.MAX_PROFILE_BYTES + 1)

        val error = assertThrows(IllegalArgumentException::class.java) {
            ProfileValidator.validate(oversized) { parserCalled = true }
        }

        assertEquals("Profile exceeds the 1 MiB safety limit", error.message)
        assertEquals(false, parserCalled)
    }

    @Test
    fun acceptsWithinLimitConfigurationWhenParserAcceptsIt() {
        val config = """{"log":{"level":"warn"}}"""
        var parsed: String? = null

        ProfileValidator.validate(config) { parsed = it }

        assertEquals(config, parsed)
    }

    @Test
    fun propagatesParserRejectionWithoutChangingTheInput() {
        val config = """{"outbounds":[]}"""

        val error = assertThrows(IllegalArgumentException::class.java) {
            ProfileValidator.validate(config) {
                throw IllegalArgumentException("invalid sing-box config")
            }
        }

        assertEquals("invalid sing-box config", error.message)
    }

    @Test
    fun enforcesUtf8ByteLimitRatherThanCharacterCount() {
        val multiByte = "é".repeat(ProfileValidator.MAX_PROFILE_BYTES / 2 + 1)

        assertThrows(IllegalArgumentException::class.java) {
            ProfileValidator.validate(multiByte) {}
        }
    }
}
