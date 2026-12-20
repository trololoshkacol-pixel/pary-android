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
    fun unreadableCiphertextIsPreservedWhenPlaintextIsUnavailable() {
        val result = encryptSecrets(
            telegramToken = "",
            platonusPassword = "new-password",
            encrypt = { "enc:$it" },
            telegramFallbackCiphertext = "enc:unreadable-telegram",
            platonusFallbackCiphertext = "enc:old-platonus",
        )
        assertTrue(result.isSuccess)
        assertEquals("enc:unreadable-telegram", result.getOrThrow().telegramToken)
        assertEquals("enc:new-password", result.getOrThrow().platonusPassword)
    }

    @Test
    fun explicitlyClearedCredentialDoesNotReuseFallbackCiphertext() {
        val result = encryptSecrets(
            telegramToken = "",
            platonusPassword = "",
            encrypt = { error("Blank credentials must not be encrypted") },
        )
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
    @Test
    fun blankCredentialUpdatePreservesUnreadableCiphertext() {
        val result = updateCredential(
            currentPlaintext = "",
            fallbackCiphertext = "enc:unreadable-platonus",
            proposedValue = "",
        )
        assertEquals("", result.plaintext)
        assertEquals("enc:unreadable-platonus", result.fallbackCiphertext)
    }

    @Test
    fun allWhitespacePasswordCanBeStoredAsARealCredential() {
        val result = updateCredential(
            currentPlaintext = "",
            fallbackCiphertext = "enc:unreadable-platonus",
            proposedValue = "   ",
        )
        assertEquals("   ", result.plaintext)
        assertNull(result.fallbackCiphertext)
    }

    @Test
    fun nonBlankCredentialUpdatePreservesPasswordWhitespace() {
        val result = updateCredential(
            currentPlaintext = "",
            fallbackCiphertext = "enc:unreadable-platonus",
            proposedValue = "  new-password  ",
        )
        assertEquals("  new-password  ", result.plaintext)
        assertNull(result.fallbackCiphertext)
    }

    @Test
    fun nonBlankCredentialUpdateReplacesUnreadableCiphertext() {
        val result = updateCredential(
            currentPlaintext = "",
            fallbackCiphertext = "enc:unreadable-platonus",
            proposedValue = "new-password",
        )
        assertEquals("new-password", result.plaintext)
        assertNull(result.fallbackCiphertext)
    }

    @Test
    fun legacySecretMigrationPersistsOnlyEncryptedValue() {
        var persisted: String? = null
        val migrated = Secure.migrateLegacySecret(
            stored = "legacy-token",
            plaintext = "legacy-token",
            encrypt = { "enc:$it" },
            persist = { persisted = it },
        )
        assertTrue(migrated)
        assertEquals("enc:legacy-token", persisted)
    }

    @Test
    fun failedEncryptionKeepsLegacySecretUnchanged() {
        var persistCalled = false
        val migrated = Secure.migrateLegacySecret(
            stored = "legacy-token",
            plaintext = "legacy-token",
            encrypt = { error("Keystore unavailable") },
            persist = { persistCalled = true },
        )
        assertFalse(migrated)
        assertFalse(persistCalled)
    }

    @Test
    fun encryptedOrEmptySecretIsNotMigratedAgain() {
        var persistCalled = false
        val persist: (String) -> Unit = { persistCalled = true }
        assertFalse(Secure.migrateLegacySecret("enc:already-encrypted", "token", { "enc:$it" }, persist))
        assertFalse(Secure.migrateLegacySecret("", "", { "enc:$it" }, persist))
        assertFalse(persistCalled)
    }

}
