package com.tfassbender.bucketlist.auth.model

import java.time.Instant

/** Opaque user id (a UUID string); also the JWT subject. Serialized as a bare string by jackson-module-kotlin. */
@JvmInline
value class UserId(val value: String)

/**
 * A registered account. Only the BCrypt [passwordHash] is stored, never the password.
 * Verification and reset tokens are emailed in the clear, but only their SHA-256 hashes are persisted,
 * so a leaked user file can't be used to verify or reset an account.
 *
 * [tokensValidAfter] revokes sessions: JWTs issued before it are rejected. Tokens live for a year,
 * so this is the only way to end a session on a lost device (see doc/accounts_and_sharing.md).
 */
data class User(
    val id: UserId,
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val emailVerified: Boolean,
    val verificationTokenHash: String? = null,
    val verificationTokenExpiresAt: Instant? = null,
    val passwordResetTokenHash: String? = null,
    val passwordResetTokenExpiresAt: Instant? = null,
    val createdAt: Instant,
    val language: String = DEFAULT_LANGUAGE,
    /** Color theme of the UI; stored per account so it follows the user to every device, like [language]. */
    val theme: String = DEFAULT_THEME,
    val tokensValidAfter: Instant? = null,
) {
    /** JWT `iat` has second precision, so the comparison is done in whole seconds. */
    fun acceptsTokenIssuedAt(issuedAtEpochSecond: Long): Boolean =
        tokensValidAfter == null || issuedAtEpochSecond >= tokensValidAfter.epochSecond

    companion object {
        const val DEFAULT_LANGUAGE = "de"
        val SUPPORTED_LANGUAGES = setOf("de", "en")
        const val DEFAULT_THEME = "system"
        val SUPPORTED_THEMES = setOf("system", "dark", "light")
    }
}
