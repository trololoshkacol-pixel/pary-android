package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlatonusConnectionTest {
    @Test
    fun domainWithoutSchemeGetsSecureOrigin() {
        assertEquals("https://platonus.example.edu", normalizePlatonusBaseUrl("platonus.example.edu"))
    }

    @Test
    fun webLoginPathAndFragmentAreReducedToApiOrigin() {
        assertEquals(
            "https://platonus.example.edu",
            normalizePlatonusBaseUrl("https://platonus.example.edu/#/login"),
        )
        assertEquals(
            "https://platonus.example.edu:8443",
            normalizePlatonusBaseUrl("http://platonus.example.edu:8443/login"),
        )
    }

    @Test
    fun malformedOrCredentialBearingUrlsAreRejected() {
        assertEquals("", normalizePlatonusBaseUrl(""))
        assertEquals("", normalizePlatonusBaseUrl("https:///login"))
        assertEquals("", normalizePlatonusBaseUrl("https://user:pass@platonus.example.edu"))
    }
}
