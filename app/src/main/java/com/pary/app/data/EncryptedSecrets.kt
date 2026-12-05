package com.pary.app.data

internal data class EncryptedSecrets(
    val telegramToken: String?,
    val platonusPassword: String?,
)

internal data class CredentialUpdate(
    val plaintext: String,
    val fallbackCiphertext: String?,
)

/** A blank form field means "leave unchanged", not "erase a possibly unreadable secret". */
internal fun updateCredential(
    currentPlaintext: String,
    fallbackCiphertext: String?,
    proposedValue: String,
): CredentialUpdate {
    val normalized = proposedValue.trim()
    return if (normalized.isEmpty()) {
        CredentialUpdate(currentPlaintext, fallbackCiphertext)
    } else {
        CredentialUpdate(normalized, null)
    }
}

/** Encrypt both credentials before the preference snapshot is committed. */
internal fun encryptSecrets(
    telegramToken: String,
    platonusPassword: String,
    telegramFallbackCiphertext: String? = null,
    platonusFallbackCiphertext: String? = null,
    encrypt: (String) -> String,
): Result<EncryptedSecrets> = runCatching {
    fun encode(value: String, fallbackCiphertext: String?): String? {
        if (value.isBlank()) return fallbackCiphertext?.takeIf { it.isNotBlank() }
        return encrypt(value).also { require(it.isNotBlank()) { "Encryption returned an empty value" } }
    }
    EncryptedSecrets(
        telegramToken = encode(telegramToken, telegramFallbackCiphertext),
        platonusPassword = encode(platonusPassword, platonusFallbackCiphertext),
    )
}
