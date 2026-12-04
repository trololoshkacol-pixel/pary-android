package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionFailureClassifierTest {
    @Test
    fun forbiddenIsNotTreatedAsAnUnsupportedRoute() {
        val issue = ConnectionFailureClassifier.fromHttpStatus(403)
        assertEquals(ConnectionFailureKind.ACCESS_FORBIDDEN, issue.kind)
        assertFalse(issue.retryable)
        assertFalse(ConnectionFailureClassifier.mayTryAnotherRoute(403))
    }

    @Test
    fun authenticationAndRateLimitAreNotRouteFallbackSignals() {
        assertFalse(ConnectionFailureClassifier.mayTryAnotherRoute(401))
        assertFalse(ConnectionFailureClassifier.mayTryAnotherRoute(429))
        assertFalse(ConnectionFailureClassifier.mayTryAnotherRoute(500))
    }

    @Test
    fun onlyMissingOrUnsupportedRoutesCanBeDiscovered() {
        assertTrue(ConnectionFailureClassifier.mayTryAnotherRoute(404))
        assertTrue(ConnectionFailureClassifier.mayTryAnotherRoute(405))
        assertTrue(ConnectionFailureClassifier.mayTryAnotherRoute(501))
        assertFalse(ConnectionFailureClassifier.mayTryAnotherRoute(200))
    }

    @Test
    fun transientServerFailuresCanBeRetried() {
        assertTrue(ConnectionFailureClassifier.fromHttpStatus(408).retryable)
        assertTrue(ConnectionFailureClassifier.fromHttpStatus(425).retryable)
        assertTrue(ConnectionFailureClassifier.fromHttpStatus(503).retryable)
        assertFalse(ConnectionFailureClassifier.fromHttpStatus(400).retryable)
    }

    @Test
    fun retryAfterIsPreservedAndBackoffIsBounded() {
        val issue = ConnectionFailureClassifier.fromHttpStatus(429, retryAfterSeconds = 90)
        assertEquals(90_000L, issue.retryAfterMillis)
        assertEquals(90_000L, ConnectionFailureClassifier.retryDelayMillis(1, issue.retryAfterMillis))
        assertEquals(300_000L, ConnectionFailureClassifier.retryDelayMillis(20))
    }

    @Test
    fun invalidRetryAfterIsClampedAndMissingValueStaysNull() {
        assertEquals(0L, ConnectionFailureClassifier.fromHttpStatus(429, -10).retryAfterMillis)
        assertNull(ConnectionFailureClassifier.fromHttpStatus(429).retryAfterMillis)
        assertEquals(21_600_000L, ConnectionFailureClassifier.retryDelayMillis(1, Long.MAX_VALUE))
    }
}
