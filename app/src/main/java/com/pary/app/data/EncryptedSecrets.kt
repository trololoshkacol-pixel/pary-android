package com.pary.app.data

internal data class EncryptedSecrets(
    val telegramToken: String?,
    val platonusPassword: String?,
)

/** Encrypt credentials before the preference snapshot is committed. */
internal fun encryptSecrets(
    telegramToken: String,
    platonusPassword: String,
    encrypt: (String) -> String,
    preservedTelegramToken: String? = null,
    preservedPlatonusPassword: String? = null,
): Result<EncryptedSecrets> = runCatching {
    fun encode(value: String, preservedCiphertext: String?): String? {
        if (value.isBlank()) return preservedCiphertext?.takeIf { it.startsWith("enc:") }
        return encrypt(value).also { require(it.isNotBlank()) { "Encryption returned an empty value" } }
    }
    EncryptedSecrets(
        telegramToken = encode(telegramToken, preservedTelegramToken),
        platonusPassword = encode(platonusPassword, preservedPlatonusPassword),
    )
}
