package com.example

import com.example.privacy.PrivacyEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `normalize domain strips scheme www and path`() {
        assertEquals("tracker.example.com", PrivacyEngine.normalizeDomain("https://www.tracker.example.com/pixel?id=1"))
    }

    @Test
    fun `built in and custom host blocking respects allowlist precedence`() {
        assertTrue(
            PrivacyEngine.isHostBlocked(
                host = "ssl.google-analytics.com",
                trackerBlockingEnabled = true,
                customBlockedHosts = emptySet(),
                customAllowedHosts = emptySet(),
            ),
        )
        assertFalse(
            PrivacyEngine.isHostBlocked(
                host = "ssl.google-analytics.com",
                trackerBlockingEnabled = true,
                customBlockedHosts = emptySet(),
                customAllowedHosts = setOf("google-analytics.com"),
            ),
        )
        assertTrue(
            PrivacyEngine.isHostBlocked(
                host = "sub.custom-tracker.example",
                trackerBlockingEnabled = true,
                customBlockedHosts = setOf("custom-tracker.example"),
                customAllowedHosts = emptySet(),
            ),
        )
    }
}
