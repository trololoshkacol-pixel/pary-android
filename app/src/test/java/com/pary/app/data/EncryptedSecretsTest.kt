package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedSecretsTest {
    @Test
    fun encryptsBothCredentialsBeforeReturningSnapshotValues() {
        val result = encryptSecrets("telegram-token", "platonus-password") { "enc:$it" }
        assertTrue(result.isSuccess)
        assertEquals("enc:telegram-token", result.getOrThrow().telegramToken)
        assertEquals("enc:platonus-password", result.getOrThrow().platonusPassword)
    }

    @Test
    fun blankCredentialsAreRepresentedAsClearedValues() {
        val result = encryptSecrets("", "  ") { error("Blank credentials must not be encrypted") }
        assertTrue(result.isSuccess)
        assertNull(result.getOrThrow().telegramToken)
        assertNull(result.getOrThrow().platonusPassword)
    }

    @Test
    fun failureForEitherCredentialFailsTheWholeSnapshot() {
        val result = encryptSecrets("telegram-token", "platonus-password") { value ->
            if (value == "platonus-password") error("Keystore unavailable")
            "enc:$value"
        }
        assertFalse(result.isSuccess)
    }

    @Test
    fun emptyCiphertextIsRejected() {
        assertFalse(encryptSecrets("telegram-token", "") { "" }.isSuccess)
    }
}
