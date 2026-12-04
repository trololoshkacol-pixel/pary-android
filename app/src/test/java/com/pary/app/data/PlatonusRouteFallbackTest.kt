package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlatonusRouteFallbackTest {
    @Test
    fun routeDiscoveryContinuesOnlyForMissingOrUnsupportedRoutes() {
        assertEquals(false, shouldTryNextScheduleEndpoint(403))
        assertEquals(true, shouldTryNextScheduleEndpoint(404))
        assertEquals(true, shouldTryNextScheduleEndpoint(405))
        assertEquals(true, shouldTryNextScheduleEndpoint(501))
    }

    @Test
    fun authenticationAccessRateLimitAndServerFailuresRemainTerminal() {
        assertEquals(false, shouldTryNextScheduleEndpoint(200))
        assertEquals(false, shouldTryNextScheduleEndpoint(401))
        assertEquals(false, shouldTryNextScheduleEndpoint(403))
        assertEquals(false, shouldTryNextScheduleEndpoint(429))
        assertEquals(false, shouldTryNextScheduleEndpoint(500))
        assertEquals(false, shouldTryNextScheduleEndpoint(-1))
    }
}
