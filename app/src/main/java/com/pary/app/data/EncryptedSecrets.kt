package com.pary.app.data

internal data class EncryptedSecrets(
    val telegramToken: String?,
    val platonusPassword: String?,
)

/** Encrypt both credentials before the preference snapshot is committed. */
internal fun encryptSecrets(
    telegramToken: String,
    platonusPassword: String,
    encrypt: (String) -> String,
    telegramFallbackCiphertext: String? = null,
    platonusFallbackCiphertext: String? = null,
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
