package com.pary.app.data

internal data class EncryptedSecrets(
    val telegramToken: String?,
    val platonusPassword: String?,
)

/**
 * Encrypt both credentials before a SharedPreferences editor is committed.
 * A failure for either credential must fail the whole snapshot.
 */
internal fun encryptSecrets(
    telegramToken: String,
    platonusPassword: String,
    encrypt: (String) -> String,
): Result<EncryptedSecrets> = runCatching {
    fun encode(value: String): String? {
        if (value.isBlank()) return null
        return encrypt(value).also { require(it.isNotBlank()) { "Encryption returned an empty value" } }
    }

    EncryptedSecrets(
        telegramToken = encode(telegramToken),
        platonusPassword = encode(platonusPassword),
    )
}
