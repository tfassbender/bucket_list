package com.tfassbender.bucketlist.auth

import io.quarkus.mailer.Mail
import io.quarkus.mailer.Mailer
import jakarta.enterprise.context.ApplicationScoped
import org.eclipse.microprofile.config.inject.ConfigProperty

/** Sends the auth emails. An interface so [AuthService] can be unit-tested without a mailer. */
interface EmailSender {
    fun sendVerification(email: String, displayName: String, language: String, rawToken: String)

    fun sendPasswordReset(email: String, displayName: String, language: String, rawToken: String)
}

/**
 * Sends plain-text mails via the Quarkus [Mailer]; the raw token travels as `?token=` on the SPA link.
 * Emails are the one place where the backend produces text, so they are written in the user's language.
 */
@ApplicationScoped
class MailerEmailSender(
    private val mailer: Mailer,
    @param:ConfigProperty(name = "bucketlist.auth.email-verification.link-base-url")
    private val verificationBaseUrl: String,
    @param:ConfigProperty(name = "bucketlist.auth.password-reset.link-base-url")
    private val resetBaseUrl: String,
) : EmailSender {

    override fun sendVerification(email: String, displayName: String, language: String, rawToken: String) {
        val link = "$verificationBaseUrl?token=$rawToken"
        val mail = if (language == "en") {
            Mail.withText(
                email, "Verify your Bucket List account",
                "Welcome to Bucket List, $displayName!\n\nPlease confirm your email address by opening this link:\n$link\n\n" +
                    "If you did not create this account you can safely ignore this email.",
            )
        } else {
            Mail.withText(
                email, "Bestätige dein Bucket-List-Konto",
                "Willkommen bei Bucket List, $displayName!\n\nBitte bestätige deine E-Mail-Adresse über diesen Link:\n$link\n\n" +
                    "Wenn du kein Konto angelegt hast, kannst du diese E-Mail ignorieren.",
            )
        }
        mailer.send(mail)
    }

    override fun sendPasswordReset(email: String, displayName: String, language: String, rawToken: String) {
        val link = "$resetBaseUrl?token=$rawToken"
        val mail = if (language == "en") {
            Mail.withText(
                email, "Reset your Bucket List password",
                "Hi $displayName,\n\nopen this link to choose a new password:\n$link\n\n" +
                    "If you did not request this, you can safely ignore this email.",
            )
        } else {
            Mail.withText(
                email, "Bucket-List-Passwort zurücksetzen",
                "Hallo $displayName,\n\nüber diesen Link kannst du ein neues Passwort wählen:\n$link\n\n" +
                    "Wenn du das nicht angefordert hast, kannst du diese E-Mail ignorieren.",
            )
        }
        mailer.send(mail)
    }
}
