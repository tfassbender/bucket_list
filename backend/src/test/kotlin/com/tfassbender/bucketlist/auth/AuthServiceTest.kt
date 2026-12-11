package com.tfassbender.bucketlist.auth

import com.tfassbender.bucketlist.auth.model.UserId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthServiceTest {

    @TempDir
    lateinit var dataDir: Path

    private var now = Instant.parse("2026-12-10T10:00:00.500Z")
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = now
    }
    private val emails = RecordingEmailSender()
    private var nextId = 0

    private fun service(emailDisabled: Boolean) = AuthService(
        users = UserRepository(dataDir),
        emailSender = emails,
        tokenIssuer = object : TokenIssuer {
            override fun issue(userId: UserId) = "token-${userId.value}"
        },
        clock = clock,
        emailDisabled = emailDisabled,
        verificationTtlMinutes = 60,
        resetTtlMinutes = 30,
        idGenerator = { "user-${nextId++}" },
    )

    private val tobias = RegisterCommand("Tobias@Example.com ", "Tobias", "secret-password")

    @Test
    fun `register with email disabled returns a token, normalizes the email and defaults to German`() {
        val outcome = service(emailDisabled = true).register(tobias)

        assertEquals("tobias@example.com", outcome.user.email)
        assertTrue(outcome.user.emailVerified)
        assertEquals("de", outcome.user.language)
        assertEquals("token-user-0", outcome.token)
    }

    @Test
    fun `register with email enabled sends a verification mail in the chosen language and returns no token`() {
        val outcome = service(emailDisabled = false).register(tobias.copy(language = "en"))

        assertNull(outcome.token)
        assertFalse(outcome.user.emailVerified)
        assertEquals("en", emails.languages.single())
    }

    @Test
    fun `verification token from the mail verifies the account`() {
        val auth = service(emailDisabled = false)
        auth.register(tobias)

        val outcome = auth.verifyEmail(emails.verificationTokens.single())

        assertTrue(outcome.user.emailVerified)
        assertNotNull(outcome.token)
    }

    @Test
    fun `login before verification is rejected when email is enabled`() {
        val auth = service(emailDisabled = false)
        auth.register(tobias)

        val error = assertThrows<AuthException> { auth.login("tobias@example.com", "secret-password") }

        assertEquals(AuthError.EMAIL_NOT_VERIFIED, error.error)
    }

    @Test
    fun `duplicate email and display name are rejected`() {
        val auth = service(emailDisabled = true)
        auth.register(tobias)

        val emailTaken = assertThrows<AuthException> { auth.register(tobias.copy(displayName = "Other")) }
        val nameTaken = assertThrows<AuthException> { auth.register(tobias.copy(email = "x@example.com", displayName = "TOBIAS")) }

        assertEquals(AuthError.EMAIL_TAKEN, emailTaken.error)
        assertEquals(AuthError.DISPLAY_NAME_TAKEN, nameTaken.error)
    }

    @Test
    fun `wrong password and unknown user give the same error`() {
        val auth = service(emailDisabled = true)
        auth.register(tobias)

        val wrongPassword = assertThrows<AuthException> { auth.login("tobias@example.com", "nope-nope-nope") }
        val unknownUser = assertThrows<AuthException> { auth.login("eva@example.com", "secret-password") }

        assertEquals(AuthError.INVALID_CREDENTIALS, wrongPassword.error)
        assertEquals(AuthError.INVALID_CREDENTIALS, unknownUser.error)
    }

    @Test
    fun `password reset flow sets a new password and revokes older tokens`() {
        val auth = service(emailDisabled = false)
        val userId = auth.register(tobias).user.id
        auth.verifyEmail(emails.verificationTokens.single())
        val oldTokenIssuedAt = now.epochSecond
        now = now.plusSeconds(60)

        auth.requestPasswordReset("TOBIAS@example.com")
        auth.resetPassword(emails.resetTokens.single(), "new-password-123")

        assertNotNull(auth.login("tobias@example.com", "new-password-123").token)
        assertFalse(auth.acceptsToken(userId, oldTokenIssuedAt))
        assertTrue(auth.acceptsToken(userId, now.epochSecond))
    }

    @Test
    fun `forgot password for an unknown email stays silent`() {
        service(emailDisabled = false).requestPasswordReset("nobody@example.com")

        assertTrue(emails.resetTokens.isEmpty())
    }

    @Test
    fun `email flows are refused while email is disabled`() {
        val error = assertThrows<AuthException> { service(emailDisabled = true).requestPasswordReset("x@example.com") }

        assertEquals(AuthError.EMAIL_FEATURES_DISABLED, error.error)
    }

    @Test
    fun `logout on all devices revokes tokens issued before, but not the fresh one`() {
        val auth = service(emailDisabled = true)
        val userId = auth.register(tobias).user.id
        val oldTokenIssuedAt = now.epochSecond
        now = now.plusSeconds(3600)

        auth.logoutAll(userId)

        assertFalse(auth.acceptsToken(userId, oldTokenIssuedAt))
        // The fresh token is issued within the same second as the revocation.
        assertTrue(auth.acceptsToken(userId, now.epochSecond))
    }

    @Test
    fun `change password checks the current password and revokes older tokens`() {
        val auth = service(emailDisabled = true)
        val userId = auth.register(tobias).user.id
        val oldTokenIssuedAt = now.epochSecond
        now = now.plusSeconds(10)

        val wrong = assertThrows<AuthException> { auth.changePassword(userId, "wrong-password", "new-password-123") }
        auth.changePassword(userId, "secret-password", "new-password-123")

        assertEquals(AuthError.INVALID_CREDENTIALS, wrong.error)
        assertFalse(auth.acceptsToken(userId, oldTokenIssuedAt))
    }

    @Test
    fun `tokens of unknown users are not accepted`() {
        assertFalse(service(emailDisabled = true).acceptsToken(UserId("ghost"), now.epochSecond))
    }

    @Test
    fun `display name can be changed unless another user has it`() {
        val auth = service(emailDisabled = true)
        val tobiasId = auth.register(tobias).user.id
        auth.register(RegisterCommand("eva@example.com", "Eva", "secret-password"))

        assertEquals("Tobi", auth.updateDisplayName(tobiasId, "Tobi").displayName)
        assertEquals("tobi", auth.updateDisplayName(tobiasId, "tobi").displayName)
        val taken = assertThrows<AuthException> { auth.updateDisplayName(tobiasId, "eva") }
        assertEquals(AuthError.DISPLAY_NAME_TAKEN, taken.error)
    }

    @Test
    fun `only German and English are accepted as language`() {
        val auth = service(emailDisabled = true)
        val userId = auth.register(tobias).user.id

        assertEquals("en", auth.updateLanguage(userId, "en").language)
        assertEquals(AuthError.INVALID_LANGUAGE, assertThrows<AuthException> { auth.updateLanguage(userId, "fr") }.error)
    }

    @Test
    fun `theme defaults to system and accepts only system, dark and light`() {
        val auth = service(emailDisabled = true)
        val userId = auth.register(tobias).user.id

        assertEquals("system", auth.me(userId).theme)
        assertEquals("light", auth.updateTheme(userId, "light").theme)
        assertEquals(AuthError.INVALID_THEME, assertThrows<AuthException> { auth.updateTheme(userId, "blue") }.error)
    }

    @Test
    fun `passwords over 72 bytes are rejected`() {
        val error = assertThrows<AuthException> { service(emailDisabled = true).register(tobias.copy(password = "ä".repeat(37))) }

        assertEquals(AuthError.PASSWORD_TOO_LONG, error.error)
    }
}

private class RecordingEmailSender : EmailSender {
    val verificationTokens = mutableListOf<String>()
    val resetTokens = mutableListOf<String>()
    val languages = mutableListOf<String>()

    override fun sendVerification(email: String, displayName: String, language: String, rawToken: String) {
        verificationTokens += rawToken
        languages += language
    }

    override fun sendPasswordReset(email: String, displayName: String, language: String, rawToken: String) {
        resetTokens += rawToken
        languages += language
    }
}
