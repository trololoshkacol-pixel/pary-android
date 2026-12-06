package com.pary.app.data

import java.net.URI
import java.time.Instant

/** Provider-neutral contract for university portals and learning platforms. */
enum class AcademicCapability {
    PROFILE,
    SCHEDULE,
    GRADES,
    ATTENDANCE,
    ASSIGNMENTS,
    EXAMS,
    TRANSCRIPT
}

enum class AcademicProviderKind {
    PLATONUS,
    MOODLE,
    CANVAS,
    UNIVERSITY_PORTAL,
    ICALENDAR,
    FILE_IMPORT,
    MANUAL
}

class ProviderCredentials(val portal: URI, val username: String, val password: CharArray) {
    override fun toString(): String =
        "ProviderCredentials(portal=$portal, username=[redacted], password=[redacted])"

    fun clearSecret() {
        password.fill('\u0000')
    }
}

/** Opaque in-memory session. Persisted credentials must use Android Keystore. */
class ProviderSession(
    val providerId: String,
    val opaqueToken: String,
    val expiresAt: Instant? = null
) {
    override fun toString(): String =
        "ProviderSession(providerId=$providerId, token=[redacted], expiresAt=$expiresAt)"
}

data class ProviderAccount(
    val externalId: String = "",
    val displayName: String = "",
    val groupName: String = ""
)

sealed interface ProviderUserAction {
    data class OpenOfficialLogin(val url: URI) : ProviderUserAction
    data class EnterOneTimeCode(val destinationHint: String = "") : ProviderUserAction
    data class CompleteCaptcha(val officialLoginUrl: URI) : ProviderUserAction
    data class ConfirmConsent(val explanation: String) : ProviderUserAction
}

sealed interface ProviderConnectResult {
    data class Connected(
        val session: ProviderSession,
        val account: ProviderAccount,
        val capabilities: Set<AcademicCapability>
    ) : ProviderConnectResult

    data class RequiresUserAction(val action: ProviderUserAction) : ProviderConnectResult
    data class Failed(val issue: ConnectionIssue) : ProviderConnectResult
}

sealed interface CapabilitySyncResult {
    data class Updated(val records: Int, val completedAt: Instant) : CapabilitySyncResult
    data class Unavailable(val issue: ConnectionIssue) : CapabilitySyncResult
    data object Unsupported : CapabilitySyncResult
}

data class ProviderSyncResult(
    val results: Map<AcademicCapability, CapabilitySyncResult>,
    val completedAt: Instant
) {
    val hasSuccessfulData: Boolean
        get() = results.values.any { it is CapabilitySyncResult.Updated }

    val hasPartialFailure: Boolean
        get() = results.values.any { it is CapabilitySyncResult.Unavailable }
}

/**
 * Each provider owns its protocol and version differences. A failed module must
 * not discard successful data from other modules in the same synchronization.
 */
interface AcademicProviderAdapter {
    val id: String
    val displayName: String
    val kind: AcademicProviderKind
    val supportedCapabilities: Set<AcademicCapability>

    fun supports(portal: URI): Boolean

    suspend fun connect(credentials: ProviderCredentials): ProviderConnectResult

    suspend fun synchronize(
        session: ProviderSession,
        requested: Set<AcademicCapability>
    ): ProviderSyncResult
}
