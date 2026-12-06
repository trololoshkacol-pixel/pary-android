package com.pary.app.data

import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class ConnectionFailureKind {
    INVALID_REQUEST,
    AUTHENTICATION_REQUIRED,
    ACCESS_FORBIDDEN,
    ROUTE_UNAVAILABLE,
    METHOD_UNSUPPORTED,
    NETWORK_TIMEOUT,
    RATE_LIMITED,
    SERVER_UNAVAILABLE,
    UNKNOWN
}

data class ConnectionIssue(
    val kind: ConnectionFailureKind,
    val userMessage: String,
    val retryable: Boolean,
    val retryAfterMillis: Long? = null
)

/** Conservative HTTP classification shared by all academic provider adapters. */
object ConnectionFailureClassifier {
    fun fromHttpStatus(statusCode: Int, retryAfterSeconds: Long? = null): ConnectionIssue =
        when (statusCode) {
            400 -> ConnectionIssue(
                ConnectionFailureKind.INVALID_REQUEST,
                "Система не приняла запрос. Проверьте настройки подключения.",
                false
            )
            401 -> ConnectionIssue(
                ConnectionFailureKind.AUTHENTICATION_REQUIRED,
                "Нужно войти в учебную систему заново. Проверьте данные входа.",
                false
            )
            403 -> ConnectionIssue(
                ConnectionFailureKind.ACCESS_FORBIDDEN,
                "Учебная система запретила доступ. Это не обязательно означает, что пароль неверный.",
                false
            )
            404 -> ConnectionIssue(
                ConnectionFailureKind.ROUTE_UNAVAILABLE,
                "Этот способ получения данных не поддерживается системой.",
                false
            )
            405, 501 -> ConnectionIssue(
                ConnectionFailureKind.METHOD_UNSUPPORTED,
                "Этот способ запроса не поддерживается системой.",
                false
            )
            408, 425 -> ConnectionIssue(
                ConnectionFailureKind.NETWORK_TIMEOUT,
                "Система не ответила вовремя. PARY сможет повторить попытку позже.",
                true
            )
            429 -> ConnectionIssue(
                ConnectionFailureKind.RATE_LIMITED,
                "Слишком много запросов. PARY подождёт перед следующей попыткой.",
                true,
                retryAfterSeconds?.coerceAtLeast(
                    0L
                )?.coerceAtMost(MAX_SERVER_RETRY_AFTER_SECONDS)?.times(1_000L)
            )
            in 500..599 -> ConnectionIssue(
                ConnectionFailureKind.SERVER_UNAVAILABLE,
                "Сервер учебной системы временно недоступен. Сохранённые данные останутся доступны.",
                true
            )
            in 400..499 -> ConnectionIssue(
                ConnectionFailureKind.INVALID_REQUEST,
                "Учебная система отклонила запрос (код $statusCode).",
                false
            )
            else -> ConnectionIssue(
                ConnectionFailureKind.UNKNOWN,
                "Не удалось определить причину ответа учебной системы.",
                false
            )
        }

    /**
     * Platonus currently exposes its failure as a localized message rather than a typed HTTP result.
     * Keep permanent configuration/auth/access failures terminal while retrying transient failures.
     */
    fun shouldRetryPlatonusSync(message: String): Boolean {
        val statusCode = Regex("""(?:\(|код\s*)([1-5]\d{2})(?:\)|\b)""", RegexOption.IGNORE_CASE)
            .findAll(message)
            .lastOrNull()
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()
        if (statusCode != null) return fromHttpStatus(statusCode).retryable

        val normalized = message.lowercase()
        return listOf(
            "не указан адрес",
            "неверный адрес",
            "нужны логин и пароль",
            "вход не удался",
            "сервер не выдал токен"
        ).none(normalized::contains)
    }

    /** Parses both legal Retry-After forms: delta-seconds and an HTTP date. */
    fun parseRetryAfterMillis(headerValue: String?, now: Instant = Instant.now()): Long? {
        val value = headerValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val seconds = value.toLongOrNull()
        val millis = if (seconds != null) {
            seconds.coerceAtLeast(0L).coerceAtMost(MAX_SERVER_RETRY_AFTER_SECONDS) * 1_000L
        } else {
            runCatching {
                val target = ZonedDateTime.parse(
                    value,
                    DateTimeFormatter.RFC_1123_DATE_TIME
                ).toInstant()
                Duration.between(now, target).toMillis().coerceAtLeast(0L)
            }.getOrNull() ?: return null
        }
        return millis.coerceAtMost(MAX_SERVER_RETRY_AFTER_SECONDS * 1_000L)
    }

    /** 403 is an access decision, not permission to probe alternate endpoints. */
    fun mayTryAnotherRoute(statusCode: Int): Boolean =
        statusCode == 404 || statusCode == 405 || statusCode == 501

    /** Bounded exponential backoff; never retry earlier than Retry-After. */
    fun retryDelayMillis(attempt: Int, retryAfterMillis: Long? = null): Long {
        val exponent = (attempt.coerceAtLeast(1) - 1).coerceAtMost(18)
        val exponential = (BASE_RETRY_DELAY_MILLIS * (1L shl exponent)).coerceAtMost(
            MAX_RETRY_DELAY_MILLIS
        )
        return maxOf(exponential, retryAfterMillis?.coerceAtLeast(0L) ?: 0L)
            .coerceAtMost(MAX_SERVER_RETRY_AFTER_SECONDS * 1_000L)
    }

    private const val BASE_RETRY_DELAY_MILLIS = 1_000L
    private const val MAX_RETRY_DELAY_MILLIS = 5 * 60 * 1_000L
    private const val MAX_SERVER_RETRY_AFTER_SECONDS = 6 * 60 * 60L
}
