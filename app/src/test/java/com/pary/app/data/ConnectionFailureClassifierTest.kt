package com.pary.app.data

import java.net.URI
import java.time.Instant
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
        assertEquals(
            90_000L,
            ConnectionFailureClassifier.retryDelayMillis(1, issue.retryAfterMillis)
        )
        assertEquals(300_000L, ConnectionFailureClassifier.retryDelayMillis(20))
    }

    @Test
    fun invalidRetryAfterIsClampedAndMissingValueStaysNull() {
        assertEquals(0L, ConnectionFailureClassifier.fromHttpStatus(429, -10).retryAfterMillis)
        assertNull(ConnectionFailureClassifier.fromHttpStatus(429).retryAfterMillis)
        assertEquals(21_600_000L, ConnectionFailureClassifier.retryDelayMillis(1, Long.MAX_VALUE))
    }

    @Test
    fun retryAfterParsesSecondsAndHttpDates() {
        assertEquals(
            90_000L,
            ConnectionFailureClassifier.parseRetryAfterMillis("90", Instant.EPOCH)
        )
        assertEquals(
            120_000L,
            ConnectionFailureClassifier.parseRetryAfterMillis(
                "Thu, 1 Jan 1970 00:02:00 GMT",
                Instant.EPOCH
            )
        )
        assertEquals(
            0L,
            ConnectionFailureClassifier.parseRetryAfterMillis(
                "Wed, 31 Dec 1969 23:59:00 GMT",
                Instant.EPOCH
            )
        )
        assertNull(ConnectionFailureClassifier.parseRetryAfterMillis("not-a-date", Instant.EPOCH))
    }

    @Test
    fun credentialsAndSessionsNeverRevealSecretsInToString() {
        val credentials =
            ProviderCredentials(
                URI("https://university.example"),
                "student",
                "secret".toCharArray()
            )
        val session = ProviderSession("platonus", "private-token", Instant.EPOCH)
        assertFalse(credentials.toString().contains("secret"))
        assertFalse(credentials.toString().contains("student"))
        assertFalse(session.toString().contains("private-token"))
        credentials.clearSecret()
        assertTrue(credentials.password.all { it == '\u0000' })
    }

    @Test
    fun partialSyncCanReportSuccessAndFailureTogether() {
        val result = ProviderSyncResult(
            mapOf(
                AcademicCapability.SCHEDULE to CapabilitySyncResult.Updated(12, Instant.EPOCH),
                AcademicCapability.GRADES to CapabilitySyncResult.Unavailable(
                    ConnectionFailureClassifier.fromHttpStatus(403)
                ),
                AcademicCapability.ATTENDANCE to CapabilitySyncResult.Unsupported
            ),
            Instant.EPOCH
        )
        assertTrue(result.hasSuccessfulData)
        assertTrue(result.hasPartialFailure)
    }

    @Test
    fun platonusSyncDoesNotRetryPermanentAuthenticationOrAccessFailures() {
        assertFalse(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Сервер запретил запрос авторизации (403)."
            )
        )
        assertFalse(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Вход не удался: сессия истекла или неверный логин/пароль (401)."
            )
        )
        assertFalse(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Неверный адрес Platonus"
            )
        )
        assertFalse(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Нужны логин и пароль"
            )
        )
    }

    @Test
    fun platonusSyncRetriesTransientNetworkAndServerFailures() {
        assertTrue(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Не удалось связаться с сервером: timeout"
            )
        )
        assertTrue(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Не удалось связаться с сервером 192.168.1.5: timeout"
            )
        )
        assertTrue(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Сервер учебной системы временно недоступен (503)"
            )
        )
        assertTrue(
            ConnectionFailureClassifier.shouldRetryPlatonusSync(
                "Слишком много запросов (429)"
            )
        )
    }
}
